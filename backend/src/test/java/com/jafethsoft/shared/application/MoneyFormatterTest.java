package com.jafethsoft.shared.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Pruebas unitarias de MoneyFormatter (TC-MON-01, ADR-008, CMP-11):
 * redondeo HALF_UP (descartando HALF_EVEN), inmutabilidad del BigDecimal original,
 * independencia de Locale y validacion estricta de nulos.
 */
class MoneyFormatterTest {

    private final MoneyFormatter moneyFormatter = new MoneyFormatter();

    @Test
    void shouldExposeConfirmedMonetaryConstants() {
        assertThat(MoneyFormatter.STORAGE_SCALE).isEqualTo(2);
        assertThat(MoneyFormatter.VISUAL_SCALE).isEqualTo(0);
        assertThat(MoneyFormatter.ROUNDING_MODE).isEqualTo(RoundingMode.HALF_UP);
        assertThat(MoneyFormatter.COP_PREFIX).isEqualTo("$ ");
    }

    @ParameterizedTest(name = "HALF_UP visual de {0} -> {1} ({2} / {3})")
    @CsvSource({
            "0.00, 0, '0', '$ 0'",
            "0.49, 0, '0', '$ 0'",
            "0.50, 1, '1', '$ 1'",
            "1002.50, 1003, '1.003', '$ 1.003'",
            "1234.49, 1234, '1.234', '$ 1.234'",
            "1234.50, 1235, '1.235', '$ 1.235'",
            "1500.49, 1500, '1.500', '$ 1.500'",
            "1500.50, 1501, '1.501', '$ 1.501'",
            "1501.50, 1502, '1.502', '$ 1.502'",
            "45000.00, 45000, '45.000', '$ 45.000'",
            "999999999999.00, 999999999999, '999.999.999.999', '$ 999.999.999.999'"
    })
    void shouldRoundUsingHalfUpAndFormatCopWithoutDecimals(
            String rawAmount,
            long expectedRounded,
            String expectedPlainFormatted,
            String expectedCopFormatted) {

        BigDecimal original = new BigDecimal(rawAmount);
        int originalScale = original.scale();

        assertThat(moneyFormatter.redondearVisual(original)).isEqualTo(expectedRounded);
        assertThat(moneyFormatter.redondearVisualBigDecimal(original))
                .isEqualByComparingTo(BigDecimal.valueOf(expectedRounded))
                .satisfies(bd -> assertThat(bd.scale()).isEqualTo(0));
        assertThat(moneyFormatter.formatearNumeroSinDecimales(original)).isEqualTo(expectedPlainFormatted);
        assertThat(moneyFormatter.formatearCopSinDecimales(original)).isEqualTo(expectedCopFormatted);

        // Inmutabilidad estricta del BigDecimal original
        assertThat(original.scale()).isEqualTo(originalScale);
        assertThat(original.toPlainString()).isEqualTo(rawAmount);
    }

    @ParameterizedTest(name = "Negativos HALF_UP de {0} -> {1} ({2} / {3})")
    @CsvSource({
            "-0.49, 0, '0', '$ 0'",
            "-0.50, -1, '-1', '-$ 1'",
            "-1500.49, -1500, '-1.500', '-$ 1.500'",
            "-1500.50, -1501, '-1.501', '-$ 1.501'",
            "-45000.00, -45000, '-45.000', '-$ 45.000'"
    })
    void shouldFormatNegativeAmountsCorrectlyWithoutNegativeZero(
            String rawAmount,
            long expectedRounded,
            String expectedPlainFormatted,
            String expectedCopFormatted) {

        BigDecimal original = new BigDecimal(rawAmount);

        assertThat(moneyFormatter.redondearVisual(original)).isEqualTo(expectedRounded);
        assertThat(moneyFormatter.formatearNumeroSinDecimales(original)).isEqualTo(expectedPlainFormatted);
        assertThat(moneyFormatter.formatearCopSinDecimales(original)).isEqualTo(expectedCopFormatted);
        assertThat(original.toPlainString()).isEqualTo(rawAmount);
    }

    @ParameterizedTest(name = "Normalizacion almacenamiento {0} -> {1}")
    @CsvSource({
            "1500, 1500.00",
            "1500.5, 1500.50",
            "1500.554, 1500.55",
            "1500.555, 1500.56",
            "1002.50, 1002.50"
    })
    void shouldNormalizeStorageScaleToTwoWithoutMutatingOriginal(String rawAmount, String expectedStored) {
        BigDecimal original = new BigDecimal(rawAmount);
        int originalScale = original.scale();

        BigDecimal normalized = moneyFormatter.normalizarAlmacenamiento(original);

        assertThat(normalized.scale()).isEqualTo(2);
        assertThat(normalized.toPlainString()).isEqualTo(expectedStored);
        assertThat(original.scale()).isEqualTo(originalScale);
        assertThat(original.toPlainString()).isEqualTo(rawAmount);
    }

    @Test
    void shouldFormatIndependentlyOfJvmDefaultLocale() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.US);
            assertThat(moneyFormatter.formatearCopSinDecimales(new BigDecimal("45000.00")))
                    .isEqualTo("$ 45.000");

            Locale.setDefault(Locale.FRANCE);
            assertThat(moneyFormatter.formatearCopSinDecimales(new BigDecimal("1500.50")))
                    .isEqualTo("$ 1.501");
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void shouldEmitAsciiDigitsEvenUnderNonLatinNumberingSystemLocale() {
        Locale previousDefault = Locale.getDefault();
        Locale previousFormat = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG-u-nu-arab"));

            String plainFormatted = moneyFormatter.formatearNumeroSinDecimales(new BigDecimal("1500.50"));
            String copFormatted = moneyFormatter.formatearCopSinDecimales(new BigDecimal("1500.50"));

            assertThat(plainFormatted).isEqualTo("1.501");
            assertThat(copFormatted).isEqualTo("$ 1.501");
            assertThat(plainFormatted).matches("[0-9.]+");
            assertThat(copFormatted).matches("\\$ [0-9.]+");
        } finally {
            Locale.setDefault(previousDefault);
            Locale.setDefault(Locale.Category.FORMAT, previousFormat);
        }
    }

    @Test
    void shouldRejectNullAmountWithValidationDomainExceptionOnAllMethods() {
        assertThatThrownBy(() -> moneyFormatter.redondearVisual(null))
                .isInstanceOf(ValidationDomainException.class)
                .extracting(ex -> ((ValidationDomainException) ex).getField())
                .isEqualTo("valor");

        assertThatThrownBy(() -> moneyFormatter.redondearVisualBigDecimal(null))
                .isInstanceOf(ValidationDomainException.class)
                .extracting(ex -> ((ValidationDomainException) ex).getField())
                .isEqualTo("valor");

        assertThatThrownBy(() -> moneyFormatter.normalizarAlmacenamiento(null))
                .isInstanceOf(ValidationDomainException.class)
                .extracting(ex -> ((ValidationDomainException) ex).getField())
                .isEqualTo("valor");

        assertThatThrownBy(() -> moneyFormatter.formatearNumeroSinDecimales(null))
                .isInstanceOf(ValidationDomainException.class)
                .extracting(ex -> ((ValidationDomainException) ex).getField())
                .isEqualTo("valor");

        assertThatThrownBy(() -> moneyFormatter.formatearCopSinDecimales(null))
                .isInstanceOf(ValidationDomainException.class)
                .extracting(ex -> ((ValidationDomainException) ex).getField())
                .isEqualTo("valor");
    }
}
