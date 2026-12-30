package dev.poptrace.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.poptrace.TestcontainersConfiguration;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Shared setup for auth integration tests: real Postgres, MockMvc, and the fake OAuth provider.
 * All subclasses share one Spring context. Logins go through the real OAuth endpoints: start
 * at /oauth2/authorization/{provider}, then call back /login/oauth2/code/{provider} with the
 * state (and, for Google, the nonce) the backend generated.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
abstract class OAuthIntegrationSupport {

    static final String APP_BASE_URL = "http://app.poptrace.test";
    static final FakeOAuthProvider PROVIDER = FakeOAuthProvider.shared();

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @DynamicPropertySource
    static void fakeOAuthProvider(DynamicPropertyRegistry registry) {
        PROVIDER.registerProperties(registry);
    }

    MvcResult signInWithGoogle(Map<String, Object> claims) throws Exception {
        return signIn("google", claims);
    }

    MvcResult signInWithGitHub(Map<String, Object> user) throws Exception {
        return signIn("github", user);
    }

    private MvcResult signIn(String provider, Map<String, Object> identity) throws Exception {
        MockHttpSession session = new MockHttpSession();
        MvcResult start = mockMvc.perform(
                        get("/oauth2/authorization/" + provider).session(session))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        MultiValueMap<String, String> query = UriComponentsBuilder.fromUriString(
                        start.getResponse().getRedirectedUrl())
                .build()
                .getQueryParams();
        String state = decode(query.getFirst("state"));
        if (provider.equals("google")) {
            PROVIDER.prepareGoogleLogin(identity, decode(query.getFirst("nonce")));
        } else {
            PROVIDER.prepareGitHubLogin(identity);
        }
        return mockMvc.perform(get("/login/oauth2/code/" + provider)
                        .param("code", "fake-authorization-code")
                        .param("state", state)
                        .session(session))
                .andReturn();
    }

    static boolean isAuthenticated(MvcResult result) {
        var session = result.getRequest().getSession(false);
        if (session == null) {
            return false;
        }
        Object context = session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        if (!(context instanceof SecurityContext securityContext)) {
            return false;
        }
        Authentication authentication = securityContext.getAuthentication();
        return authentication != null && authentication.isAuthenticated();
    }

    private static String decode(String value) {
        if (value == null) {
            throw new IllegalStateException("Authorization redirect is missing a required parameter");
        }
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
}
