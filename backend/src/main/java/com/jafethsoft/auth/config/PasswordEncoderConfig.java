package com.jafethsoft.auth.config;

import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Configuracion criptografica de contraseñas basada en {@link DelegatingPasswordEncoder} (ADR-010).
 *
 * <p>Usa {@code {argon2}} (Argon2id con salt=16B, hash=32B, p=1, m=19456 KiB, t=2 via BouncyCastle)
 * como algoritmo primario y admite verificacion de {@code {bcrypt}} (coste 12).
 * Prohibe explicitamente {@code {noop}} y hashes sin prefijo reconocido.</p>
 */
@Configuration
public class PasswordEncoderConfig {

    public static final String PRIMARY_ENCODING_ID = "argon2";
    public static final String BCRYPT_ENCODING_ID = "bcrypt";

    private static final int ARGON2_SALT_LENGTH = 16;
    private static final int ARGON2_HASH_LENGTH = 32;
    private static final int ARGON2_PARALLELISM = 1;
    private static final int ARGON2_MEMORY_KIB = 19_456;
    private static final int ARGON2_ITERATIONS = 2;
    private static final int BCRYPT_STRENGTH = 12;

    @Bean
    public PasswordEncoder passwordEncoder() {
        Map<String, PasswordEncoder> encoders = Map.of(
                PRIMARY_ENCODING_ID, new Argon2PasswordEncoder(
                        ARGON2_SALT_LENGTH,
                        ARGON2_HASH_LENGTH,
                        ARGON2_PARALLELISM,
                        ARGON2_MEMORY_KIB,
                        ARGON2_ITERATIONS),
                BCRYPT_ENCODING_ID, new BCryptPasswordEncoder(BCRYPT_STRENGTH));

        return new DelegatingPasswordEncoder(PRIMARY_ENCODING_ID, encoders);
    }
}
