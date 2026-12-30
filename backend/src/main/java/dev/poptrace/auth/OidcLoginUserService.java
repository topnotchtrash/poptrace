package dev.poptrace.auth;

import java.util.UUID;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;

/** OpenID Connect logins (Google): the subject is the ID token's "sub" claim. */
@Component
class OidcLoginUserService implements OAuth2UserService<OidcUserRequest, OidcUser> {

    private final OidcUserService delegate = new OidcUserService();
    private final LoginRecorder logins;

    OidcLoginUserService(LoginRecorder logins) {
        this.logins = logins;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest request) {
        OidcUser user = delegate.loadUser(request);
        if (user == null) {
            throw LoginRecorder.missingUser();
        }
        UUID userId = logins.record(
                request.getClientRegistration().getRegistrationId(),
                user.getSubject(),
                user.getEmail(),
                user.getFullName());
        return new PopTraceOidcUser(userId, user.getAuthorities(), user.getIdToken(), user.getUserInfo());
    }
}
