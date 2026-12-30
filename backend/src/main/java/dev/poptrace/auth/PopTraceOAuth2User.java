package dev.poptrace.auth;

import java.io.Serial;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;

/** The signed-in principal for plain OAuth2 logins, carrying the PopTrace user id. */
public final class PopTraceOAuth2User extends DefaultOAuth2User implements PopTraceUser {

    @Serial
    private static final long serialVersionUID = 1L;

    private final UUID userId;

    PopTraceOAuth2User(
            UUID userId,
            Collection<? extends GrantedAuthority> authorities,
            Map<String, Object> attributes,
            String nameAttributeKey) {
        super(authorities, attributes, nameAttributeKey);
        this.userId = userId;
    }

    @Override
    public UUID userId() {
        return userId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null || getClass() != other.getClass() || !super.equals(other)) {
            return false;
        }
        return userId.equals(((PopTraceOAuth2User) other).userId);
    }

    @Override
    public int hashCode() {
        return 31 * super.hashCode() + userId.hashCode();
    }

    // Spring Security logs the principal at DEBUG. The inherited toString prints the full
    // provider response, so only the user id is shown.
    @Override
    public String toString() {
        return "PopTraceOAuth2User[userId=" + userId + "]";
    }
}
