package dev.poptrace.auth;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/**
 * After a provider login: start a refresh-token family, hand its first token to the browser as
 * the refresh cookie, and send the browser to the web app, which then calls refresh.
 */
@Component
class LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final RefreshTokens refreshTokens;
    private final RefreshCookies cookies;
    private final SimpleUrlAuthenticationSuccessHandler toApp;

    LoginSuccessHandler(
            RefreshTokens refreshTokens, RefreshCookies cookies, @Value("${poptrace.app-base-url}") String appBaseUrl) {
        this.refreshTokens = refreshTokens;
        this.cookies = cookies;
        this.toApp = new SimpleUrlAuthenticationSuccessHandler(appBaseUrl);
        // Never redirect to a URL taken from the request.
        this.toApp.setAlwaysUseDefaultTargetUrl(true);
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException, ServletException {
        if (!(authentication.getPrincipal() instanceof PopTraceUser user)) {
            throw new IllegalStateException("OAuth login produced an unexpected principal type");
        }
        String refreshToken = refreshTokens.issueForLogin(user.userId());
        response.addHeader(
                HttpHeaders.SET_COOKIE, cookies.withToken(refreshToken).toString());
        toApp.onAuthenticationSuccess(request, response, authentication);
    }
}
