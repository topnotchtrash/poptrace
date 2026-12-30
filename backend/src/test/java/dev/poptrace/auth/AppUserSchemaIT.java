package dev.poptrace.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class AppUserSchemaIT extends OAuthIntegrationSupport {

    private static final String INSERT = "INSERT INTO app_user"
            + " (id, provider, provider_subject, email, display_name, created_at, last_login_at)"
            + " VALUES (?, ?, ?, ?, ?, now(), now())";

    @Test
    void databaseRejectsTwoUsersWithSameProviderAndSubject() {
        String subject = "schema-sub-" + UUID.randomUUID();
        jdbc.update(INSERT, UUID.randomUUID(), "github", subject, "one.fake@example.test", "One");

        assertThatThrownBy(
                        () -> jdbc.update(INSERT, UUID.randomUUID(), "github", subject, "two.fake@example.test", "Two"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void timeZoneDefaultsToUtc() {
        UUID id = UUID.randomUUID();
        jdbc.update(INSERT, id, "google", "schema-sub-" + UUID.randomUUID(), null, null);

        String timeZone = jdbc.queryForObject("SELECT time_zone FROM app_user WHERE id = ?", String.class, id);

        assertThat(timeZone).isEqualTo("UTC");
    }
}
