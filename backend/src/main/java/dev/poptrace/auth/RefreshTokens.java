package dev.poptrace.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Refresh-token lifecycle: issue at login, rotate on every refresh, revoke a whole family on
 * reuse or logout. Tokens are opaque random strings; only their SHA-256 hash is stored.
 */
@Service
class RefreshTokens {

    static final Duration LIFETIME = Duration.ofDays(30);

    private static final int TOKEN_BYTES = 32;

    /** A successful rotation: whose token it was and the new token that replaces it. */
    record Rotated(UUID userId, String refreshToken) {}

    private final SecureRandom random = new SecureRandom();
    private final RefreshTokenRepository tokens;
    private final Clock clock;

    RefreshTokens(RefreshTokenRepository tokens, Clock clock) {
        this.tokens = tokens;
        this.clock = clock;
    }

    /** Starts a new family for a fresh login and returns its first token. */
    @Transactional
    String issueForLogin(UUID userId) {
        return issue(userId, UUID.randomUUID(), now());
    }

    /**
     * Replaces a valid token with a new one in the same family. If the token is known but no
     * longer valid (already rotated, revoked or expired), its whole family is revoked: a rotated
     * token coming back means it was copied, and we cannot tell the thief from the owner.
     */
    @Transactional
    Optional<Rotated> rotate(String presented) {
        Instant now = now();
        byte[] hash = hash(presented);
        Optional<RefreshTokenRepository.Claimed> claimed = tokens.claim(hash, now);
        if (claimed.isEmpty()) {
            tokens.familyOf(hash).ifPresent(family -> tokens.revokeFamily(family, now));
            return Optional.empty();
        }
        UUID userId = claimed.get().userId();
        return Optional.of(new Rotated(userId, issue(userId, claimed.get().familyId(), now)));
    }

    /** Revokes the family of the presented token, if it is one we issued. */
    @Transactional
    void revokeFamilyOf(String presented) {
        Instant now = now();
        tokens.familyOf(hash(presented)).ifPresent(family -> tokens.revokeFamily(family, now));
    }

    private String issue(UUID userId, UUID familyId, Instant now) {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.insert(userId, familyId, hash(token), now, now.plus(LIFETIME));
        return token;
    }

    // Postgres keeps microseconds; truncating keeps expires_at - created_at exactly LIFETIME.
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private static byte[] hash(String token) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by every Java platform", e);
        }
    }
}
