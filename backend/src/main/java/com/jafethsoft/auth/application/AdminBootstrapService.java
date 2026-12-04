package com.jafethsoft.auth.application;

import com.jafethsoft.auth.config.AuthProperties;
import com.jafethsoft.auth.domain.RoleCatalogPort;
import com.jafethsoft.auth.domain.RoleCode;
import com.jafethsoft.auth.domain.UserAccountPort;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Servicio transaccional e idempotente para crear el Administrador inicial
 * unicamente cuando la tabla {@code usuarios} esta vacia (ADR-010, SEC-E1-01).
 *
 * <p>Serializa arranques concurrentes mediante {@code pg_advisory_xact_lock} y aplica
 * validacion <em>fail-fast</em> de variables {@code APP_BOOTSTRAP_ADMIN_*} sin exponer
 * jamas la contraseña ni su hash en excepciones o logs.</p>
 */
@Service
public class AdminBootstrapService {

    public static final int MAX_ADMIN_CODE_LENGTH = 20;
    public static final int MAX_ADMIN_NAME_LENGTH = 100;
    public static final int MIN_ADMIN_PASSWORD_LENGTH = 12;
    public static final int MAX_ADMIN_PASSWORD_LENGTH = 128;

    private static final List<String> FORBIDDEN_PASSWORD_PLACEHOLDERS = List.of(
            "change_me",
            "changeme",
            "change-me");

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapService.class);

    private final UserAccountPort userAccountPort;
    private final RoleCatalogPort roleCatalogPort;
    private final PasswordEncoder passwordEncoder;
    private final AuthProperties authProperties;

    public AdminBootstrapService(
            UserAccountPort userAccountPort,
            RoleCatalogPort roleCatalogPort,
            PasswordEncoder passwordEncoder,
            AuthProperties authProperties) {
        this.userAccountPort = Objects.requireNonNull(userAccountPort, "userAccountPort no puede ser nulo");
        this.roleCatalogPort = Objects.requireNonNull(roleCatalogPort, "roleCatalogPort no puede ser nulo");
        this.passwordEncoder = Objects.requireNonNull(passwordEncoder, "passwordEncoder no puede ser nulo");
        this.authProperties = Objects.requireNonNull(authProperties, "authProperties no puede ser nulo");
    }

    @Transactional
    public boolean bootstrapIfEmpty() {
        userAccountPort.acquireBootstrapAdvisoryLock();

        if (userAccountPort.countUsers() > 0) {
            log.info("Bootstrap inicial omitido: ya existen usuarios registrados.");
            return false;
        }

        AuthProperties.Bootstrap bootstrap = authProperties.bootstrap();
        String adminCode = validateAdminCode(bootstrap.adminCode());
        String adminName = validateAdminName(bootstrap.adminName());
        String adminPassword = validateAdminPassword(bootstrap.adminPassword());

        String adminAuthority = RoleCode.ADMIN.getAuthority();
        roleCatalogPort.findRoleByAuthority(adminAuthority)
                .orElseThrow(() -> new IllegalStateException(
                        "Bootstrap inicial abortado: no existe el perfil requerido " + adminAuthority
                                + " en la tabla perfiles."));

        String passwordHash = passwordEncoder.encode(adminPassword);
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalStateException(
                    "Bootstrap inicial abortado: el codificador de contraseñas no generó un hash válido.");
        }

        boolean inserted = userAccountPort.insertBootstrapAdminIfAbsent(
                adminCode,
                adminName,
                passwordHash,
                adminAuthority);

        if (inserted) {
            log.info(
                    "Bootstrap inicial completado: administrador creado con codigo '{}' y cambio obligatorio de contraseña pendiente.",
                    sanitizeForLog(adminCode));
            return true;
        }

        log.info("Bootstrap inicial omitido: ya existen usuarios registrados.");
        return false;
    }

    private String validateAdminCode(String rawCode) {
        if (rawCode == null) {
            throw new IllegalStateException(
                    "Bootstrap inicial abortado: APP_BOOTSTRAP_ADMIN_CODE es obligatorio cuando la tabla usuarios está vacía.");
        }
        if (containsControlCharacter(rawCode)) {
            throw new IllegalStateException(
                    "Bootstrap inicial abortado: APP_BOOTSTRAP_ADMIN_CODE contiene caracteres de control no permitidos.");
        }
        String trimmed = rawCode.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_ADMIN_CODE_LENGTH) {
            throw new IllegalStateException(
                    "Bootstrap inicial abortado: APP_BOOTSTRAP_ADMIN_CODE debe tener entre 1 y "
                            + MAX_ADMIN_CODE_LENGTH + " caracteres.");
        }
        return trimmed;
    }

    private String validateAdminName(String rawName) {
        if (rawName == null) {
            throw new IllegalStateException(
                    "Bootstrap inicial abortado: APP_BOOTSTRAP_ADMIN_NAME es obligatorio cuando la tabla usuarios está vacía.");
        }
        if (containsControlCharacter(rawName)) {
            throw new IllegalStateException(
                    "Bootstrap inicial abortado: APP_BOOTSTRAP_ADMIN_NAME contiene caracteres de control no permitidos.");
        }
        String trimmed = rawName.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_ADMIN_NAME_LENGTH) {
            throw new IllegalStateException(
                    "Bootstrap inicial abortado: APP_BOOTSTRAP_ADMIN_NAME debe tener entre 1 y "
                            + MAX_ADMIN_NAME_LENGTH + " caracteres.");
        }
        return trimmed;
    }

    private boolean containsControlCharacter(String value) {
        for (int i = 0; i < value.length(); i++) {
            if (Character.isISOControl(value.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    private String validateAdminPassword(String rawPassword) {
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new IllegalStateException(
                    "Bootstrap inicial abortado: APP_BOOTSTRAP_ADMIN_PASSWORD es obligatorio y no puede estar vacío ni compuesto solo por espacios.");
        }
        if (rawPassword.length() < MIN_ADMIN_PASSWORD_LENGTH || rawPassword.length() > MAX_ADMIN_PASSWORD_LENGTH) {
            throw new IllegalStateException(
                    "Bootstrap inicial abortado: APP_BOOTSTRAP_ADMIN_PASSWORD debe tener entre "
                            + MIN_ADMIN_PASSWORD_LENGTH + " y " + MAX_ADMIN_PASSWORD_LENGTH + " caracteres.");
        }
        String normalizedLower = rawPassword.toLowerCase(Locale.ROOT);
        for (String placeholder : FORBIDDEN_PASSWORD_PLACEHOLDERS) {
            if (normalizedLower.contains(placeholder)) {
                throw new IllegalStateException(
                        "Bootstrap inicial abortado: APP_BOOTSTRAP_ADMIN_PASSWORD contiene un marcador inseguro no permitido.");
            }
        }
        return rawPassword;
    }

    private String sanitizeForLog(String value) {
        StringBuilder sanitized = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (!Character.isISOControl(ch)) {
                sanitized.append(ch);
            }
        }
        return sanitized.toString();
    }
}
