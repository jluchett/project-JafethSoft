package com.jafethsoft.auth.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Registro estructurado de eventos de auditoria de seguridad del modulo {@code auth} (ADR-010).
 * Sanitiza todos los campos contra log injection (CRLF y caracteres de control) y
 * nunca imprime contraseñas, hashes, IDs de sesion ni tokens CSRF.
 */
@Component
public class SecurityAuditLogger {

    private static final int MAX_FIELD_LENGTH = 64;
    private static final Logger log = LoggerFactory.getLogger(SecurityAuditLogger.class);

    public void logLoginSuccess(Long userId, String codigo, String roleAuthority, String remoteIp) {
        log.info(
                "SECURITY_EVENT=LOGIN_SUCCESS userId={} codigo={} role={} ip={}",
                userId,
                sanitize(codigo),
                sanitize(roleAuthority),
                sanitize(remoteIp));
    }

    public void logLoginFailed(String codigo, String reason, String remoteIp) {
        log.warn(
                "SECURITY_EVENT=LOGIN_FAILED codigo={} reason={} ip={}",
                sanitize(codigo),
                sanitize(reason),
                sanitize(remoteIp));
    }

    public void logAccountLocked(Long userId, String codigo, int failedAttempts, String remoteIp) {
        log.warn(
                "SECURITY_EVENT=ACCOUNT_LOCKED userId={} codigo={} failedAttempts={} ip={}",
                userId,
                sanitize(codigo),
                failedAttempts,
                sanitize(remoteIp));
    }

    public void logRateLimitExceeded(String remoteIp, long retryAfterSeconds) {
        log.warn(
                "SECURITY_EVENT=RATE_LIMIT_EXCEEDED ip={} retryAfterSeconds={}",
                sanitize(remoteIp),
                retryAfterSeconds);
    }

    public void logLogout(Long userId, String codigo, String remoteIp) {
        log.info(
                "SECURITY_EVENT=LOGOUT userId={} codigo={} ip={}",
                userId,
                sanitize(codigo),
                sanitize(remoteIp));
    }

    public void logPasswordChanged(Long userId, String codigo, String remoteIp) {
        log.info(
                "SECURITY_EVENT=PASSWORD_CHANGED userId={} codigo={} ip={}",
                userId,
                sanitize(codigo),
                sanitize(remoteIp));
    }

    public void logPasswordChangeFailed(Long userId, String codigo, String reason, String remoteIp) {
        log.warn(
                "SECURITY_EVENT=PASSWORD_CHANGE_FAILED userId={} codigo={} reason={} ip={}",
                userId,
                sanitize(codigo),
                sanitize(reason),
                sanitize(remoteIp));
    }

    static String sanitize(String raw) {
        if (raw == null || raw.isBlank()) {
            return "-";
        }
        StringBuilder sb = new StringBuilder(Math.min(raw.length(), MAX_FIELD_LENGTH));
        for (int i = 0; i < raw.length() && sb.length() < MAX_FIELD_LENGTH; i++) {
            char ch = raw.charAt(i);
            if (!Character.isISOControl(ch)) {
                sb.append(ch);
            }
        }
        String result = sb.toString().trim();
        return result.isEmpty() ? "-" : result;
    }
}
