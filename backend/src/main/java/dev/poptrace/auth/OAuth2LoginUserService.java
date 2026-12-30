package dev.poptrace.auth;

import java.util.Map;
import java.util.UUID;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** Plain OAuth2 logins (GitHub): the subject is the provider's user-name attribute, "id" for GitHub. */
@Component
class OAuth2LoginUserService implements OAuth2UserService<OAuth2UserRequest, OAuth2User> {

    private final DefaultOAuth2UserService delegate = new DefaultOAuth2UserService();
    private final LoginRecorder logins;

    OAuth2LoginUserService(LoginRecorder logins) {
        this.logins = logins;
        // Without this check a missing subject makes Spring throw IllegalArgumentException,
        // which surfaces as a 500 instead of a rejected login.
        delegate.setAttributesConverter(request -> attributes -> {
            if (!StringUtils.hasText(text(attributes, subjectAttribute(request)))) {
                throw LoginRecorder.missingSubject();
            }
            return attributes;
        });
    }

    @Override
    public OAuth2User loadUser(OAuth2UserRequest request) {
        OAuth2User user = delegate.loadUser(request);
        if (user == null) {
            throw LoginRecorder.missingUser();
        }
        String subjectAttribute = subjectAttribute(request);
        Map<String, Object> attributes = user.getAttributes();
        UUID userId = logins.record(
                request.getClientRegistration().getRegistrationId(),
                text(attributes, subjectAttribute),
                text(attributes, "email"),
                text(attributes, "name"));
        return new PopTraceOAuth2User(userId, user.getAuthorities(), attributes, subjectAttribute);
    }

    private static String subjectAttribute(OAuth2UserRequest request) {
        return request.getClientRegistration()
                .getProviderDetails()
                .getUserInfoEndpoint()
                .getUserNameAttributeName();
    }

    private static String text(Map<String, Object> attributes, String key) {
        Object value = attributes.get(key);
        return value == null ? null : value.toString();
    }
}
