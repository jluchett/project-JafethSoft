package com.jafethsoft.shared.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Pruebas unitarias parametrizadas de NumberToWordsService (TC-NTW-01, TC-NTW-02, TC-NTW-03,
 * CMP-18, ADR-008): correccion ortografica completa frente a simbolos() legado, millones y
 * miles de millones sin overflow 32-bit, redondeo HALF_UP, sufijo configurable y validaciones.
 */
class NumberToWordsServiceTest {

    private final NumberToWordsService numberToWordsService =
            new NumberToWordsService(new MoneyFormatter());

    @ParameterizedTest(name = "TC-NTW-01: {0} -> {1}")
    @CsvSource({
            "0, CERO PESOS M/L",
            "1, UN PESO M/L",
            "16, DIECISÉIS PESOS M/L",
            "21, VEINTIÚN PESOS M/L",
            "22, VEINTIDÓS PESOS M/L",
            "23, VEINTITRÉS PESOS M/L",
            "26, VEINTISÉIS PESOS M/L",
            "30, TREINTA PESOS M/L",
            "31, TREINTA Y UN PESOS M/L",
            "100, CIEN PESOS M/L",
            "101, CIENTO UN PESOS M/L",
            "200, DOSCIENTOS PESOS M/L",
            "300, TRESCIENTOS PESOS M/L",
            "600, SEISCIENTOS PESOS M/L",
            "1000, MIL PESOS M/L",
            "1001, MIL UN PESOS M/L",
            "11000, ONCE MIL PESOS M/L",
            "21000, VEINTIÚN MIL PESOS M/L",
            "30000, TREINTA MIL PESOS M/L",
            "45000, CUARENTA Y CINCO MIL PESOS M/L",
            "101000, CIENTO UN MIL PESOS M/L",
            "200000, DOSCIENTOS MIL PESOS M/L",
            "300000, TRESCIENTOS MIL PESOS M/L",
            "600000, SEISCIENTOS MIL PESOS M/L"
    })
    void shouldCorrectAllLegacyOrthographyErrorsFromSimbolos(String amount, String expectedWords) {
        String actual = numberToWordsService.convertir(new BigDecimal(amount));

        assertThat(actual)
                .isEqualTo(expectedWords)
                .doesNotContain("  ")
                .isEqualTo(actual.trim());
    }

    @ParameterizedTest(name = "TC-NTW-02: {0} -> {1}")
    @CsvSource({
            "1000000, UN MILLÓN DE PESOS M/L",
            "1000001, UN MILLÓN UN PESOS M/L",
            "1011000, UN MILLÓN ONCE MIL PESOS M/L",
            "2000000, DOS MILLONES DE PESOS M/L",
            "21500000, VEINTIÚN MILLONES QUINIENTOS MIL PESOS M/L",
            "100000000, CIEN MILLONES DE PESOS M/L",
            "999999999, NOVECIENTOS NOVENTA Y NUEVE MILLONES NOVECIENTOS NOVENTA Y NUEVE MIL NOVECIENTOS NOVENTA Y NUEVE PESOS M/L",
            "1000000000, MIL MILLONES DE PESOS M/L",
            "2000000000, DOS MIL MILLONES DE PESOS M/L",
            "999999999999, NOVECIENTOS NOVENTA Y NUEVE MIL NOVECIENTOS NOVENTA Y NUEVE MILLONES NOVECIENTOS NOVENTA Y NUEVE MIL NOVECIENTOS NOVENTA Y NUEVE PESOS M/L"
    })
    void shouldHandleMillionsAndBillionsWithout32BitOverflow(String amount, String expectedWords) {
        String actual = numberToWordsService.convertir(new BigDecimal(amount));

        assertThat(actual)
                .isEqualTo(expectedWords)
                .doesNotContain("  ")
                .isEqualTo(actual.trim());
    }

