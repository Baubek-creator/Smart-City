package kz.almaty.smartcity.shared.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The only external HTTP hosts the backend may call (ASVS 13.2.4, 13.2.5). Every outbound
 * HTTP request is built through {@link #uri(String)}; anything else is refused before a
 * connection is opened. The list is documented in docs/security.md.
 */
@Component
public class OutboundAllowlist {

    private final Set<String> hosts;
    private final boolean loopbackForTests;

    @org.springframework.beans.factory.annotation.Autowired
    public OutboundAllowlist(@Value("${app.security.outbound.allowed-hosts:api.openai.com,generativelanguage.googleapis.com,"
            + "api.anthropic.com,api.pwnedpasswords.com}") String allowed) {
        this.hosts = Arrays.stream(allowed.split(","))
                .map(h -> h.trim().toLowerCase(Locale.ROOT))
                .filter(h -> !h.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        this.loopbackForTests = false;
    }

    private OutboundAllowlist(Set<String> hosts) {
        this.hosts = hosts;
        this.loopbackForTests = true;
    }

    /** Unit tests talk to a local stub server over plain HTTP. Never used by the application. */
    public static OutboundAllowlist loopbackForTests() {
        return new OutboundAllowlist(Set.of());
    }

    public URI uri(String url) {
        URI uri = URI.create(url);
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        if (loopbackForTests && "127.0.0.1".equals(host) && "http".equals(uri.getScheme())) return uri;
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getUserInfo() != null
                || (uri.getPort() != -1 && uri.getPort() != 443) || !hosts.contains(host)) {
            throw new IllegalStateException("Outbound request to " + host + " is not on the allowlist.");
        }
        return uri;
    }

    public Set<String> hosts() {
        return hosts;
    }
}
