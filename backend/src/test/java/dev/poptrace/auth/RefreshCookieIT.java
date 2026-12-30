package dev.poptrace.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** Runs with COOKIE_SECURE unset, so the default (true) applies. */
class RefreshCookieIT extends TokenIntegrationSupport {

    @Test
    void gitHubLoginSetsSecureRefreshCookieAndRedirectsToApp() throws Exception {
        MvcResult result = signInWithGitHub(Map.of(
                "id", ThreadLocalRandom.current().nextLong(1_000_000L, 9_000_000_000L),
                "login", "cookie-fake",
                "email", "cookie.fake@example.test",
                "name", "Cookie Fake"));

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo(APP_BASE_URL);
        assertSecureRefreshCookie(refreshCookieHeader(result));
    }

    @Test
    void googleLoginSetsSecureRefreshCookieAndRedirectsToApp() throws Exception {
        MvcResult result = signInWithGoogle(Map.of(
                "sub", "google-sub-" + UUID.randomUUID(),
                "email", "cookie.google.fake@example.test",
                "name", "Cookie Google Fake"));

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo(APP_BASE_URL);
        assertSecureRefreshCookie(refreshCookieHeader(result));
    }

    @Test
    void rotatedRefreshCookieIsAlsoSecure() throws Exception {
        SignedInUser user = signInNewUser();

        MvcResult result = refresh(user.refreshToken());

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertSecureRefreshCookie(refreshCookieHeader(result));
    }

    private static void assertSecureRefreshCookie(String setCookieHeader) {
        assertThat(setCookieHeader).isNotNull();
        Map<String, String> attributes = cookieAttributes(setCookieHeader);
        assertThat(attributes.get(REFRESH_COOKIE)).isNotBlank();
        assertThat(attributes).containsKey("httponly");
        assertThat(attributes).containsKey("secure");
        assertThat(attributes.get("samesite")).isEqualTo("Lax");
        assertThat(attributes.get("path")).isEqualTo("/api/auth");
    }
}
