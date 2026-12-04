package com.jafethsoft.auth.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Pruebas unitarias de {@link PasswordEncoderConfig} y {@link AuthProperties} (ADR-010):
 * hash primario {argon2} (Argon2id via BouncyCastle), compatibilidad {bcrypt} coste 12,
 * rechazo estricto de {noop}/texto plano y enmascaramiento de secretos en toString().
 */
class PasswordEncoderConfigTest {

    private final PasswordEncoder passwordEncoder = new PasswordEncoderConfig().passwordEncoder();

    @Test
    void shouldEncodeWithArgon2idPrimaryPrefixAndMatchPassword() {
        String rawPassword = "ClaveSeguraJafethSoft2026!";

        String encoded = passwordEncoder.encode(rawPassword);

        assertThat(encoded)
                .isNotBlank()
                .startsWith("{argon2}$argon2id$")
                .contains("m=19456,t=2,p=1")
                .doesNotContain(rawPassword);
        assertThat(encoded.length()).isGreaterThanOrEqualTo(60);

        assertThat(passwordEncoder.matches(rawPassword, encoded)).isTrue();
        assertThat(passwordEncoder.matches("OtraClaveIncorrecta2026!", encoded)).isFalse();
        assertThat(passwordEncoder.upgradeEncoding(encoded)).isFalse();
    }

    @Test
    void shouldProduceUniqueSaltedHashesForSamePassword() {
        String rawPassword = "ClaveSeguraJafethSoft2026!";

        String hash1 = passwordEncoder.encode(rawPassword);
        String hash2 = passwordEncoder.encode(rawPassword);

        assertThat(hash1).isNotEqualTo(hash2);
        assertThat(passwordEncoder.matches(rawPassword, hash1)).isTrue();
        assertThat(passwordEncoder.matches(rawPassword, hash2)).isTrue();
    }

    @Test
    void shouldVerifyBcryptStrength12HashesAndFlagThemForUpgradeToArgon2() {
        String rawPassword = "ClaveMigracionBcrypt2026!";
        String bcryptHash = "{bcrypt}" + new BCryptPasswordEncoder(12).encode(rawPassword);

        assertThat(passwordEncoder.matches(rawPassword, bcryptHash)).isTrue();
        assertThat(passwordEncoder.matches("Incorrecta123456!", bcryptHash)).isFalse();
        assertThat(passwordEncoder.upgradeEncoding(bcryptHash)).isTrue();
    }

    @Test
    void shouldStrictlyRejectNoopAndUnprefixedHashes() {
        assertThatThrownBy(() -> passwordEncoder.matches("ClaveSegura2026!", "{noop}ClaveSegura2026!"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("noop");

        assertThatThrownBy(() -> passwordEncoder.matches("ClaveSegura2026!", "ClaveSegura2026!"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldMaskAdminPasswordInAuthPropertiesBootstrapToString() {
        String secretPassword = "SuperSecretBootstrapPassword#2026";
        AuthProperties.Bootstrap bootstrap = new AuthProperties.Bootstrap(
                true,
                "001",
                "ADMINISTRADOR PRINCIPAL",
                secretPassword);
        AuthProperties properties = new AuthProperties(
                bootstrap,
                new AuthProperties.Cookie(true, "Lax"),
                new AuthProperties.Cors(List.of("http://localhost:5173")),
                new AuthProperties.Session(8),
                new AuthProperties.BruteForce(5, 15),
                new AuthProperties.RateLimit(20, 15, 10_000));

        assertThat(bootstrap.toString())
                .contains("adminPassword=****")
                .doesNotContain(secretPassword);
        assertThat(properties.toString())
                .contains("adminPassword=****")
                .doesNotContain(secretPassword);
    }
}
