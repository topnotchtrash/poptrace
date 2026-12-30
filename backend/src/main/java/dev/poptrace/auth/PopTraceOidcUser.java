package dev.poptrace.auth;

import java.io.Serial;
import java.util.Collection;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.oidc.IdTokenClaimNames;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

/** The signed-in principal for OpenID Connect logins, carrying the PopTrace user id. */
public final class PopTraceOidcUser extends DefaultOidcUser implements PopTraceUser {

    @Serial
    private static final long serialVersionUID = 1L;

    private final UUID userId;

    PopTraceOidcUser(
            UUID userId,
            Collection<? extends GrantedAuthority> authorities,
            OidcIdToken idToken,
            OidcUserInfo userInfo) {
        super(authorities, idToken, userInfo, IdTokenClaimNames.SUB);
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
        return userId.equals(((PopTraceOidcUser) other).userId);
    }

    @Override
    public int hashCode() {
        return 31 * super.hashCode() + userId.hashCode();
    }

    // Spring Security logs the principal at DEBUG. The inherited toString prints the ID token
    // claims and user info, so only the user id is shown.
    @Override
    public String toString() {
        return "PopTraceOidcUser[userId=" + userId + "]";
    }
}
