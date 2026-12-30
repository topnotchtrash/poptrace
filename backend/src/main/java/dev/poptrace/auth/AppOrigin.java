package dev.poptrace.auth;

import java.net.URI;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** The web app's origin (scheme, host and port of APP_BASE_URL), the only one trusted cross-site. */
@Component
final class AppOrigin {

    private final String origin;

    AppOrigin(@Value("${poptrace.app-base-url}") String appBaseUrl) {
        URI uri = URI.create(appBaseUrl);
        if (uri.getScheme() == null || uri.getHost() == null) {
            throw new IllegalStateException("APP_BASE_URL must be an absolute URL such as https://app.example.com");
        }
        String port = uri.getPort() == -1 ? "" : ":" + uri.getPort();
        this.origin = (uri.getScheme() + "://" + uri.getHost() + port).toLowerCase(Locale.ROOT);
    }

    String value() {
        return origin;
    }

    /** True when the request carried no Origin header or the app's own origin. */
    boolean allows(String originHeader) {
        return originHeader == null || origin.equalsIgnoreCase(originHeader.trim());
    }
}
