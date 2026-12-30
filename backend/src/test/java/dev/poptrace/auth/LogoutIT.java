package dev.poptrace.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.nimbusds.jwt.JWTClaimsSet;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MvcResult;

class LogoutIT extends TokenIntegrationSupport {

    @Test
    void logoutRevokesTheWholeFamilyAndClearsTheCookie() throws Exception {
        SignedInUser user = signInNewUser();
        String first = user.refreshToken();
        String current = refreshOk(first).refreshToken();

        MvcResult result = logout(current);

        assertThat(result.getResponse().getStatus()).isBetween(200, 299);
        assertThat(result.getRequest().getHeader(HttpHeaders.AUTHORIZATION)).isNull();
        String cleared = refreshCookieHeader(result);
        assertThat(cleared).isNotNull();
        Map<String, String> attributes = cookieAttributes(cleared);
        assertThat(attributes.get(REFRESH_COOKIE)).isEmpty();
        assertThat(attributes.get("max-age")).isEqualTo("0");
        assertThat(attributes.get("path")).isEqualTo("/api/auth");

        expectStatus(refresh(current), 401);
        expectStatus(refresh(first), 401);
        assertThat(unrevokedRefreshTokens(user.id())).isZero();
    }

    @Test
    void logoutWorksWithAnExpiredAccessTokenHeader() throws Exception {
        SignedInUser user = signInNewUser();
        Instant now = Instant.now();
        String expiredAccessToken = signHs256(
                new JWTClaimsSet.Builder()
                        .subject(user.id().toString())
                        .issueTime(Date.from(now.minus(Duration.ofHours(2))))
                        .expirationTime(Date.from(now.minus(Duration.ofHours(1))))
                        .build(),
                jwtSecret());

        MvcResult result = mockMvc.perform(withRefreshCookie(post("/api/auth/logout"), user.refreshToken())
                        .header(HttpHeaders.ORIGIN, APP_BASE_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredAccessToken))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isBetween(200, 299);
        expectStatus(refresh(user.refreshToken()), 401);
    }

    @Test
    void logoutLeavesTheUsersOtherFamiliesWorking() throws Exception {
        SignedInUser user = signInNewUser();
        String otherDevice = signInAgain(user);

        assertThat(logout(user.refreshToken()).getResponse().getStatus()).isBetween(200, 299);

        expectStatus(refresh(user.refreshToken()), 401);
        assertThat(refresh(otherDevice).getResponse().getStatus()).isEqualTo(200);
    }
}
