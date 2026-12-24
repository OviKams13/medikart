package com.medikart.security;

import com.medikart.common.ApiPaths;
import com.medikart.user.UserRole;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.client.RestTemplate;

/**
 * HTTP security of the API (report §10.1): stateless, with Firebase ID tokens as bearer tokens.
 *
 * <p><b>Who can call what</b> (first matching rule wins):
 *
 * <ol>
 *   <li>{@code GET /health} and {@code GET /app-config} (plan 4.11) and, while enabled, the API
 *       documentation (plan 4.10): public. A token sent to them is not even read, so an expired
 *       token cannot break the startup of the app.
 *   <li>{@code POST /users/me} (plan 5.6): any valid token. It is the one route a person without
 *       an account yet can call: it creates the account.
 *   <li>{@code /users/me/**}: an existing, not deleted account, any role.
 *   <li>{@code /doctor/me/**}: role DOCTOR. {@code /admin/**} and {@code /actuator/**}: role ADMIN.
 *   <li>{@code GET /specialties} and {@code GET /symptoms} (plan 6.7): an account, any role.
 *   <li>Every other route (the patient routes): role PATIENT.
 * </ol>
 *
 * Roles come from {@code users.role} only (see {@link AccountAuthenticationConverter}). Rule 1
 * apart, no token means 401 {@code UNAUTHENTICATED} and a valid token without the right role (or
 * without an account) means 403 {@code FORBIDDEN} (a deleted account: {@code ACCOUNT_DELETED}, plan 5.14), both in the single
 * error format (plan 4.9). The report is silent on what a person without an account may call;
 * only the account creation is allowed (see the explanations of 5.5).
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfig {

    private static final String USERS_ME = ApiPaths.BASE + "/users/me";

    @Bean
    SecurityFilterChain apiSecurityFilterChain(
            HttpSecurity http,
            ApiAuthenticationEntryPoint entryPoint,
            ApiAccessDeniedHandler accessDeniedHandler,
            ApiAuthenticationFailureHandler failureHandler,
            AccountAuthenticationConverter authenticationConverter,
            @Value("${springdoc.api-docs.enabled:true}") boolean apiDocsEnabled,
            @Value("${springdoc.swagger-ui.enabled:true}") boolean swaggerUiEnabled)
            throws Exception {
        List<RequestMatcher> publicRoutes = publicRoutes(apiDocsEnabled, swaggerUiEnabled);
        return http.csrf(AbstractHttpConfigurer::disable) // no cookie, no session: nothing to forge
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(handling ->
                        handling.authenticationEntryPoint(entryPoint).accessDeniedHandler(accessDeniedHandler))
                // Plan 5.4: the bearer token is a Firebase ID token, checked by firebaseJwtDecoder
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .bearerTokenResolver(bearerTokenResolver(new OrRequestMatcher(publicRoutes)))
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(authenticationConverter))
                        // the configurer has no setter for the failure handler: set it on the filter
                        .withObjectPostProcessor(new ObjectPostProcessor<BearerTokenAuthenticationFilter>() {
                            @Override
                            public <O extends BearerTokenAuthenticationFilter> O postProcess(O filter) {
                                filter.setAuthenticationFailureHandler(failureHandler);
                                return filter;
                            }
                        }))
                .authorizeHttpRequests(requests -> {
                    requests.requestMatchers(publicRoutes.toArray(RequestMatcher[]::new))
                            .permitAll();
                    // Plan 5.5: roles come from users.role (AccountAuthenticationConverter)
                    requests.requestMatchers(HttpMethod.POST, USERS_ME).authenticated();
                    requests.requestMatchers(USERS_ME, USERS_ME + "/**")
                            .hasAnyRole(UserRole.PATIENT.name(), UserRole.DOCTOR.name(), UserRole.ADMIN.name());
                    requests.requestMatchers(ApiPaths.BASE + "/doctor/me/**").hasRole(UserRole.DOCTOR.name());
                    requests.requestMatchers(ApiPaths.BASE + "/admin/**", "/actuator/**")
                            .hasRole(UserRole.ADMIN.name());
                    // Plan 6.7: reference data, shared by the three spaces
                    requests.requestMatchers(
                                    HttpMethod.GET, ApiPaths.BASE + "/specialties", ApiPaths.BASE + "/symptoms")
                            .hasAnyRole(UserRole.PATIENT.name(), UserRole.DOCTOR.name(), UserRole.ADMIN.name());
                    requests.anyRequest().hasRole(UserRole.PATIENT.name());
                })
                .build();
    }

    /** The only routes that need no token (report §10.1), as request matchers. */
    private static List<RequestMatcher> publicRoutes(boolean apiDocsEnabled, boolean swaggerUiEnabled) {
        PathPatternRequestMatcher.Builder paths = PathPatternRequestMatcher.withDefaults();
        List<RequestMatcher> matchers = new ArrayList<>();
        matchers.add(paths.matcher(HttpMethod.GET, ApiPaths.BASE + "/health"));
        matchers.add(paths.matcher(HttpMethod.GET, ApiPaths.BASE + "/app-config"));
        // API documentation: public only while enabled (dev). Switch both off in production.
        if (apiDocsEnabled) {
            matchers.add(paths.matcher(HttpMethod.GET, "/v3/api-docs"));
            matchers.add(paths.matcher(HttpMethod.GET, "/v3/api-docs/**"));
        }
        if (swaggerUiEnabled) {
            matchers.add(paths.matcher(HttpMethod.GET, "/swagger-ui.html"));
            matchers.add(paths.matcher(HttpMethod.GET, "/swagger-ui/**"));
        }
        return matchers;
    }

    /**
     * Reads {@code Authorization: Bearer ...}, except on the public routes: a stale token that the
     * app still sends there must not turn a public answer into a 401.
     */
    private static BearerTokenResolver bearerTokenResolver(RequestMatcher publicRoutes) {
        DefaultBearerTokenResolver standard = new DefaultBearerTokenResolver();
        return request -> publicRoutes.matches(request) ? null : standard.resolve(request);
    }

    /**
     * Verifies Firebase ID tokens (plan 5.4): RS256 signature with Google's public keys (downloaded
     * on the first token, then cached; no network access at startup), then the checks of
     * {@link FirebaseTokenValidators}. No Firebase Admin SDK and no service account key: the only
     * setting is the project id.
     */
    @Bean
    JwtDecoder firebaseJwtDecoder(FirebaseProperties properties, Clock clock) {
        SimpleClientHttpRequestFactory http = new SimpleClientHttpRequestFactory();
        http.setConnectTimeout(5_000);
        http.setReadTimeout(5_000);
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(properties.jwkSetUri())
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .restOperations(new RestTemplate(http))
                .build();
        decoder.setJwtValidator(FirebaseTokenValidators.create(properties, clock));
        return decoder;
    }

    /**
     * Users come from Firebase tokens, never from a local list. An empty manager keeps Spring Boot
     * from creating its default user and logging a generated password.
     */
    @Bean
    UserDetailsService noLocalUsers() {
        return new InMemoryUserDetailsManager();
    }
}
