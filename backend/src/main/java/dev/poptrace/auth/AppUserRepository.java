package dev.poptrace.auth;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class AppUserRepository {

    // A single upsert keeps two simultaneous first logins from creating two users.
    private static final String RECORD_LOGIN = """
            INSERT INTO app_user (id, provider, provider_subject, email, display_name, created_at, last_login_at)
            VALUES (:id, :provider, :subject, :email, :displayName, :now, :now)
            ON CONFLICT (provider, provider_subject) DO UPDATE
            SET email = EXCLUDED.email,
                display_name = EXCLUDED.display_name,
                last_login_at = EXCLUDED.last_login_at
            RETURNING id
            """;

    private static final String FIND_PROFILE = "SELECT id, email, display_name, time_zone FROM app_user WHERE id = :id";

    private final JdbcClient jdbc;

    AppUserRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Creates the user on their first login; on later logins refreshes email, display name and
     * last login time. Returns the user's id either way.
     */
    UUID recordLogin(ProviderIdentity identity, Instant now) {
        return jdbc.sql(RECORD_LOGIN)
                .param("id", UUID.randomUUID())
                .param("provider", identity.provider())
                .param("subject", identity.subject())
                .param("email", identity.email())
                .param("displayName", identity.displayName())
                .param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                .query(UUID.class)
                .single();
    }

    Optional<UserProfile> findProfile(UUID userId) {
        return jdbc.sql(FIND_PROFILE)
                .param("id", userId)
                .query((rs, row) -> new UserProfile(
                        rs.getObject("id", UUID.class),
                        rs.getString("email"),
                        rs.getString("display_name"),
                        rs.getString("time_zone")))
                .optional();
    }
}
