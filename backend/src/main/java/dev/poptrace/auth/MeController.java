package dev.poptrace.auth;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class MeController {

    private final AppUserRepository users;

    MeController(AppUserRepository users) {
        this.users = users;
    }

    /** The caller's own profile. The id comes only from the verified token, never the request. */
    @GetMapping("/api/me")
    ResponseEntity<?> me(@AuthenticationPrincipal Jwt accessToken) {
        // The token validator already requires a UUID subject; this only guards the types.
        String subject = accessToken.getSubject();
        Optional<UserProfile> profile =
                subject == null ? Optional.empty() : users.findProfile(UUID.fromString(subject));
        return profile.<ResponseEntity<?>>map(ResponseEntity::ok)
                // Also covers a correctly signed token for a user that no longer exists.
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "unauthorized")));
    }
}
