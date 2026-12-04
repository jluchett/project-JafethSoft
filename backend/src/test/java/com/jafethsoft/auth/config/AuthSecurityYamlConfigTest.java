package com.jafethsoft.auth.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

/**
 * Pruebas unitarias de endurecimiento de configuracion YAML de seguridad (ADR-010, SEC-E1-01):
 * valida literales obligatorios en prod y base, politica de cookies/sesion, ausencia de secretos
 * o marcadores change_me en todos los perfiles.
 */
class AuthSecurityYamlConfigTest {

    @Test
    void baseApplicationYamlMustHardenSessionCookieForwardHeadersAndFlywayWithoutSecrets() throws IOException {
        Properties props = loadYamlProperties("application.yml");
        String raw = readYamlRaw("application.yml");

        assertLiteralProperty(props, raw, "spring.flyway.clean-disabled", "true", "clean-disabled: true");
        assertLiteralProperty(props, raw, "server.forward-headers-strategy", "none", "forward-headers-strategy: none");
        assertLiteralProperty(props, raw, "server.servlet.session.cookie.http-only", "true", "http-only: true");
        assertThat(props.getProperty("server.servlet.session.cookie.path")).isEqualTo("/");
        assertThat(props.getProperty("server.servlet.session.timeout")).isEqualTo("${SESSION_TIMEOUT:30m}");
        assertThat(props.getProperty("server.servlet.session.cookie.same-site")).isEqualTo("${COOKIE_SAME_SITE:Lax}");
        assertThat(props.getProperty("server.servlet.session.cookie.secure")).isEqualTo("${COOKIE_SECURE:false}");

        assertThat(props.getProperty("app.auth.bootstrap.enabled")).isEqualTo("true");
        assertThat(props.getProperty("app.auth.bootstrap.admin-code")).isEqualTo("${APP_BOOTSTRAP_ADMIN_CODE:}");
        assertThat(props.getProperty("app.auth.bootstrap.admin-name")).isEqualTo("${APP_BOOTSTRAP_ADMIN_NAME:}");
        assertThat(props.getProperty("app.auth.bootstrap.admin-password"))
                .isEqualTo("${APP_BOOTSTRAP_ADMIN_PASSWORD:}");
        assertThat(props.getProperty("app.auth.cookie.secure")).isEqualTo("${COOKIE_SECURE:false}");
        assertThat(props.getProperty("app.auth.cookie.same-site")).isEqualTo("${COOKIE_SAME_SITE:Lax}");
        assertThat(props.getProperty("app.auth.cors.allowed-origins"))
                .isEqualTo("${APP_CORS_ALLOWED_ORIGINS:}");
        assertThat(raw)
                .as("application.yml no debe contener defaults localhost en CORS (SEC-E3-01)")
                .doesNotContain("localhost:5173");
        assertThat(props.getProperty("app.auth.session.max-absolute-hours"))
                .isEqualTo("${SESSION_MAX_ABSOLUTE_HOURS:8}");
        assertThat(props.getProperty("app.auth.session.idle-timeout"))
                .isEqualTo("${SESSION_TIMEOUT:30m}");
        assertThat(props.getProperty("app.auth.brute-force.max-failed-attempts"))
                .isEqualTo("${AUTH_MAX_FAILED_ATTEMPTS:5}");
        assertThat(props.getProperty("app.auth.brute-force.lockout-minutes"))
                .isEqualTo("${AUTH_LOCKOUT_MINUTES:15}");
        assertThat(props.getProperty("app.auth.rate-limit.ip-max-attempts"))
                .isEqualTo("${AUTH_RATE_LIMIT_IP_MAX_ATTEMPTS:20}");
        assertThat(props.getProperty("app.auth.rate-limit.ip-window-minutes"))
                .isEqualTo("${AUTH_RATE_LIMIT_IP_WINDOW_MINUTES:15}");
        assertThat(props.getProperty("app.auth.rate-limit.max-tracked-ips")).isEqualTo("10000");
    }

    @Test
    void prodYamlMustHardcodeSecureCookiesBootstrapEnabledFlywayCleanDisabledAndDisabledDocs() throws IOException {
        Properties props = loadYamlProperties("application-prod.yml");
        String raw = readYamlRaw("application-prod.yml");

        assertLiteralProperty(props, raw, "spring.flyway.clean-disabled", "true", "clean-disabled: true");
        assertLiteralProperty(props, raw, "management.endpoint.health.show-details", "never", "show-details: never");
        assertLiteralProperty(props, raw, "springdoc.api-docs.enabled", "false", "enabled: false");
        assertLiteralProperty(props, raw, "springdoc.swagger-ui.enabled", "false", "enabled: false");
        assertLiteralProperty(props, raw, "server.servlet.session.cookie.secure", "true", "secure: true");
        assertLiteralProperty(props, raw, "app.auth.cookie.secure", "true", "secure: true");
        assertLiteralProperty(props, raw, "app.auth.bootstrap.enabled", "true", "enabled: true");
        assertThat(props.getProperty("app.auth.cors.allowed-origins"))
                .as("application-prod.yml debe fijar CORS fail-closed sin defaults localhost (SEC-E3-01)")
                .isEqualTo("${APP_CORS_ALLOWED_ORIGINS:}");
        assertThat(raw)
                .as("application-prod.yml no debe referenciar localhost")
                .doesNotContain("localhost");

        List<String> secureLines = raw.lines()
                .filter(line -> line.trim().startsWith("secure:"))
                .toList();
        assertThat(secureLines)
                .hasSize(2)
                .allSatisfy(line -> {
                    assertThat(line).doesNotContain("${");
                    assertThat(line.trim()).isEqualTo("secure: true");
                });
    }

