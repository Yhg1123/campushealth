package cn.campushealth;

import java.net.URI;
import java.util.Locale;
import java.util.Set;

/** Compare browser origins without trusting client-supplied forwarding headers. */
public final class RequestOrigins {
    private RequestOrigins() {}

    public static boolean allowed(String origin, String scheme, String authority) {
        if (origin == null) return true; // Non-browser API clients do not send Origin.
        try {
            URI source = URI.create(origin);
            URI target = URI.create(scheme + "://" + authority);
            if (!validOrigin(source) || !validOrigin(target)) return false;
            if (source.getScheme().equalsIgnoreCase(target.getScheme())
                    && source.getHost().equalsIgnoreCase(target.getHost())
                    && port(source) == port(target)) return true;
            // Compatibility for local Vite proxies that still rewrite their Host header.
            return Set.of("localhost", "127.0.0.1", "[::1]").contains(source.getHost().toLowerCase(Locale.ROOT))
                    && source.getPort() >= 5173 && source.getPort() <= 5183;
        } catch (IllegalArgumentException error) {
            return false;
        }
    }

    private static boolean validOrigin(URI uri) {
        return uri.getHost() != null && uri.getScheme() != null
                && Set.of("http", "https").contains(uri.getScheme().toLowerCase(Locale.ROOT))
                && uri.getRawUserInfo() == null && uri.getRawQuery() == null && uri.getRawFragment() == null
                && (uri.getRawPath() == null || uri.getRawPath().isEmpty());
    }

    private static int port(URI uri) {
        return uri.getPort() >= 0 ? uri.getPort() : uri.getScheme().equalsIgnoreCase("https") ? 443 : 80;
    }
}
