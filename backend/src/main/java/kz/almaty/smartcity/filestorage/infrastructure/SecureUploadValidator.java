package kz.almaty.smartcity.filestorage.infrastructure;

import kz.almaty.smartcity.shared.exception.ValidationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Size, magic bytes and antivirus verification; never trust Content-Type or extension. */
@Component
public class SecureUploadValidator {
    public static final int MAX_BYTES = 10 * 1024 * 1024;
    private final boolean scanEnabled;
    private final String host;
    private final int port;
    /** A Unix socket shared through a volume: no network path to the scanner at all (ASVS 12.3.1, 13.2.1). */
    private final String socketPath;
    public SecureUploadValidator(@Value("${app.filestorage.malware-scan-enabled:false}") boolean scanEnabled,
                                 @Value("${app.filestorage.clamav-host:clamav}") String host,
                                 @Value("${app.filestorage.clamav-port:3310}") int port,
                                 @Value("${app.filestorage.clamav-socket:}") String socketPath, Environment environment) {
        if (environment.acceptsProfiles(Profiles.of("prod")) && !scanEnabled)
            throw new IllegalStateException("Production requires malware scanning for attachments.");
        this.scanEnabled = scanEnabled; this.host = host; this.port = port; this.socketPath = socketPath;
    }
    public CheckedFile check(InputStream content, long declaredSize, String filename, String declaredType) {
        if (declaredSize < 1 || declaredSize > MAX_BYTES)
            throw new ValidationException("File must be between 1 byte and 10 MiB.");
        try {
            byte[] data = content.readNBytes(MAX_BYTES + 1);
            if (data.length != declaredSize || data.length > MAX_BYTES)
                throw new ValidationException("File size mismatch or file too large.");
            String mime;
            String ext;
            if (data.length >= 8 && Arrays.equals(Arrays.copyOf(data,8),
                    new byte[]{(byte)137,80,78,71,13,10,26,10})) {
                mime = "image/png"; ext = ".png";
            } else if (data.length >= 3 && (data[0] & 255) == 255 && (data[1] & 255) == 216 && (data[2] & 255) == 255) {
                mime = "image/jpeg"; ext = ".jpg";
            } else if (data.length >= 5 && new String(data,0,5,StandardCharsets.US_ASCII).equals("%PDF-")) {
                mime = "application/pdf"; ext = ".pdf";
            } else throw new ValidationException("Only PNG, JPEG or PDF files are accepted.");
            if (declaredType != null && !declaredType.isBlank() && !declaredType.equals("application/octet-stream")
                    && !declaredType.equalsIgnoreCase(mime)) {
                throw new ValidationException("File content does not match declared MIME type.");
            }
            String name = filename == null ? "" : filename.toLowerCase(java.util.Locale.ROOT);
            boolean matches = ext.equals(".jpg") ? name.endsWith(".jpg") || name.endsWith(".jpeg") : name.endsWith(ext);
            if (!name.isEmpty() && !matches) throw new ValidationException("The file extension does not match its content.");
            if (scanEnabled) scan(data);
            if (!ext.equals(".pdf")) {
                data = ImageCleaner.clean(data, ext.equals(".png") ? "png" : "jpeg");
                if (data.length > MAX_BYTES) throw new ValidationException("The image is too large.");
            }
            // Never reflect user-controlled names into response headers. Store a canonical name.
            return new CheckedFile(data, "attachment" + ext, mime);
        } catch (IOException e) {
            throw new ValidationException("Cannot verify uploaded file.");
        }
    }
    private void scan(byte[] data) {
        if (socketPath != null && !socketPath.isBlank()) {
            try (var channel = java.nio.channels.SocketChannel.open(java.net.UnixDomainSocketAddress.of(socketPath))) {
                verdict(data, java.nio.channels.Channels.newOutputStream(channel), java.nio.channels.Channels.newInputStream(channel));
            } catch (IOException e) {
                throw new ValidationException("Malware scanner unavailable; upload blocked.");
            }
            return;
        }
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 3000);
            socket.setSoTimeout(20000);
            verdict(data, socket.getOutputStream(), socket.getInputStream());
        } catch (IOException e) {
            // Fail CLOSED. Scanner outage must not allow malware into production storage.
            throw new ValidationException("Malware scanner unavailable; upload blocked.");
        }
    }

    private static void verdict(byte[] data, OutputStream raw, InputStream in) throws IOException {
        {
            var out = new DataOutputStream(raw);
            out.write("zINSTREAM\0".getBytes(StandardCharsets.US_ASCII));
            for (int start=0; start < data.length; start+=8192) {
                int length = Math.min(8192, data.length-start);
                out.writeInt(length); out.write(data, start, length);
            }
            out.writeInt(0); out.flush();
            ByteArrayOutputStream response = new ByteArrayOutputStream();
            for (int c; (c = in.read()) != -1 && c != 0 && response.size() < 2048;) response.write(c);
            String result = response.toString(StandardCharsets.UTF_8);
            if (!result.endsWith("OK")) throw new ValidationException("File rejected by malware scanner.");
        }
    }
    public record CheckedFile(byte[] bytes, String safeName, String contentType) {}
}
