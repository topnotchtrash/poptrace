package dev.poptrace.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MvcResult;

class CrossSiteIT extends TokenIntegrationSupport {

    @Test
    void refreshFromForeignOriginIsForbiddenAndChangesNothing() throws Exception {
        SignedInUser user = signInNewUser();
        List<Map<String, Object>> before = refreshTokenRows(user);

        MvcResult result = mockMvc.perform(withRefreshCookie(post("/api/auth/refresh"), user.refreshToken())
                        .header(HttpHeaders.ORIGIN, EVIL_ORIGIN))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
        assertThat(refreshCookieHeader(result)).isNull();
        assertThat(result.getResponse().getContentAsString()).doesNotContain("accessToken");
        assertThat(refreshTokenRows(user)).isEqualTo(before);
        assertThat(refresh(user.refreshToken()).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void logoutFromForeignOriginIsForbiddenAndChangesNothing() throws Exception {
        SignedInUser user = signInNewUser();
        List<Map<String, Object>> before = refreshTokenRows(user);

        MvcResult result = mockMvc.perform(withRefreshCookie(post("/api/auth/logout"), user.refreshToken())
                        .header(HttpHeaders.ORIGIN, EVIL_ORIGIN))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
        assertThat(refreshCookieHeader(result)).isNull();
        assertThat(refreshTokenRows(user)).isEqualTo(before);
        assertThat(refresh(user.refreshToken()).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void refreshWithoutOriginHeaderIsAllowed() throws Exception {
        SignedInUser user = signInNewUser();

        MvcResult result = mockMvc.perform(withRefreshCookie(post("/api/auth/refresh"), user.refreshToken()))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
    }

    @ParameterizedTest
    @CsvSource({"/api/me, GET", "/api/auth/refresh, POST", "/api/auth/logout, POST"})
    void corsPreflightFromAppIsAllowedWithCredentials(String path, String method) throws Exception {
        mockMvc.perform(options(path)
                        .header(HttpHeaders.ORIGIN, APP_BASE_URL)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, APP_BASE_URL))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));
    }

    @ParameterizedTest
    @CsvSource({"/api/me, GET", "/api/auth/refresh, POST", "/api/auth/logout, POST"})
    void corsPreflightFromForeignOriginGetsNoAllowOrigin(String path, String method) throws Exception {
        mockMvc.perform(options(path)
                        .header(HttpHeaders.ORIGIN, EVIL_ORIGIN)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    private List<Map<String, Object>> refreshTokenRows(SignedInUser user) {
        return jdbc.queryForList(
                "SELECT family_id, encode(token_hash, 'base64') AS token_hash, expires_at, revoked_at, created_at"
                        + " FROM refresh_token WHERE user_id = ? ORDER BY token_hash",
                user.id());
    }
}
