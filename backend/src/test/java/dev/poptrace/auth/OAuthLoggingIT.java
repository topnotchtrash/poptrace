package dev.poptrace.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.env.Environment;

/**
 * Runs real logins with our own code at TRACE and Spring Security at DEBUG, then checks the
 * captured log output for anything secret.
 */
@ExtendWith(OutputCaptureExtension.class)
class OAuthLoggingIT extends OAuthIntegrationSupport {

    private static final String[] VERBOSE_LOGGERS = {"dev.poptrace", "org.springframework.security"};

    @Autowired
    LoggingSystem loggingSystem;

    @Autowired
    Environment environment;

    @BeforeEach
    void raiseLogLevels() {
        loggingSystem.setLogLevel("dev.poptrace", LogLevel.TRACE);
        loggingSystem.setLogLevel("org.springframework.security", LogLevel.DEBUG);
    }

    @AfterEach
    void restoreLogLevels() {
        for (String logger : VERBOSE_LOGGERS) {
            loggingSystem.setLogLevel(logger, null);
        }
    }

    @Test
    void googleLoginLogsNoTokensSecretsOrProviderResponse(CapturedOutput output) throws Exception {
        signInWithGoogle(
                Map.of("sub", "google-sub-" + UUID.randomUUID(), "email", "log.fake@example.test", "name", "Log Fake"));

        assertThat(output.getAll()).contains("/login/oauth2/code/google");
        assertThat(output.getAll())
                .doesNotContain(PROVIDER.lastAccessToken())
                .doesNotContain(PROVIDER.lastIdToken())
                .doesNotContain(PROVIDER.lastResponseMarker())
                .doesNotContain(environment.getRequiredProperty("GOOGLE_CLIENT_SECRET"));
    }

    @Test
    void gitHubLoginLogsNoTokensSecretsOrProviderResponse(CapturedOutput output) throws Exception {
        signInWithGitHub(
                Map.of("id", 424242L, "login", "log-fake", "email", "log.gh.fake@example.test", "name", "Log GH Fake"));

        assertThat(output.getAll()).contains("/login/oauth2/code/github");
        assertThat(output.getAll())
                .doesNotContain(PROVIDER.lastAccessToken())
                .doesNotContain(PROVIDER.lastResponseMarker())
                .doesNotContain(environment.getRequiredProperty("GITHUB_CLIENT_SECRET"));
    }
}
