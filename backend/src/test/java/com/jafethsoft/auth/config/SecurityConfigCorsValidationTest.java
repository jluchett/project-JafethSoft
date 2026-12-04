package com.jafethsoft.auth.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

/**
 * Pruebas unitarias de validacion fail-fast de CORS en {@link SecurityConfig} (ADR-010, SEC-E3-01):
 * prohibicion absoluta de comodin '*', modo fail-closed con lista vacia y politica estricta de credenciales.
 */
class SecurityConfigCorsValidationTest {

    private final SecurityConfig securityConfig = new SecurityConfig();

    @ParameterizedTest
    @ValueSource(strings = {"*", " * ", "https://*.jafethsoft.local", "http://localhost:*"})
    void shouldFailFastWhenAllowedOriginsContainsWildcard(String wildcardOrigin) {
        AuthProperties props = propertiesWithOrigins(List.of("http://localhost:5173", wildcardOrigin));

        assertThatThrownBy(() -> securityConfig.corsConfigurationSource(props))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("*");
    }

    @Test
    void shouldConfigureFailClosedEmptyOriginsWhenNotProvided() {
        CorsConfigurationSource source = securityConfig.corsConfigurationSource(propertiesWithOrigins(List.of()));
        CorsConfiguration cors = source.getCorsConfiguration(new MockHttpServletRequest("GET", "/api/v1/auth/me"));

        assertThat(cors).isNotNull();
        assertThat(cors.getAllowedOrigins()).isEmpty();
        assertThat(cors.getAllowCredentials()).isTrue();
    }

    @Test
    void shouldConfigureExplicitOriginsAllowedMethodsAndExposedHeaders() {
        CorsConfigurationSource source = securityConfig.corsConfigurationSource(
                propertiesWithOrigins(List.of(" http://localhost:5173 ", "")));
        CorsConfiguration cors = source.getCorsConfiguration(new MockHttpServletRequest("POST", "/api/v1/auth/login"));

        assertThat(cors).isNotNull();
        assertThat(cors.getAllowedOrigins()).containsExactly("http://localhost:5173");
        assertThat(cors.getAllowedMethods()).containsExactlyInAnyOrder("GET", "POST", "OPTIONS");
        assertThat(cors.getAllowedHeaders()).containsExactlyInAnyOrder(
                "Content-Type", "X-XSRF-TOKEN", "X-Correlation-Id");
        assertThat(cors.getExposedHeaders()).containsExactlyInAnyOrder("X-Correlation-Id", "Retry-After");
        assertThat(cors.getAllowCredentials()).isTrue();
    }

    private AuthProperties propertiesWithOrigins(List<String> origins) {
        return new AuthProperties(
                new AuthProperties.Bootstrap(false, null, null, null),
                new AuthProperties.Cookie(false, "Lax"),
                new AuthProperties.Cors(origins),
                new AuthProperties.Session(8),
                new AuthProperties.BruteForce(5, 15),
                new AuthProperties.RateLimit(20, 15, 10_000));
    }
}
