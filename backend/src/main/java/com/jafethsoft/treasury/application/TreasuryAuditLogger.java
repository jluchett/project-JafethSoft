package com.jafethsoft.treasury.application;

import java.math.BigDecimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Registro estructurado de eventos operativos de tesoreria / Caja Menor (ADR-003).
 * Sanitiza todos los campos textuales contra log injection (CRLF y caracteres de control ISO)
 * y nunca registra secretos ni payloads crudos del usuario.
 */
@Component
public class TreasuryAuditLogger {

    private static final int MAX_FIELD_LENGTH = 64;
    private static final Logger log = LoggerFactory.getLogger(TreasuryAuditLogger.class);

    public void logEgresoCreated(
            long numero,
            BigDecimal valor,
            long userId,
            String userCodigo,
            boolean numeroCambioProvisional,
            String clientIp) {
        log.info(
                "TREASURY_EVENT=EGRESO_CREATED numero={} valor={} userId={} codigo={} numeroCambioProvisional={} ip={}",
                numero,
                valor != null ? valor.toPlainString() : "-",
                userId,
                sanitize(userCodigo),
                numeroCambioProvisional,
                sanitize(clientIp));
    }

    public void logEgresoAnnulled(
            long numero,
            long userId,
            String userCodigo,
            String clientIp) {
        log.info(
                "TREASURY_EVENT=EGRESO_ANNULLED numero={} userId={} codigo={} ip={}",
                numero,
                userId,
                sanitize(userCodigo),
                sanitize(clientIp));
    }

    static String sanitize(String raw) {
        if (raw == null || raw.isBlank()) {
            return "-";
        }
        StringBuilder sb = new StringBuilder(Math.min(raw.length(), MAX_FIELD_LENGTH));
        int length = raw.length();
        for (int i = 0; i < length && sb.length() < MAX_FIELD_LENGTH; ) {
            int codePoint = raw.codePointAt(i);
            i += Character.charCount(codePoint);
            if (!Character.isISOControl(codePoint)) {
                sb.appendCodePoint(codePoint);
            }
        }
        String result = sb.toString().strip();
        return result.isEmpty() ? "-" : result;
    }
}