    @ParameterizedTest(name = "TC-NTW-03 redondeo HALF_UP: {0} -> {1}")
    @CsvSource({
            "0.00, CERO PESOS M/L",
            "0.49, CERO PESOS M/L",
            "0.50, UN PESO M/L",
            "1.00, UN PESO M/L",
            "1500.49, MIL QUINIENTOS PESOS M/L",
            "1500.50, MIL QUINIENTOS UN PESOS M/L",
            "45000.00, CUARENTA Y CINCO MIL PESOS M/L",
            "999999.50, UN MILLÓN DE PESOS M/L"
    })
    void shouldRemainConsistentWithMoneyFormatterHalfUpRounding(String amount, String expectedWords) {
        String actual = numberToWordsService.convertir(new BigDecimal(amount));

        assertThat(actual)
                .isEqualTo(expectedWords)
                .doesNotContain("  ")
                .isEqualTo(actual.trim());
    }

    @ParameterizedTest(name = "Numero puro: {0} -> {1}")
    @CsvSource({
            "0, CERO",
            "1, UNO",
            "21, VEINTIUNO",
            "101, CIENTO UNO",
            "21000, VEINTIÚN MIL",
            "45000, CUARENTA Y CINCO MIL",
            "1000000, UN MILLÓN",
            "1000000000, MIL MILLONES"
    })
    void shouldConvertPureSpanishCardinalNumbers(long numero, String expectedWords) {
        String actual = numberToWordsService.convertirNumeroPuro(numero);

        assertThat(actual)
                .isEqualTo(expectedWords)
                .doesNotContain("  ")
                .isEqualTo(actual.trim());
    }

    @Test
    void shouldSupportConfigurableCurrencySuffixForPd05WithoutDoubleSpaces() {
        String result = numberToWordsService.convertir(
                new BigDecimal("45000.00"), "  pesos   colombianos  ");
        assertThat(result)
                .isEqualTo("CUARENTA Y CINCO MIL PESOS COLOMBIANOS")
                .doesNotContain("  ");

        String explicitDefault = numberToWordsService.convertir(
                new BigDecimal("1000000.00"), "pesos m/l");
        assertThat(explicitDefault).isEqualTo("UN MILLÓN DE PESOS M/L");
    }

    @Test
    void shouldRejectNullNegativeAndOverflowAmountsWithValidationDomainException() {
        assertThatThrownBy(() -> numberToWordsService.convertir(null))
                .isInstanceOf(ValidationDomainException.class)
                .extracting(ex -> ((ValidationDomainException) ex).getField())
                .isEqualTo("valor");

        assertThatThrownBy(() -> numberToWordsService.convertir(new BigDecimal("-10")))
                .isInstanceOf(ValidationDomainException.class)
                .extracting(ex -> ((ValidationDomainException) ex).getField())
                .isEqualTo("valor");

        assertThatThrownBy(() -> numberToWordsService.convertir(new BigDecimal("-0.01")))
                .isInstanceOf(ValidationDomainException.class)
                .extracting(ex -> ((ValidationDomainException) ex).getField())
                .isEqualTo("valor");

        assertThatThrownBy(() -> numberToWordsService.convertir(new BigDecimal("1000000000000")))
                .isInstanceOf(ValidationDomainException.class)
                .extracting(ex -> ((ValidationDomainException) ex).getField())
                .isEqualTo("valor");

        assertThatThrownBy(() -> numberToWordsService.convertir(new BigDecimal("999999999999.50")))
                .isInstanceOf(ValidationDomainException.class)
                .extracting(ex -> ((ValidationDomainException) ex).getField())
                .isEqualTo("valor");

        assertThatThrownBy(() -> numberToWordsService.convertirNumeroPuro(-1L))
                .isInstanceOf(ValidationDomainException.class)
                .extracting(ex -> ((ValidationDomainException) ex).getField())
                .isEqualTo("valor");

        assertThatThrownBy(() -> numberToWordsService.convertirNumeroPuro(
                NumberToWordsService.MAX_SUPPORTED_AMOUNT + 1L))
                .isInstanceOf(ValidationDomainException.class)
                .extracting(ex -> ((ValidationDomainException) ex).getField())
                .isEqualTo("valor");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n"})
    void shouldRejectNullOrBlankCurrencySuffixWithValidationDomainException(String invalidSuffix) {
        assertThatThrownBy(() -> numberToWordsService.convertir(new BigDecimal("1000.00"), invalidSuffix))
                .isInstanceOf(ValidationDomainException.class)
                .extracting(ex -> ((ValidationDomainException) ex).getField())
                .isEqualTo("sufijoMoneda");
    }
}
