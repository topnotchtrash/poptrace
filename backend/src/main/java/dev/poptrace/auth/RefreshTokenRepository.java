package dev.poptrace.auth;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores refresh tokens by their SHA-256 hash. Never sees a token itself. */
@Repository
class RefreshTokenRepository {

    /** The user and family of a refresh token that was just used up by a rotation. */
    record Claimed(UUID userId, UUID familyId) {}

    private static final String INSERT = """
            INSERT INTO refresh_token (id, user_id, family_id, token_hash, expires_at, created_at)
            VALUES (:id, :userId, :familyId, :hash, :expiresAt, :createdAt)
            """;

    // One statement both checks and revokes, so two concurrent refreshes with the same token
    // cannot both succeed: the second finds revoked_at already set.
    private static final String CLAIM = """
            UPDATE refresh_token SET revoked_at = :now
            WHERE token_hash = :hash AND revoked_at IS NULL AND expires_at > :now
            RETURNING user_id, family_id
            """;

    private static final String FAMILY_OF = "SELECT family_id FROM refresh_token WHERE token_hash = :hash";

    private static final String REVOKE_FAMILY = """
            UPDATE refresh_token SET revoked_at = :now
            WHERE family_id = :familyId AND revoked_at IS NULL
            """;

    private final JdbcClient jdbc;

    RefreshTokenRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void insert(UUID userId, UUID familyId, byte[] hash, Instant createdAt, Instant expiresAt) {
        jdbc.sql(INSERT)
                .param("id", UUID.randomUUID())
                .param("userId", userId)
                .param("familyId", familyId)
                .param("hash", hash)
                .param("expiresAt", utc(expiresAt))
                .param("createdAt", utc(createdAt))
                .update();
    }

    /** Revokes the token if it is currently valid, returning whose it was; empty otherwise. */
    Optional<Claimed> claim(byte[] hash, Instant now) {
        return jdbc.sql(CLAIM)
                .param("hash", hash)
                .param("now", utc(now))
                .query((rs, row) ->
                        new Claimed(rs.getObject("user_id", UUID.class), rs.getObject("family_id", UUID.class)))
                .optional();
    }

    Optional<UUID> familyOf(byte[] hash) {
        return jdbc.sql(FAMILY_OF).param("hash", hash).query(UUID.class).optional();
    }

    void revokeFamily(UUID familyId, Instant now) {
        jdbc.sql(REVOKE_FAMILY)
                .param("familyId", familyId)
                .param("now", utc(now))
                .update();
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
