package com.jafethsoft.auth.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Linea base <em>fail-closed</em> de Spring Security para la subtarea E3.1 (ADR-010).
 *
 * <p>Alcance E3.1: desactiva {@code formLogin} y {@code httpBasic} (evitando redirecciones
 * {@code 302 /login}, cabeceras {@code WWW-Authenticate: Basic} y usuarios en memoria con
 * contraseñas generadas en logs), mantiene la proteccion CSRF activa por defecto, expone
 * exclusivamente {@code GET /actuator/health} y la documentacion OpenAPI/Swagger solo cuando
 * {@code springdoc.api-docs.enabled=true} (en {@code prod} es literalmente {@code false}), y
 * deniega cualquier otra solicitud mediante {@code anyRequest().authenticated()}.</p>
 *
 * <p>Esta configuracion sera extendida en la subtarea E3.2 para incorporar endpoints
 * {@code /api/v1/auth/*}, soporte CSRF para SPA, CORS restringido por origen, filtros de
 * rate-limit/expiracion absoluta/cambio obligatorio de contraseña y manejadores RFC 9457.</p>
 */
@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(AuthProperties.class)
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @Value("${springdoc.api-docs.enabled:false}") boolean apiDocsEnabled) throws Exception {
        http
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(HttpMethod.GET, "/actuator/health").permitAll();
                    if (apiDocsEnabled) {
                        auth.requestMatchers(
                                HttpMethod.GET,
                                "/v3/api-docs",
                                "/v3/api-docs/**",
                                "/swagger-ui.html",
                                "/swagger-ui/**").permitAll();
                    }
                    auth.anyRequest().authenticated();
                });

        return http.build();
    }

    /**
     * Provee un {@link UserDetailsService} <em>fail-closed</em> para la linea base E3.1,
     * evitando que {@code UserDetailsServiceAutoConfiguration} registre un usuario en memoria
     * con contraseña autogenerada en logs. Sera reemplazado por autenticacion contra
     * PostgreSQL en E3.2.
     */
    @Bean
    @ConditionalOnMissingBean(UserDetailsService.class)
    public UserDetailsService failClosedBaselineUserDetailsService() {
        return username -> {
            throw new UsernameNotFoundException(
                    "Autenticación interactiva no habilitada en la línea base de seguridad E3.1.");
        };
    }
}
