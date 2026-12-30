package dev.poptrace.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Helpers for the spec 003 token tests. Every user is created through a real OAuth login, and
 * every access token through a real refresh, so the tests go through the same path as the web
 * app: login sets the refresh cookie, the client calls refresh, then uses the access token.
 */
abstract class TokenIntegrationSupport extends OAuthIntegrationSupport {

    static final String REFRESH_COOKIE = "poptrace_refresh";
    static final String EVIL_ORIGIN = "https://evil.example";

    @Autowired
    Environment environment;

    record SignedInUser(UUID id, long gitHubId, String email, String displayName, String refreshToken) {}

    record Refreshed(String accessToken, String refreshToken) {}

    /** Signs in a brand-new GitHub user and returns who they are and their refresh token. */
    SignedInUser signInNewUser() throws Exception {
        long gitHubId = ThreadLocalRandom.current().nextLong(1_000_000L, 9_000_000_000L);
        String email = "token-" + gitHubId + "@example.test";
        String displayName = "Token Fake " + gitHubId;
        MvcResult result = signInWithGitHub(gitHubUser(gitHubId, email, displayName));
        UUID id = jdbc.queryForObject(
                "SELECT id FROM app_user WHERE provider = 'github' AND provider_subject = ?",
                UUID.class,
                Long.toString(gitHubId));
        return new SignedInUser(id, gitHubId, email, displayName, refreshTokenFrom(result));
    }

    /** Signs the same user in again (a second device): a new refresh token in a new family. */
    String signInAgain(SignedInUser user) throws Exception {
        return refreshTokenFrom(signInWithGitHub(gitHubUser(user.gitHubId(), user.email(), user.displayName())));
    }

    /** Refresh as the web app does it: cookie plus the app's own Origin, no Authorization. */
    MvcResult refresh(String refreshToken) throws Exception {
        return mockMvc.perform(withRefreshCookie(post("/api/auth/refresh"), refreshToken)
                        .header(HttpHeaders.ORIGIN, APP_BASE_URL))
                .andReturn();
    }

    /** Logout as the web app does it: cookie plus the app's own Origin, no Authorization. */
    MvcResult logout(String refreshToken) throws Exception {
        return mockMvc.perform(withRefreshCookie(post("/api/auth/logout"), refreshToken)
                        .header(HttpHeaders.ORIGIN, APP_BASE_URL))
                .andReturn();
    }

    /** Refreshes and expects success, returning the new access token and refresh token. */
    Refreshed refreshOk(String refreshToken) throws Exception {
        MvcResult result = refresh(refreshToken);
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        return new Refreshed(accessTokenFrom(result), refreshTokenFrom(result));
    }

    MvcResult me(String accessToken) throws Exception {
        return mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andReturn();
    }

    static MockHttpServletRequestBuilder withRefreshCookie(MockHttpServletRequestBuilder request, String token) {
        return request.cookie(new Cookie(REFRESH_COOKIE, token));
    }

    static String accessTokenFrom(MvcResult result) throws Exception {
        String token = JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
        assertThat(token).isNotBlank();
        return token;
    }

    /** The value of the refresh cookie set by this response. Fails if none was set. */
    static String refreshTokenFrom(MvcResult result) {
        String header = refreshCookieHeader(result);
        assertThat(header).as("Set-Cookie for " + REFRESH_COOKIE).isNotNull();
        return cookieAttributes(header).get(REFRESH_COOKIE.toLowerCase(Locale.ROOT));
    }

    /** The full Set-Cookie header for the refresh cookie, or null if the response set none. */
    static String refreshCookieHeader(MvcResult result) {
        List<String> headers = result.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        return headers.stream()
                .filter(header -> header.startsWith(REFRESH_COOKIE + "="))
                .findFirst()
                .orElse(null);
    }

    /**
     * Splits a Set-Cookie header into lower-cased attribute names mapped to their values (empty
     * string for flags such as HttpOnly). The first entry is the cookie name and its value.
     */
    static Map<String, String> cookieAttributes(String setCookieHeader) {
        Map<String, String> attributes = new LinkedHashMap<>();
        for (String part : setCookieHeader.split(";")) {
            String trimmed = part.trim();
            int equals = trimmed.indexOf('=');
            String name = equals < 0 ? trimmed : trimmed.substring(0, equals);
            String value = equals < 0 ? "" : trimmed.substring(equals + 1);
            attributes.put(name.toLowerCase(Locale.ROOT), value);
        }
        return attributes;
    }

    /** The key the backend signs access tokens with, as configured for the tests. */
    byte[] jwtSecret() {
        return environment.getRequiredProperty("JWT_SECRET").getBytes(StandardCharsets.UTF_8);
    }

    static String signHs256(JWTClaimsSet claims, byte[] key) throws JOSEException {
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        jwt.sign(new MACSigner(key));
        return jwt.serialize();
    }

    int unrevokedRefreshTokens(UUID userId) {
        Integer count = jdbc.queryForObject(
                "SELECT count(*) FROM refresh_token WHERE user_id = ? AND revoked_at IS NULL", Integer.class, userId);
        return count == null ? 0 : count;
    }

    void expectStatus(MvcResult result, int expected) {
        assertThat(result.getResponse().getStatus()).isEqualTo(expected);
    }

    private static Map<String, Object> gitHubUser(long gitHubId, String email, String displayName) {
        return Map.of("id", gitHubId, "login", "token-fake-" + gitHubId, "email", email, "name", displayName);
    }
}
