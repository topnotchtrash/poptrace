package dev.poptrace.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class AccessRulesIT extends OAuthIntegrationSupport {

    @Test
    void healthIsPublic() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void gitHubAuthorizationStartRedirectsToGitHub() throws Exception {
        MvcResult result = mockMvc.perform(get("/oauth2/authorization/github"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertThat(result.getResponse().getRedirectedUrl())
                .startsWith("https://github.com/login/oauth/authorize?")
                .contains("client_id=test-github-client-id");
    }

    @Test
    void googleAuthorizationStartRedirectsToGoogle() throws Exception {
        MvcResult result = mockMvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        assertThat(result.getResponse().getRedirectedUrl())
                .startsWith("https://accounts.google.com/")
                .contains("client_id=test-google-client-id");
    }

    @Test
    void errorPathIsNotBlockedByAuthentication() throws Exception {
        int status = mockMvc.perform(get("/error")).andReturn().getResponse().getStatus();

        assertThat(status).isNotIn(401, 403);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/login", "/logout", "/some/other/path", "/actuator", "/actuator/env"})
    void everyOtherPathRequiresAuthentication(String path) throws Exception {
        mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
    }

    @Test
    void unauthenticatedApiRequestGetsJson401() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/anything"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$").isMap())
                .andReturn();

        assertNoInternals(result.getResponse().getContentAsString());
    }

    @Test
    void unauthenticatedBrowserApiRequestGetsJson401NotRedirect() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/anything").accept(MediaType.TEXT_HTML))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();

        assertNoInternals(result.getResponse().getContentAsString());
    }

    @Test
    void unauthenticatedApiPostGetsJson401() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/anything")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();

        assertNoInternals(result.getResponse().getContentAsString());
    }

    private static void assertNoInternals(String body) {
        assertThat(body)
                .doesNotContainIgnoringCase("exception")
                .doesNotContain("trace")
                .doesNotContain("dev.poptrace")
                .doesNotContain("org.springframework")
                .doesNotContain("java.");
    }
}
