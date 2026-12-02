package kz.almaty.smartcity.shared.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Copies application and audit log lines to a separate log store over mutual TLS
 * (ASVS 16.4.3, 12.3.1). The store keeps its own volume, which the backend cannot read or
 * change, so a compromised backend cannot rewrite what was already shipped.
 *
 * <p>Logging never blocks a request: lines wait in a bounded queue and are dropped, with a
 * counter, when the store is unreachable for long. Enabled by {@code app.logging.remote.address}.
 */
@Component
public class RemoteLogShipper {

    private final String address;
    private final SslBundles bundles;
    private final ObjectMapper json;

    public RemoteLogShipper(@Value("${app.logging.remote.address:}") String address, SslBundles bundles, ObjectMapper json) {
        this.address = address;
        this.bundles = bundles;
        this.json = json;
        if (!address.isBlank()) start();
    }

    private void start() {
        String[] hostPort = address.split(":");
        SSLContext tls = bundles.getBundle("logs").createSslContext();
        var appender = new Appender(hostPort[0], Integer.parseInt(hostPort[1]), tls, json);
        var context = (LoggerContext) LoggerFactory.getILoggerFactory();
        appender.setContext(context);
        appender.setName("remote-log-store");
        appender.start();
        context.getLogger(Logger.ROOT_LOGGER_NAME).addAppender(appender);
    }

    static final class Appender extends AppenderBase<ILoggingEvent> {
        private final BlockingQueue<String> queue = new ArrayBlockingQueue<>(10_000);
        private final AtomicLong dropped = new AtomicLong();
        private final String host;
        private final int port;
        private final SSLContext tls;
        private final ObjectMapper json;

        Appender(String host, int port, SSLContext tls, ObjectMapper json) {
            this.host = host;
            this.port = port;
            this.tls = tls;
            this.json = json;
        }

        @Override
        public void start() {
            super.start();
            Thread sender = new Thread(this::send, "remote-log-store");
            sender.setDaemon(true);
            sender.start();
        }

        @Override
        protected void append(ILoggingEvent event) {
            if (!event.getLevel().isGreaterOrEqual(Level.INFO)) return;
            var line = new LinkedHashMap<String, Object>();
            line.put("@timestamp", Instant.ofEpochMilli(event.getTimeStamp()).toString());
            line.put("service", "smart-almaty-backend");
            line.put("level", event.getLevel().toString());
            line.put("logger", event.getLoggerName());
            line.put("thread", event.getThreadName());
            line.put("message", event.getFormattedMessage());
            if (event.getThrowableProxy() != null) line.put("error", event.getThrowableProxy().getClassName());
            if (!queue.offer(json.writeValueAsString(line))) dropped.incrementAndGet();
        }

        private void send() {
            long wait = 1;
            while (isStarted()) {
                try (SSLSocket socket = (SSLSocket) tls.getSocketFactory().createSocket(host, port)) {
                    SSLParameters parameters = socket.getSSLParameters();
                    parameters.setEndpointIdentificationAlgorithm("HTTPS");
                    parameters.setProtocols(new String[]{"TLSv1.3", "TLSv1.2"});
                    socket.setSSLParameters(parameters);
                    socket.startHandshake();
                    OutputStream out = socket.getOutputStream();
                    wait = 1;
                    while (isStarted()) {
                        long lost = dropped.getAndSet(0);
                        if (lost > 0) {
                            out.write(("{\"service\":\"smart-almaty-backend\",\"level\":\"WARN\",\"message\":\"" + lost
                                    + " log lines were dropped while the log store was unreachable\"}\n").getBytes(StandardCharsets.UTF_8));
                        }
                        String next = queue.poll(5, TimeUnit.SECONDS);
                        if (next != null) out.write((next + "\n").getBytes(StandardCharsets.UTF_8));
                        out.flush();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (Exception e) {
                    // Never log from here: it would feed the queue it cannot empty.
                    try {
                        TimeUnit.SECONDS.sleep(wait);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                    wait = Math.min(wait * 2, 30);
                }
            }
        }
    }
}
