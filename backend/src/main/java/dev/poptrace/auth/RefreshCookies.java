package dev.poptrace.auth;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * The browser's copy of the refresh token. HttpOnly keeps it away from scripts, SameSite=Lax
 * keeps it off cross-site POSTs, and the path limits it to the two endpoints that read it.
 */
@Component
class RefreshCookies {

    static final String NAME = "poptrace_refresh";
    static final String PATH = "/api/auth";

    private final boolean secure;

    RefreshCookies(@Value("${poptrace.cookie-secure:true}") String cookieSecure) {
        // Secure unless explicitly turned off, so an empty or mistyped value fails safe.
        this.secure = !"false".equalsIgnoreCase(cookieSecure.trim());
    }

    ResponseCookie withToken(String refreshToken) {
        return build(refreshToken, RefreshTokens.LIFETIME);
    }

    ResponseCookie cleared() {
        return build("", Duration.ZERO);
    }

    private ResponseCookie build(String value, Duration maxAge) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path(PATH)
                .maxAge(maxAge)
                .build();
    }
}
