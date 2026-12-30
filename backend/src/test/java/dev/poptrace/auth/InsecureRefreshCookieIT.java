package dev.poptrace.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MvcResult;

/** Local plain-http setup: COOKIE_SECURE=false. Starts its own Spring context. */
@TestPropertySource(properties = "COOKIE_SECURE=false")
class InsecureRefreshCookieIT extends TokenIntegrationSupport {

    @Test
    void loginSetsRefreshCookieWithoutSecureWhenCookieSecureIsFalse() throws Exception {
        MvcResult login = signInWithGitHub(Map.of(
                "id", ThreadLocalRandom.current().nextLong(1_000_000L, 9_000_000_000L),
                "login", "insecure-fake",
                "email", "insecure.fake@example.test",
                "name", "Insecure Fake"));

        assertThat(login.getResponse().getRedirectedUrl()).isEqualTo(APP_BASE_URL);
        assertRefreshCookieWithoutSecure(refreshCookieHeader(login));
    }

    @Test
    void rotatedRefreshCookieIsAlsoWithoutSecure() throws Exception {
        SignedInUser user = signInNewUser();

        MvcResult result = refresh(user.refreshToken());

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertRefreshCookieWithoutSecure(refreshCookieHeader(result));
    }

    private static void assertRefreshCookieWithoutSecure(String setCookieHeader) {
        assertThat(setCookieHeader).isNotNull();
        Map<String, String> attributes = cookieAttributes(setCookieHeader);
        assertThat(attributes.get(REFRESH_COOKIE)).isNotBlank();
        assertThat(attributes).containsKey("httponly");
        assertThat(attributes).doesNotContainKey("secure");
        assertThat(attributes.get("samesite")).isEqualTo("Lax");
        assertThat(attributes.get("path")).isEqualTo("/api/auth");
    }
}
