package dev.poptrace.auth;

import java.util.Map;
import java.util.Optional;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The two endpoints authenticated by the refresh cookie rather than an access token. Spring's
 * CSRF tokens are off on /api/**, so cross-site protection here is the SameSite=Lax cookie plus
 * the Origin check, which runs before anything is read or changed.
 */
@RestController
@RequestMapping(RefreshCookies.PATH)
class AuthController {

    record AccessTokenResponse(String accessToken, String tokenType, long expiresIn) {}

    private final RefreshTokens refreshTokens;
    private final AccessTokens accessTokens;
    private final RefreshCookies cookies;
    private final AppOrigin appOrigin;

    AuthController(
            RefreshTokens refreshTokens, AccessTokens accessTokens, RefreshCookies cookies, AppOrigin appOrigin) {
        this.refreshTokens = refreshTokens;
        this.accessTokens = accessTokens;
        this.cookies = cookies;
        this.appOrigin = appOrigin;
    }

    @PostMapping("/refresh")
    ResponseEntity<?> refresh(
            @CookieValue(name = RefreshCookies.NAME, required = false) String refreshToken,
            @RequestHeader(name = HttpHeaders.ORIGIN, required = false) String origin) {
        if (!appOrigin.allows(origin)) {
            return error(HttpStatus.FORBIDDEN, "forbidden_origin");
        }
        Optional<RefreshTokens.Rotated> rotated =
                StringUtils.hasLength(refreshToken) ? refreshTokens.rotate(refreshToken) : Optional.empty();
        if (rotated.isEmpty()) {
            return error(HttpStatus.UNAUTHORIZED, "unauthorized");
        }
        String accessToken = accessTokens.issue(rotated.get().userId());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(
                        HttpHeaders.SET_COOKIE,
                        cookies.withToken(rotated.get().refreshToken()).toString())
                .body(new AccessTokenResponse(accessToken, "Bearer", AccessTokens.LIFETIME.toSeconds()));
    }

    /** Succeeds even without a valid token: the cookie is cleared either way. */
    @PostMapping("/logout")
    ResponseEntity<?> logout(
            @CookieValue(name = RefreshCookies.NAME, required = false) String refreshToken,
            @RequestHeader(name = HttpHeaders.ORIGIN, required = false) String origin) {
        if (!appOrigin.allows(origin)) {
            return error(HttpStatus.FORBIDDEN, "forbidden_origin");
        }
        if (StringUtils.hasLength(refreshToken)) {
            refreshTokens.revokeFamilyOf(refreshToken);
        }
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookies.cleared().toString())
                .build();
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String code) {
        return ResponseEntity.status(status).body(Map.of("error", code));
    }
}
