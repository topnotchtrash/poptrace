package dev.poptrace.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * Starts only the access-token configuration with the real application.yml (and not the test
 * properties file), so JWT_SECRET is absent unless a test sets it. No database needed.
 */
class JwtSecretStartupTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withPropertyValues("spring.config.location=classpath:/application.yml")
            .withBean(Clock.class, Clock::systemUTC)
            .withUserConfiguration(AccessTokenConfig.class);

    @Test
    void missingJwtSecretStopsStartup() {
        runner.run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).rootCause().hasMessageContaining("JWT_SECRET");
        });
    }

    @Test
    void emptyJwtSecretStopsStartup() {
        runner.withPropertyValues("JWT_SECRET=").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).rootCause().hasMessageContaining("JWT_SECRET");
        });
    }

    @Test
    void jwtSecretOf31BytesStopsStartupWithoutPrintingIt() {
        String tooShort = "k".repeat(31);

        runner.withPropertyValues("JWT_SECRET=" + tooShort).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure())
                    .rootCause()
                    .hasMessageContaining("JWT_SECRET")
                    .hasMessageContaining("32 bytes")
                    .message()
                    .doesNotContain(tooShort);
        });
    }

    @Test
    void jwtSecretOf32BytesStarts() {
        runner.withPropertyValues("JWT_SECRET=" + "k".repeat(32))
                .run(context -> assertThat(context).hasNotFailed());
    }
}
