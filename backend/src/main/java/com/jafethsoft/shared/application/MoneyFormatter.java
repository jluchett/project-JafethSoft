package com.jafethsoft.shared.application;

import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Formateador y normalizador monetario COP stateless y 100% thread-safe (ADR-008, CMP-11, TC-MON-01).
 *
 * <p>Almacenamiento exacto con escala 2 ({@code NUMERIC(14,2)}) y presentacion visual sin decimales
 * mediante {@link RoundingMode#HALF_UP} (nunca {@code HALF_EVEN}), sin alterar el {@link BigDecimal}
 * recibido y completamente independiente del {@code Locale} del SO/JVM.</p>
 */
@Component
public class MoneyFormatter {

    public static final int STORAGE_SCALE = 2;
    public static final int VISUAL_SCALE = 0;
    public static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;
    public static final String COP_PREFIX = "$ ";

    private static final String INTEGER_GROUPING_PATTERN = "#,##0";

    /**
     * Redondea un valor monetario al peso entero mas cercano usando {@link RoundingMode#HALF_UP}
     * sin modificar el {@link BigDecimal} original.
     */
    public long redondearVisual(BigDecimal valor) {
        BigDecimal redondeado = redondearVisualBigDecimal(valor);
        try {
            return redondeado.longValueExact();
        } catch (ArithmeticException ex) {
            throw new ValidationDomainException(
                    "valor", "El valor monetario excede el rango numérico soportado.");
        }
    }

    /**
     * Devuelve el valor redondeado a escala 0 ({@link RoundingMode#HALF_UP}) como {@link BigDecimal},
     * preservando intacta la instancia original.
     */
    public BigDecimal redondearVisualBigDecimal(BigDecimal valor) {
        validarNoNulo(valor);
        return valor.setScale(VISUAL_SCALE, ROUNDING_MODE);
    }

    /**
     * Normaliza un valor monetario a escala de almacenamiento 2 ({@code NUMERIC(14,2)}) usando
     * {@link RoundingMode#HALF_UP}, sin mutar el argumento recibido.
     */
    public BigDecimal normalizarAlmacenamiento(BigDecimal valor) {
        validarNoNulo(valor);
        return valor.setScale(STORAGE_SCALE, ROUNDING_MODE);
    }

    /**
     * Formatea el valor redondeado ({@link RoundingMode#HALF_UP}) sin decimales con separador
     * de miles {@code '.'} independiente del locale del sistema operativo.
     */
    public String formatearNumeroSinDecimales(BigDecimal valor) {
        long redondeado = redondearVisual(valor);
        if (redondeado < 0) {
            return "-" + formatearMagnitudEntera(BigDecimal.valueOf(redondeado).abs());
        }
        return formatearMagnitudEntera(BigDecimal.valueOf(redondeado));
    }

    /**
     * Formatea el valor redondeado ({@link RoundingMode#HALF_UP}) en pesos colombianos sin decimales
     * con prefijo {@code "$ "} (o {@code "-$ "} para valores negativos) y separador de miles {@code '.'}.
     */
    public String formatearCopSinDecimales(BigDecimal valor) {
        long redondeado = redondearVisual(valor);
        if (redondeado < 0) {
            return "-" + COP_PREFIX + formatearMagnitudEntera(BigDecimal.valueOf(redondeado).abs());
        }
        return COP_PREFIX + formatearMagnitudEntera(BigDecimal.valueOf(redondeado));
    }

    private void validarNoNulo(BigDecimal valor) {
        if (valor == null) {
            throw new ValidationDomainException("valor", "El valor monetario es obligatorio.");
        }
    }

    private String formatearMagnitudEntera(BigDecimal valorAbsolutoEntero) {
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.ROOT);
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        DecimalFormat formatter = new DecimalFormat(INTEGER_GROUPING_PATTERN, symbols);
        formatter.setGroupingUsed(true);
        formatter.setMaximumFractionDigits(0);
        formatter.setMinimumFractionDigits(0);
        return formatter.format(valorAbsolutoEntero);
    }
}
