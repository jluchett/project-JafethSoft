package com.jafethsoft.auth.config;

import com.jafethsoft.auth.application.LoginRateLimitService;
import com.jafethsoft.auth.application.SecurityAuditLogger;
import com.jafethsoft.auth.domain.UserAccountPort;
import com.jafethsoft.auth.web.ActiveUserSessionRegistry;
import com.jafethsoft.auth.web.HttpSessionManager;
import com.jafethsoft.auth.web.ProblemAccessDeniedHandler;
import com.jafethsoft.auth.web.ProblemAuthenticationEntryPoint;
import com.jafethsoft.auth.web.ProblemDetailResponseWriter;
import com.jafethsoft.auth.web.filter.AbsoluteSessionExpirationFilter;
import com.jafethsoft.auth.web.filter.CsrfCookieFilter;
import com.jafethsoft.auth.web.filter.LoginRateLimitFilter;
import com.jafethsoft.auth.web.filter.MustChangePasswordGuardFilter;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.annotation.web.configurers.SessionManagementConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.header.writers.ContentSecurityPolicyHeaderWriter;
import org.springframework.security.web.header.writers.DelegatingRequestMatcherHeaderWriter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.frameoptions.XFrameOptionsHeaderWriter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Configuracion de seguridad web y metodologica de JafethSoft Web (ADR-010, DEC-IMPL-14):
 * sesion HTTP stateful con cookie {@code HttpOnly; SameSite=Lax; Secure (prod)}, CSRF SPA
 * obligatorio en todos los {@code POST} (incluido {@code /login}), CORS restrictivo fail-closed
 * sin comodin {@code *}, rate limiting por IP, expiracion absoluta {@code 8h}, guardia
 * {@code must_change_password} y manejadores RFC 9457 ({@code 401}/{@code 403}).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties(AuthProperties.class)
public class SecurityConfig {

    @Bean
    public CsrfTokenRepository csrfTokenRepository(AuthProperties authProperties) {
        Objects.requireNonNull(authProperties, "authProperties no puede ser nulo");
        AuthProperties.Cookie cookieConfig = authProperties.cookie();
        CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repository.setCookiePath("/");
        repository.setCookieCustomizer(cookie -> cookie
                .sameSite(cookieConfig.sameSite())
                .secure(cookieConfig.secure()));
        return repository;
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(AuthProperties authProperties) {
        Objects.requireNonNull(authProperties, "authProperties no puede ser nulo");
        List<String> sanitizedOrigins = authProperties.cors().allowedOrigins().stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();

        for (String origin : sanitizedOrigins) {
            if (origin.contains("*")) {
                throw new IllegalStateException(
                        "Configuración CORS insegura: prohibido utilizar comodín '*' en "
                                + "app.auth.cors.allowed-origins con allowCredentials=true.");
            }
        }

        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(sanitizedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "OPTIONS"));
        config.setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN", "X-Correlation-Id"));
        config.setExposedHeaders(List.of("X-Correlation-Id", "Retry-After"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            CorsConfigurationSource corsConfigurationSource,
            CsrfTokenRepository csrfTokenRepository,
            SecurityContextRepository securityContextRepository,
            ProblemAuthenticationEntryPoint problemAuthenticationEntryPoint,
            ProblemAccessDeniedHandler problemAccessDeniedHandler,
            LoginRateLimitService loginRateLimitService,
            SecurityAuditLogger securityAuditLogger,
            ProblemDetailResponseWriter problemDetailResponseWriter,
            ActiveUserSessionRegistry activeUserSessionRegistry,
            HttpSessionManager httpSessionManager,
            UserAccountPort userAccountPort,
            AuthProperties authProperties,
            Clock clock,
            @Value("${springdoc.api-docs.enabled:false}") boolean apiDocsEnabled,
            @Value("${springdoc.swagger-ui.enabled:false}") boolean swaggerUiEnabled) throws Exception {

        LoginRateLimitFilter loginRateLimitFilter = new LoginRateLimitFilter(
                loginRateLimitService, securityAuditLogger, problemDetailResponseWriter);
        CsrfCookieFilter csrfCookieFilter = new CsrfCookieFilter();
        AbsoluteSessionExpirationFilter absoluteSessionExpirationFilter = new AbsoluteSessionExpirationFilter(
                activeUserSessionRegistry, httpSessionManager, problemDetailResponseWriter, authProperties, clock);
        MustChangePasswordGuardFilter mustChangePasswordGuardFilter = new MustChangePasswordGuardFilter(
                userAccountPort, httpSessionManager, activeUserSessionRegistry, problemDetailResponseWriter);

        RequestMatcher pdfEndpointMatcher = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.GET, "/api/v1/egresos/{numero}/pdf");

        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                        .csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler()))
                .securityContext(sc -> sc.securityContextRepository(securityContextRepository))
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .sessionFixation(SessionManagementConfigurer.SessionFixationConfigurer::changeSessionId))
                .headers(headers -> headers
                        .contentTypeOptions(Customizer.withDefaults())
                        .frameOptions(HeadersConfigurer.FrameOptionsConfig::disable)
                        .addHeaderWriter(new DelegatingRequestMatcherHeaderWriter(
                                pdfEndpointMatcher,
                                new XFrameOptionsHeaderWriter(XFrameOptionsHeaderWriter.XFrameOptionsMode.SAMEORIGIN)))
                        .addHeaderWriter(new DelegatingRequestMatcherHeaderWriter(
                                pdfEndpointMatcher,
                                new ContentSecurityPolicyHeaderWriter("default-src 'none'; frame-ancestors 'self'")))
                        .addHeaderWriter(new DelegatingRequestMatcherHeaderWriter(
                                new NegatedRequestMatcher(pdfEndpointMatcher),
                                new XFrameOptionsHeaderWriter(XFrameOptionsHeaderWriter.XFrameOptionsMode.DENY)))
                        .referrerPolicy(referrer -> referrer
                                .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                        .cacheControl(Customizer.withDefaults()))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(problemAuthenticationEntryPoint)
                        .accessDeniedHandler(problemAccessDeniedHandler))
                .addFilterBefore(loginRateLimitFilter, CsrfFilter.class)
                .addFilterAfter(csrfCookieFilter, CsrfFilter.class)
                .addFilterAfter(absoluteSessionExpirationFilter, AnonymousAuthenticationFilter.class)
                .addFilterBefore(mustChangePasswordGuardFilter, AuthorizationFilter.class)
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(HttpMethod.GET, "/actuator/health").permitAll();
                    if (apiDocsEnabled) {
                        auth.requestMatchers(HttpMethod.GET, "/v3/api-docs", "/v3/api-docs/**").permitAll();
                    }
                    if (swaggerUiEnabled) {
                        auth.requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**").permitAll();
                    }
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/auth/csrf").permitAll();
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll();
                    auth.anyRequest().authenticated();
                });

        return http.build();
    }
}
