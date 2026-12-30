package dev.poptrace.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;

class AccessTokenIT extends TokenIntegrationSupport {

    @Test
    void validAccessTokenReturnsCallersOwnData() throws Exception {
        SignedInUser user = signInNewUser();
        String accessToken = refreshOk(user.refreshToken()).accessToken();

        mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(user.id().toString()))
                .andExpect(jsonPath("$.email").value(user.email()))
                .andExpect(jsonPath("$.displayName").value(user.displayName()))
                .andExpect(jsonPath("$.timeZone").value("UTC"));
    }

    @Test
    void accessTokenIsSignedJwtForTheUserLastingFifteenMinutes() throws Exception {
        SignedInUser user = signInNewUser();
        String accessToken = refreshOk(user.refreshToken()).accessToken();

        SignedJWT jwt = SignedJWT.parse(accessToken);
        assertThat(jwt.getHeader().getAlgorithm()).isEqualTo(JWSAlgorithm.HS256);
        assertThat(jwt.verify(new MACVerifier(jwtSecret()))).isTrue();
        JWTClaimsSet claims = jwt.getJWTClaimsSet();
        assertThat(claims.getSubject()).isEqualTo(user.id().toString());
        assertThat(Duration.between(
                        claims.getIssueTime().toInstant(),
                        claims.getExpirationTime().toInstant()))
                .isEqualTo(Duration.ofMinutes(15));
    }

    @Test
    void missingAccessTokenGets401() throws Exception {
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist(HttpHeaders.LOCATION))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    @Test
    void malformedAccessTokenGets401() throws Exception {
        MvcResult result = me("not-a-jwt");

        assertThat(result.getResponse().getStatus()).isEqualTo(401);
        assertThat(result.getResponse().getContentAsString())
                .doesNotContainIgnoringCase("exception")
                .doesNotContain("dev.poptrace")
                .doesNotContain("java.");
    }

    @Test
    void expiredAccessTokenGets401() throws Exception {
        SignedInUser user = signInNewUser();
        Instant now = Instant.now();
        String expired = signHs256(
                new JWTClaimsSet.Builder()
                        .subject(user.id().toString())
                        .issueTime(Date.from(now.minus(Duration.ofHours(2))))
                        .expirationTime(Date.from(now.minus(Duration.ofHours(1))))
                        .build(),
                jwtSecret());

        expectStatus(me(expired), 401);
    }

    @Test
    void accessTokenSignedWithAnotherKeyGets401() throws Exception {
        SignedInUser user = signInNewUser();
        byte[] otherKey = new byte[32];
        new SecureRandom().nextBytes(otherKey);

        expectStatus(me(signHs256(validClaimsFor(user.id()), otherKey)), 401);
    }

    @Test
    void unsignedAccessTokenGets401() throws Exception {
        SignedInUser user = signInNewUser();
        String unsigned = new PlainJWT(validClaimsFor(user.id())).serialize();

        expectStatus(me(unsigned), 401);
    }

    @Test
    void accessTokenForUnknownUserGets401() throws Exception {
        String forNobody = signHs256(validClaimsFor(UUID.randomUUID()), jwtSecret());

        expectStatus(me(forNobody), 401);
    }

    @Test
    void refreshCookieDoesNotAuthenticateApiRequests() throws Exception {
        SignedInUser user = signInNewUser();

        mockMvc.perform(withRefreshCookie(get("/api/me"), user.refreshToken())).andExpect(status().isUnauthorized());
    }

    @Test
    void loginSessionDoesNotAuthenticateApiRequests() throws Exception {
        long gitHubId = ThreadLocalRandom.current().nextLong(1_000_000L, 9_000_000_000L);
        MvcResult login = signInWithGitHub(Map.of(
                "id", gitHubId, "login", "session-fake", "email", "session.fake@example.test", "name", "Session Fake"));
        assertThat(isAuthenticated(login)).isTrue();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);

        mockMvc.perform(get("/api/me").session(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenForUserANeverReturnsUserBsData() throws Exception {
        SignedInUser userA = signInNewUser();
        SignedInUser userB = signInNewUser();
        String tokenA = refreshOk(userA.refreshToken()).accessToken();
        String tokenB = refreshOk(userB.refreshToken()).accessToken();

        mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userA.id().toString()))
                .andExpect(jsonPath("$.email").value(userA.email()))
                .andExpect(jsonPath("$.displayName").value(userA.displayName()));
        mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userB.id().toString()))
                .andExpect(jsonPath("$.email").value(userB.email()))
                .andExpect(jsonPath("$.displayName").value(userB.displayName()));
    }

    private static JWTClaimsSet validClaimsFor(UUID userId) {
        Instant now = Instant.now();
        return new JWTClaimsSet.Builder()
                .subject(userId.toString())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plus(Duration.ofMinutes(10))))
                .build();
    }
}
