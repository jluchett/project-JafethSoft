package com.jafethsoft.auth.application;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

/**
 * Pruebas unitarias de {@link SecurityAuditLogger} (ADR-010):
 * eventos estructurados obligatorios y sanitizacion estricta anti log-injection (CRLF/control chars).
 */
class SecurityAuditLoggerTest {

    private SecurityAuditLogger auditLogger;
    private Logger logger;
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void setUp() {
        auditLogger = new SecurityAuditLogger();
        logger = (Logger) LoggerFactory.getLogger(SecurityAuditLogger.class);
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(appender);
    }

    @Test
    void shouldEmitAllStructuredSecurityEventsAndStripCrlfControlChars() {
        auditLogger.logLoginSuccess(1L, "001\r\nFAKE", "ROLE_ADMIN", "127.0.0.1\nX");
        auditLogger.logLoginFailed("002\r\nINJ", "bad_credentials", "10.0.0.1\u0000");
        auditLogger.logAccountLocked(2L, "002", 5, "10.0.0.1");
        auditLogger.logRateLimitExceeded("10.0.0.9\r\nFORGED", 120L);
        auditLogger.logLogout(1L, "001", "127.0.0.1");
        auditLogger.logPasswordChanged(1L, "001", "127.0.0.1");
        auditLogger.logPasswordChangeFailed(1L, "001\r\nINJ", "invalid_current_password\nX", "10.0.0.2\r\n");

        assertThat(appender.list).hasSize(7);
        assertThat(appender.list.get(0).getFormattedMessage())
                .contains("SECURITY_EVENT=LOGIN_SUCCESS")
                .contains("codigo=001FAKE")
                .doesNotContain("\r")
                .doesNotContain("\n");
        assertThat(appender.list.get(1).getFormattedMessage())
                .contains("SECURITY_EVENT=LOGIN_FAILED")
                .contains("codigo=002INJ")
                .doesNotContain("\u0000");
        assertThat(appender.list.get(2).getFormattedMessage())
                .contains("SECURITY_EVENT=ACCOUNT_LOCKED")
                .contains("failedAttempts=5");
        assertThat(appender.list.get(3).getFormattedMessage())
                .contains("SECURITY_EVENT=RATE_LIMIT_EXCEEDED")
                .contains("retryAfterSeconds=120")
                .doesNotContain("\r")
                .doesNotContain("\n");
        assertThat(appender.list.get(4).getFormattedMessage()).contains("SECURITY_EVENT=LOGOUT");
        assertThat(appender.list.get(5).getFormattedMessage()).contains("SECURITY_EVENT=PASSWORD_CHANGED");
        assertThat(appender.list.get(6).getFormattedMessage())
                .contains("SECURITY_EVENT=PASSWORD_CHANGE_FAILED")
                .contains("userId=1")
                .contains("codigo=001INJ")
                .contains("reason=invalid_current_passwordX")
                .contains("ip=10.0.0.2")
                .doesNotContain("\r")
                .doesNotContain("\n");
    }
}
