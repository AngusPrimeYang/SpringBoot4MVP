package com.angusyang.baseplate.platform.security;

import com.angusyang.baseplate.auth.PersonalAccessTokenFilter;
import com.angusyang.baseplate.platform.error.ErrorCode;
import com.angusyang.baseplate.platform.error.ProblemDetailWriter;
import com.angusyang.baseplate.platform.web.TraceIdFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;
import java.util.Optional;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    JwtDecoder jwtDecoder(JwtService jwtService) {
        return NimbusJwtDecoder.withSecretKey(jwtService.secretKey()).build();
    }

    @Bean
    AuditorAware<String> auditorAware() {
        return () -> {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            return Optional.ofNullable(auth)
                    .filter(Authentication::isAuthenticated)
                    .map(Authentication::getName)
                    .filter(name -> !"anonymousUser".equals(name));
        };
    }

    /**
     * The PAT filter runs only inside the security chain (added below);
     * disable Boot's automatic servlet-container registration of the
     * @Component so it does not also run outside the chain.
     */
    @Bean
    FilterRegistrationBean<PersonalAccessTokenFilter> patFilterRegistration(
            PersonalAccessTokenFilter filter) {
        FilterRegistrationBean<PersonalAccessTokenFilter> registration =
                new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, SecurityProperties properties,
                                    JwtDecoder jwtDecoder,
                                    PersonalAccessTokenFilter patFilter) throws Exception {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("roles");
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);

        // PATs (bp_pat_...) are authenticated by PersonalAccessTokenFilter;
        // the JWT bearer filter must not try to decode them as JWTs.
        DefaultBearerTokenResolver defaultResolver = new DefaultBearerTokenResolver();
        BearerTokenResolver resolver = request ->
                PersonalAccessTokenFilter.extractPat(request) != null
                        ? null : defaultResolver.resolve(request);

        http
            .addFilterBefore(patFilter, BearerTokenAuthenticationFilter.class)
            .csrf(csrf -> csrf.disable())
            .cors(cors -> cors.configurationSource(corsSource(properties)))
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(headers -> headers.frameOptions(frame -> frame.deny()))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                .requestMatchers("/api/**").access(patScopeAuthorization())
                .anyRequest().denyAll())
            .oauth2ResourceServer(oauth -> oauth
                .bearerTokenResolver(resolver)
                .jwt(jwt -> jwt.decoder(jwtDecoder).jwtAuthenticationConverter(converter))
                .authenticationEntryPoint((req, res, ex) ->
                        ProblemDetailWriter.write(res, ErrorCode.UNAUTHENTICATED))
                .accessDeniedHandler((req, res, ex) ->
                        ProblemDetailWriter.write(res, ErrorCode.FORBIDDEN)))
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, e) ->
                        ProblemDetailWriter.write(res, ErrorCode.UNAUTHENTICATED))
                .accessDeniedHandler((req, res, e) ->
                        ProblemDetailWriter.write(res, ErrorCode.FORBIDDEN)));
        return http.build();
    }

    /** One PAT-accessible endpoint: HTTP method + path pattern + required scope. */
    private record PatRule(HttpMethod method, String pattern, String scope) {}

    /**
     * The complete list of endpoints a PAT may ever reach, with the scope
     * each requires. This table is the single declaration point for PAT
     * access: anything under /api/** not listed here is denied to PATs by
     * default, so a new endpoint is closed to PATs until someone adds a
     * row — forgetting to declare a scope can no longer leave a PAT
     * unrestricted. Approve/reject and token management are deliberately
     * absent (and also role-guarded). JWT authentications are unaffected.
     */
    private static final List<PatRule> PAT_RULES = List.of(
            new PatRule(HttpMethod.GET, "/api/applications", PatScopes.APPLICATIONS_READ),
            new PatRule(HttpMethod.GET, "/api/applications/*", PatScopes.APPLICATIONS_READ),
            new PatRule(HttpMethod.POST, "/api/applications", PatScopes.APPLICATIONS_WRITE),
            new PatRule(HttpMethod.PUT, "/api/applications/*", PatScopes.APPLICATIONS_WRITE),
            new PatRule(HttpMethod.DELETE, "/api/applications/*", PatScopes.APPLICATIONS_WRITE),
            new PatRule(HttpMethod.POST, "/api/applications/*/submit", PatScopes.APPLICATIONS_WRITE));

    private AuthorizationManager<RequestAuthorizationContext> patScopeAuthorization() {
        AntPathMatcher matcher = new AntPathMatcher();
        return (authentication, context) -> {
            Authentication auth = authentication.get();
            boolean authenticated = auth != null && auth.isAuthenticated()
                    && !"anonymousUser".equals(auth.getName());
            if (!authenticated) {
                return new AuthorizationDecision(false);
            }
            boolean pat = auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().startsWith(PatScopes.AUTHORITY_PREFIX));
            if (!pat) {
                return new AuthorizationDecision(true);
            }
            var request = context.getRequest();
            String path = request.getRequestURI()
                    .substring(request.getContextPath().length());
            boolean granted = PAT_RULES.stream()
                    .filter(rule -> rule.method().matches(request.getMethod()))
                    .filter(rule -> matcher.match(rule.pattern(), path))
                    .anyMatch(rule -> auth.getAuthorities().stream()
                            .anyMatch(a -> PatScopes.authority(rule.scope())
                                    .equals(a.getAuthority())));
            return new AuthorizationDecision(granted);
        };
    }

    private CorsConfigurationSource corsSource(SecurityProperties properties) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(properties.corsAllowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", TraceIdFilter.HEADER));
        config.setExposedHeaders(List.of(TraceIdFilter.HEADER));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
