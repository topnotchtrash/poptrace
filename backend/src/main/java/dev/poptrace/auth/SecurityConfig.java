package dev.poptrace.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;

@Configuration(proxyBeanMethods = false)
class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    // Setting an explicit entry point also stops Spring from generating its own login and
    // logout pages, which would otherwise be public.
    private static final AuthenticationEntryPoint UNAUTHORIZED =
            (request, response, exception) -> JsonErrors.write(response, 401, "unauthorized");

    /**
     * /api/** never reads the OAuth login session; spec 003 adds bearer tokens here. Until then
     * every /api request is unauthenticated. With no cookie-based authentication on these paths
     * there is nothing for CSRF protection to guard.
     */
    @Bean
    @Order(1)
    SecurityFilterChain apiSecurity(HttpSecurity http) throws Exception {
        return http.securityMatcher("/api/**")
                .authorizeHttpRequests(requests -> requests.anyRequest().authenticated())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(UNAUTHORIZED))
                .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain webSecurity(
            HttpSecurity http,
            OAuth2LoginUserService oauth2Users,
            OidcLoginUserService oidcUsers,
            @Value("${poptrace.app-base-url}") String appBaseUrl)
            throws Exception {
        SimpleUrlAuthenticationSuccessHandler toApp = new SimpleUrlAuthenticationSuccessHandler(appBaseUrl);
        // Never redirect to a URL taken from the request.
        toApp.setAlwaysUseDefaultTargetUrl(true);
        return http.authorizeHttpRequests(requests -> requests.requestMatchers(HttpMethod.GET, "/actuator/health")
                        .permitAll()
                        .requestMatchers("/oauth2/authorization/**", "/login/oauth2/code/**", "/error")
                        .permitAll()
                        .anyRequest()
                        .authenticated())
                .oauth2Login(login -> login.userInfoEndpoint(
                                userInfo -> userInfo.userService(oauth2Users).oidcUserService(oidcUsers))
                        .successHandler(toApp)
                        .failureHandler(SecurityConfig::loginFailed))
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(UNAUTHORIZED))
                .build();
    }

    private static void loginFailed(
            HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException {
        // Log only the error code: descriptions can echo provider claims. The code itself can
        // come from the callback URL, so it is reduced to safe characters.
        String code = exception instanceof OAuth2AuthenticationException oauth
                ? oauth.getError().getErrorCode()
                : "authentication_failed";
        log.info("OAuth login rejected: {}", code.replaceAll("[^A-Za-z0-9_]", "_"));
        JsonErrors.write(response, 401, "login_failed");
    }
}
