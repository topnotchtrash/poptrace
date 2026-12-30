package dev.poptrace.auth;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/** Signing and verification of access tokens: HS256 with the key from JWT_SECRET. */
@Configuration(proxyBeanMethods = false)
final class AccessTokenConfig {

    static final MacAlgorithm ALGORITHM = MacAlgorithm.HS256;

    // HS256 needs a key at least as long as its 256-bit output to keep its full strength.
    private static final int MIN_SECRET_BYTES = 32;

    private final SecretKey key;

    AccessTokenConfig(@Value("${poptrace.jwt-secret:}") String secret) {
        this.key = signingKey(secret);
    }

    @Bean
    JwtEncoder accessTokenEncoder() {
        return NimbusJwtEncoder.withSecretKey(key).algorithm(ALGORITHM).build();
    }

    @Bean
    JwtDecoder accessTokenDecoder(Clock clock) {
        NimbusJwtDecoder decoder =
                NimbusJwtDecoder.withSecretKey(key).macAlgorithm(ALGORITHM).build();
        JwtTimestampValidator timestamps = new JwtTimestampValidator();
        timestamps.setClock(clock);
        timestamps.setAllowEmptyExpiryClaim(false);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(timestamps, AccessTokenConfig::subjectIsUserId));
        return decoder;
    }

    // The message names the variable and the rule, never the value.
    private static SecretKey signingKey(String secret) {
        if (secret == null || secret.isEmpty()) {
            throw new IllegalStateException(
                    "JWT_SECRET is not set. Set it to a random value of at least " + MIN_SECRET_BYTES + " bytes.");
        }
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET is too short: it must be at least " + MIN_SECRET_BYTES
                    + " bytes, but has " + bytes.length + ".");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    private static OAuth2TokenValidatorResult subjectIsUserId(Jwt jwt) {
        String subject = jwt.getSubject();
        if (subject != null) {
            try {
                UUID.fromString(subject);
                return OAuth2TokenValidatorResult.success();
            } catch (IllegalArgumentException notAUuid) {
                // Falls through to the failure below.
            }
        }
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Bad subject", null));
    }
}
