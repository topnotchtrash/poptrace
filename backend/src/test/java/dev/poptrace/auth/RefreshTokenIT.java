package dev.poptrace.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jwt.JWTClaimsSet;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MvcResult;

class RefreshTokenIT extends TokenIntegrationSupport {

    @Test
    void refreshReturnsNewAccessTokenAndRotatesRefreshToken() throws Exception {
        SignedInUser user = signInNewUser();

        MvcResult result = refresh(user.refreshToken());

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        String accessToken = accessTokenFrom(result);
        String rotated = refreshTokenFrom(result);
        assertThat(rotated).isNotBlank().isNotEqualTo(user.refreshToken());
        mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(user.id().toString()));
        assertThat(refresh(rotated).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void oldRefreshTokenStopsWorkingAfterRotation() throws Exception {
        SignedInUser user = signInNewUser();
        refreshOk(user.refreshToken());

        expectStatus(refresh(user.refreshToken()), 401);
    }

    @Test
    void reusingRotatedRefreshTokenRevokesTheWholeFamily() throws Exception {
        SignedInUser user = signInNewUser();
        String first = user.refreshToken();
        String second = refreshOk(first).refreshToken();
        String third = refreshOk(second).refreshToken();

        expectStatus(refresh(first), 401);

        expectStatus(refresh(third), 401);
        expectStatus(refresh(second), 401);
        assertThat(unrevokedRefreshTokens(user.id())).isZero();
    }

    @Test
    void reuseInOneFamilyLeavesTheUsersOtherFamiliesWorking() throws Exception {
        SignedInUser user = signInNewUser();
        String otherDevice = signInAgain(user);
        refreshOk(user.refreshToken());

        expectStatus(refresh(user.refreshToken()), 401);

        assertThat(refresh(otherDevice).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void expiredRefreshTokenGets401() throws Exception {
        SignedInUser user = signInNewUser();
        jdbc.update("UPDATE refresh_token SET expires_at = now() - interval '1 minute' WHERE user_id = ?", user.id());

        expectStatus(refresh(user.refreshToken()), 401);
    }

    @Test
    void revokedRefreshTokenGets401() throws Exception {
        SignedInUser user = signInNewUser();
        jdbc.update("UPDATE refresh_token SET revoked_at = now() WHERE user_id = ?", user.id());

        expectStatus(refresh(user.refreshToken()), 401);
    }

    @Test
    void refreshWithoutCookieGets401() throws Exception {
        mockMvc.perform(post("/api/auth/refresh").header(HttpHeaders.ORIGIN, APP_BASE_URL))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unknownRefreshTokenGets401() throws Exception {
        String neverIssued = Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[32]);

        expectStatus(refresh(neverIssued), 401);
    }

    @Test
    void refreshTokensAreStoredOnlyAsSha256Hashes() throws Exception {
        SignedInUser user = signInNewUser();
        String first = user.refreshToken();
        String second = refreshOk(first).refreshToken();

        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM refresh_token WHERE user_id = ?", user.id());

        assertThat(rows).hasSize(2);
        for (Map<String, Object> row : rows) {
            for (Object value : row.values()) {
                String text = value instanceof byte[] bytes
                        ? new String(bytes, StandardCharsets.ISO_8859_1)
                        : String.valueOf(value);
                assertThat(text).doesNotContain(first).doesNotContain(second);
            }
        }
        assertThat(rows)
                .extracting(row -> Base64.getEncoder().encodeToString((byte[]) row.get("token_hash")))
                .containsExactlyInAnyOrder(sha256Base64(first), sha256Base64(second));
    }

    @Test
    void refreshTokenHasAtLeast256BitsAndLastsThirtyDays() throws Exception {
        SignedInUser user = signInNewUser();

        assertThat(Base64.getUrlDecoder().decode(user.refreshToken())).hasSizeGreaterThanOrEqualTo(32);
        Map<String, Object> row =
                jdbc.queryForMap("SELECT created_at, expires_at FROM refresh_token WHERE user_id = ?", user.id());
        Instant created = ((Timestamp) row.get("created_at")).toInstant();
        Instant expires = ((Timestamp) row.get("expires_at")).toInstant();
        assertThat(Duration.between(created, expires)).isEqualTo(Duration.ofDays(30));
    }

    @Test
    void refreshIgnoresAnExpiredAccessTokenHeader() throws Exception {
        SignedInUser user = signInNewUser();
        Instant now = Instant.now();
        String expiredAccessToken = signHs256(
                new JWTClaimsSet.Builder()
                        .subject(user.id().toString())
                        .issueTime(Date.from(now.minus(Duration.ofHours(2))))
                        .expirationTime(Date.from(now.minus(Duration.ofHours(1))))
                        .build(),
                jwtSecret());

        MvcResult result = mockMvc.perform(withRefreshCookie(post("/api/auth/refresh"), user.refreshToken())
                        .header(HttpHeaders.ORIGIN, APP_BASE_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredAccessToken))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(accessTokenFrom(result)).isNotEqualTo(expiredAccessToken);
    }

    private static String sha256Base64(String token) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(hash);
    }
}
