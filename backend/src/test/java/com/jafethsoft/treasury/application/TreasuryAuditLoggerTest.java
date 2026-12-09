package com.jafethsoft.treasury.application;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.math.BigDecimal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

/**
 * Pruebas unitarias de {@link TreasuryAuditLogger} (ADR-003):
 * eventos estructurados obligatorios y sanitizacion estricta anti log-injection (CRLF y control ISO).
 */
class TreasuryAuditLoggerTest {

    private TreasuryAuditLogger auditLogger;
    private Logger logger;
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void setUp() {
        auditLogger = new TreasuryAuditLogger();
        logger = (Logger) LoggerFactory.getLogger(TreasuryAuditLogger.class);
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(appender);
    }

    @Test
    void shouldEmitStructuredTreasuryEventsAndSanitizeCrlfAndIsoControlChars() {
        auditLogger.logEgresoCreated(
                1002L,
                new BigDecimal("45000.00"),
                3L,
                "003\r\nFAKE_LOG",
                true,
                "127.0.0.1\nX\u0000");
        auditLogger.logEgresoAnnulled(
                1002L,
                1L,
                "001\tINJ\u007F",
                "10.0.0.5\r\nFORGED");
        auditLogger.logEgresoAnnulled(
                1003L,
                1L,
                "   ",
                null);

        assertThat(appender.list).hasSize(3);

        String createdMsg = appender.list.get(0).getFormattedMessage();
        assertThat(createdMsg)
                .contains("TREASURY_EVENT=EGRESO_CREATED")
                .contains("numero=1002")
                .contains("valor=45000.00")
                .contains("userId=3")
                .contains("codigo=003FAKE_LOG")
                .contains("numeroCambioProvisional=true")
                .contains("ip=127.0.0.1X")
                .doesNotContain("\r")
                .doesNotContain("\n")
                .doesNotContain("\u0000");

        String annulledMsg = appender.list.get(1).getFormattedMessage();
        assertThat(annulledMsg)
                .contains("TREASURY_EVENT=EGRESO_ANNULLED")
                .contains("numero=1002")
                .contains("userId=1")
                .contains("codigo=001INJ")
                .contains("ip=10.0.0.5FORGED")
                .doesNotContain("\r")
                .doesNotContain("\n")
                .doesNotContain("\t")
                .doesNotContain("\u007F");

        String blankFallbackMsg = appender.list.get(2).getFormattedMessage();
        assertThat(blankFallbackMsg)
                .contains("TREASURY_EVENT=EGRESO_ANNULLED")
                .contains("codigo=-")
                .contains("ip=-");
    }

    @Test
    void sanitizeShouldTruncateTo64CharactersAndHandleUnicodeSpaces() {
        assertThat(TreasuryAuditLogger.sanitize("A".repeat(100))).hasSize(64);
        assertThat(TreasuryAuditLogger.sanitize("\u3000\u2003")).isEqualTo("-");
        assertThat(TreasuryAuditLogger.sanitize("\r\n\u0000")).isEqualTo("-");
    }
}