    @Test
    void devAndTestYamlsMustConfigureExpectedBootstrapAndCookieFlags() throws IOException {
        Properties devProps = loadYamlProperties("application-dev.yml");
        String devRaw = readYamlRaw("application-dev.yml");
        assertLiteralProperty(devProps, devRaw, "spring.flyway.clean-disabled", "true", "clean-disabled: true");
        assertThat(devProps.getProperty("app.auth.bootstrap.enabled")).isEqualTo("true");
        assertThat(devProps.getProperty("app.auth.cors.allowed-origins"))
                .isEqualTo("${APP_CORS_ALLOWED_ORIGINS:http://localhost:5173}");

        Properties testProps = loadYamlProperties("application-test.yml");
        assertThat(testProps.getProperty("app.auth.bootstrap.enabled")).isEqualTo("false");
        assertThat(testProps.getProperty("app.auth.cookie.secure")).isEqualTo("false");
        assertThat(testProps.getProperty("server.servlet.session.cookie.secure")).isEqualTo("false");
    }

    @Test
    void bruteForcePropertiesMustFailFastOnNonPositiveOrOutOfRangeValues() {
        assertThat(new AuthProperties.BruteForce(1, 1).maxFailedAttempts()).isEqualTo(1);
        assertThat(new AuthProperties.BruteForce(Short.MAX_VALUE, 15).maxFailedAttempts())
                .isEqualTo(Short.MAX_VALUE);

        assertThatThrownBy(() -> new AuthProperties.BruteForce(0, 15))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("max-failed-attempts");
        assertThatThrownBy(() -> new AuthProperties.BruteForce(-1, 15))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("max-failed-attempts");
        assertThatThrownBy(() -> new AuthProperties.BruteForce(Short.MAX_VALUE + 1, 15))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("max-failed-attempts");
        assertThatThrownBy(() -> new AuthProperties.BruteForce(5, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lockout-minutes");
        assertThatThrownBy(() -> new AuthProperties.BruteForce(5, -5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lockout-minutes");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "application.yml",
            "application-dev.yml",
            "application-prod.yml",
            "application-test.yml"
    })
    void allYamlFilesMustContainZeroHardcodedSecretsHashesOrPlaceholders(String yamlFile) throws IOException {
        String raw = readYamlRaw(yamlFile);
        String lower = raw.toLowerCase(Locale.ROOT);

        assertThat(lower)
                .as("%s no debe contener marcadores inseguros ni hashes de contraseñas", yamlFile)
                .doesNotContain("change_me")
                .doesNotContain("changeme")
                .doesNotContain("change-me")
                .doesNotContain("$argon2")
                .doesNotContain("{argon2}")
                .doesNotContain("$2a$")
                .doesNotContain("$2b$")
                .doesNotContain("{bcrypt}")
                .doesNotContain("{noop}");

        List<String> passwordLines = raw.lines()
                .filter(line -> line.toLowerCase(Locale.ROOT).contains("password"))
                .toList();
        assertThat(passwordLines).allSatisfy(line -> {
            String valuePart = line.substring(line.indexOf(':') + 1).trim();
            assertThat(valuePart)
                    .as("Toda propiedad password en %s debe referenciar variable de entorno sin valor por defecto", yamlFile)
                    .startsWith("${")
                    .endsWith("}");
            int colonIdx = valuePart.indexOf(':');
            if (colonIdx >= 0) {
                String defaultValue = valuePart.substring(colonIdx + 1, valuePart.length() - 1);
                assertThat(defaultValue)
                        .as("Prohibido definir valor por defecto no vacio en %s: %s", yamlFile, line)
                        .isEmpty();
            }
        });
    }

    private void assertLiteralProperty(
            Properties props,
            String rawContent,
            String propertyKey,
            String expectedValue,
            String expectedYamlLine) {
        assertThat(props.getProperty(propertyKey))
                .as("La propiedad %s debe ser literalmente %s", propertyKey, expectedValue)
                .isEqualTo(expectedValue);
        assertThat(rawContent.lines().map(String::trim).toList())
                .as("El YAML debe contener la linea literal '%s' sin interpolacion", expectedYamlLine)
                .contains(expectedYamlLine);
    }

    private Properties loadYamlProperties(String yamlFile) {
        ClassPathResource resource = new ClassPathResource(yamlFile);
        assertThat(resource.exists()).as("Debe existir %s en classpath", yamlFile).isTrue();
        YamlPropertiesFactoryBean factory = new YamlPropertiesFactoryBean();
        factory.setResources(resource);
        Properties props = factory.getObject();
        assertThat(props).isNotNull();
        return props;
    }

    private String readYamlRaw(String yamlFile) throws IOException {
        ClassPathResource resource = new ClassPathResource(yamlFile);
        assertThat(resource.exists()).as("Debe existir %s en classpath", yamlFile).isTrue();
        return resource.getContentAsString(StandardCharsets.UTF_8);
    }
}
