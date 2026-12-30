package dev.poptrace.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

class OAuthClientConfigIT extends OAuthIntegrationSupport {

    @Autowired
    ClientRegistrationRepository registrations;

    @Test
    void googleClientComesFromEnvironmentWithOpenIdEmailProfileScopes() {
        ClientRegistration google = registrations.findByRegistrationId("google");

        assertThat(google).isNotNull();
        assertThat(google.getClientId()).isEqualTo("test-google-client-id");
        assertThat(google.getClientSecret()).isEqualTo("test-google-client-secret");
        assertThat(google.getScopes()).containsExactlyInAnyOrder("openid", "email", "profile");
    }

    @Test
    void gitHubClientComesFromEnvironmentWithReadUserAndUserEmailScopes() {
        ClientRegistration gitHub = registrations.findByRegistrationId("github");

        assertThat(gitHub).isNotNull();
        assertThat(gitHub.getClientId()).isEqualTo("test-github-client-id");
        assertThat(gitHub.getClientSecret()).isEqualTo("test-github-client-secret");
        assertThat(gitHub.getScopes()).containsExactlyInAnyOrder("read:user", "user:email");
    }
}
