package dev.poptrace.auth;

import java.time.Clock;
import java.util.UUID;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
class LoginRecorder {

    private final AppUserRepository users;
    private final Clock clock;

    LoginRecorder(AppUserRepository users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    /** Records a successful provider login and returns the PopTrace user id. */
    UUID record(String provider, String subject, String email, String displayName) {
        if (!StringUtils.hasText(subject)) {
            throw missingSubject();
        }
        return users.recordLogin(new ProviderIdentity(provider, subject, email, displayName), clock.instant());
    }

    static OAuth2AuthenticationException missingSubject() {
        return invalidUserInfo("The provider returned no subject");
    }

    static OAuth2AuthenticationException missingUser() {
        return invalidUserInfo("The provider returned no user");
    }

    private static OAuth2AuthenticationException invalidUserInfo(String description) {
        OAuth2Error error = new OAuth2Error("invalid_user_info_response", description, null);
        return new OAuth2AuthenticationException(error, error.toString());
    }
}
