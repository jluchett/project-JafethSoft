package com.jafethsoft.treasury.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Pruebas unitarias exhaustivas de invariantes y reglas de dominio puro del modulo {@code treasury}
 * (DEC-IMPL-17, ADR-003, ADR-008).
 */
class EgresoDomainTest {

    private static final ZoneOffset BOGOTA_OFFSET = ZoneOffset.ofHours(-5);
    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 11, 27, 10, 0, 0, 0, BOGOTA_OFFSET);
    private static final OffsetDateTime T1 = OffsetDateTime.of(2026, 11, 27, 10, 5, 0, 0, BOGOTA_OFFSET);
    private static final UsuarioResumen CREADOR = new UsuarioResumen(1L, "002", "VENDEDOR CAJA");
    private static final UsuarioResumen ADMIN = new UsuarioResumen(2L, "001", "ADMINISTRADOR");

    // -------------------------------------------------------------------------
    // EstadoEgreso
    // -------------------------------------------------------------------------

    @Test
    void estadoEgresoFromCodeShouldParseValidValuesWithTrim() {
        assertThat(EstadoEgreso.fromCode("ACTIVO")).isEqualTo(EstadoEgreso.ACTIVO);
        assertThat(EstadoEgreso.fromCode("  ANULADO  ")).isEqualTo(EstadoEgreso.ANULADO);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "activo", "PENDIENTE", "ACTIVO' OR 1=1 --"})
    void estadoEgresoFromCodeShouldRejectInvalidValues(String invalidCode) {
        assertThatThrownBy(() -> EstadoEgreso.fromCode(invalidCode))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field")
                .isEqualTo("estado");
    }

    // -------------------------------------------------------------------------
    // EgresoSort
    // -------------------------------------------------------------------------

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "numero,desc | NUMERO_DESC",
            "numero,asc  | NUMERO_ASC",
            "fecha,desc  | FECHA_DESC",
            "fecha,asc   | FECHA_ASC",
            "valor,desc  | VALOR_DESC",
            "valor,asc   | VALOR_ASC"
    })
    void egresoSortFromParamShouldAcceptAllSixWhitelistValues(String param, EgresoSort expected) {
        assertThat(EgresoSort.fromParam(param)).isEqualTo(expected);
        assertThat(EgresoSort.fromParam("  " + param + "  ")).isEqualTo(expected);
        assertThat(expected.getParamValue()).isEqualTo(param);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    void egresoSortFromParamShouldDefaultToNumeroDescWhenNullOrBlank(String blankOrNull) {
        assertThat(EgresoSort.fromParam(blankOrNull)).isEqualTo(EgresoSort.NUMERO_DESC);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "NUMERO,DESC",
            "id,asc",
            "nombre,asc",
            "numero,desc; DROP TABLE caja_menor--",
            "valor,asc UNION SELECT * FROM usuarios"
    })
    void egresoSortFromParamShouldRejectNonWhitelistedOrSqliValues(String invalidSort) {
        assertThatThrownBy(() -> EgresoSort.fromParam(invalidSort))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field")
                .isEqualTo("sort");
    }

    // -------------------------------------------------------------------------
    // EgresoFiltro
    // -------------------------------------------------------------------------

    @Test
    void egresoFiltroShouldNormalizeBlankNombreToNullAndTrimNonBlank() {
        EgresoFiltro withBlankNombre = new EgresoFiltro(
                null, "   ", null, null, null,
                EgresoFiltro.DEFAULT_PAGE, EgresoFiltro.DEFAULT_SIZE, EgresoSort.NUMERO_DESC);
        assertThat(withBlankNombre.nombre()).isNull();

        EgresoFiltro withTrimmedNombre = new EgresoFiltro(
                10L, "  Papeleria Central  ", EstadoEgreso.ACTIVO,
                LocalDate.of(2026, 11, 27), LocalDate.of(2026, 11, 27),
                0, 1, EgresoSort.FECHA_ASC);
        assertThat(withTrimmedNombre.nombre()).isEqualTo("Papeleria Central");

        EgresoFiltro withMaxSize = new EgresoFiltro(
                null, null, null, null, null, 2, EgresoFiltro.MAX_SIZE, EgresoSort.VALOR_DESC);
        assertThat(withMaxSize.size()).isEqualTo(100);
    }

    @Test
    void egresoFiltroShouldRejectInvalidFields() {
        assertThatThrownBy(() -> new EgresoFiltro(
                0L, null, null, null, null, 0, 20, EgresoSort.NUMERO_DESC))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("numero");

        assertThatThrownBy(() -> new EgresoFiltro(
                -3L, null, null, null, null, 0, 20, EgresoSort.NUMERO_DESC))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("numero");

        assertThatThrownBy(() -> new EgresoFiltro(
                null, null, null,
                LocalDate.of(2026, 11, 28), LocalDate.of(2026, 11, 27),
                0, 20, EgresoSort.NUMERO_DESC))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("fechaDesde");

        assertThatThrownBy(() -> new EgresoFiltro(
                null, null, null, null, null, -1, 20, EgresoSort.NUMERO_DESC))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("page");

        assertThatThrownBy(() -> new EgresoFiltro(
                null, null, null, null, null, 0, 0, EgresoSort.NUMERO_DESC))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("size");

        assertThatThrownBy(() -> new EgresoFiltro(
                null, null, null, null, null, 0, 101, EgresoSort.NUMERO_DESC))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("size");

        assertThatThrownBy(() -> new EgresoFiltro(
                null, null, null, null, null, 0, 20, null))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("sort");
    }

    @Test
    void egresoFiltroShouldEnforceNombreIsoControlMaxLengthAndUnicodeStrip() {
        // SEC-E4-02 + QA-E4-03: control ISO rechazado antes de strip(), max 255, blancos Unicode -> null
        for (String invalidNombre : List.of("\u0000", "\n", "\r", "\t", "abc\u0000def", "A".repeat(256))) {
            assertThatThrownBy(() -> new EgresoFiltro(
                    null, invalidNombre, null, null, null, 0, 20, EgresoSort.NUMERO_DESC))
                    .isInstanceOf(ValidationDomainException.class)
                    .extracting("field").isEqualTo("nombre");
        }

        EgresoFiltro maxLengthNombre = new EgresoFiltro(
                null, "A".repeat(255), null, null, null, 0, 20, EgresoSort.NUMERO_DESC);
        assertThat(maxLengthNombre.nombre()).hasSize(255);

        for (String unicodeBlank : List.of("\u3000", "\u2003", "\u3000".repeat(5))) {
            EgresoFiltro normalized = new EgresoFiltro(
                    null, unicodeBlank, null, null, null, 0, 20, EgresoSort.NUMERO_DESC);
            assertThat(normalized.nombre()).isNull();
        }
    }

    @Test
    void egresoFiltroShouldEnforceDateYearBounds1900To9999() {
        // QA-E4-04: limites de anio [1900, 9999]
        EgresoFiltro boundaryDates = new EgresoFiltro(
                null, null, null,
                LocalDate.of(1900, 1, 1), LocalDate.of(9999, 12, 31),
                0, 20, EgresoSort.NUMERO_DESC);
        assertThat(boundaryDates.fechaDesde()).isEqualTo(LocalDate.of(1900, 1, 1));
        assertThat(boundaryDates.fechaHasta()).isEqualTo(LocalDate.of(9999, 12, 31));

        for (LocalDate outOfRange : List.of(
                LocalDate.MIN,
                LocalDate.MAX,
                LocalDate.of(1899, 12, 31),
                LocalDate.of(10000, 1, 1))) {
            assertThatThrownBy(() -> new EgresoFiltro(
                    null, null, null, outOfRange, null, 0, 20, EgresoSort.NUMERO_DESC))
                    .isInstanceOf(ValidationDomainException.class)
                    .extracting("field").isEqualTo("fechaDesde");

            assertThatThrownBy(() -> new EgresoFiltro(
                    null, null, null, null, outOfRange, 0, 20, EgresoSort.NUMERO_DESC))
                    .isInstanceOf(ValidationDomainException.class)
                    .extracting("field").isEqualTo("fechaHasta");
        }
    }

    // -------------------------------------------------------------------------
    // NuevoEgresoData
    // -------------------------------------------------------------------------

    @Test
    void nuevoEgresoDataShouldNormalizeValidScaleAndTrimTexts() {
        NuevoEgresoData fromInteger = new NuevoEgresoData(
                1L, "  Juan Perez  ", new BigDecimal("1000"),
                "  Compra de papeleria  ", T0, "  MIL PESOS M/L  ", 10L, T0);
        assertThat(fromInteger.valor()).isEqualTo(new BigDecimal("1000.00"));
        assertThat(fromInteger.valor().scale()).isEqualTo(2);
        assertThat(fromInteger.nombre()).isEqualTo("Juan Perez");
        assertThat(fromInteger.concepto()).isEqualTo("Compra de papeleria");
        assertThat(fromInteger.letras()).isEqualTo("MIL PESOS M/L");

        NuevoEgresoData fromNegativeScale = new NuevoEgresoData(
                2L, "Empresa", new BigDecimal("1E+4"),
                "Flete", T0, "DIEZ MIL PESOS M/L", 10L, T0);
        assertThat(fromNegativeScale.valor()).isEqualTo(new BigDecimal("10000.00"));
        assertThat(fromNegativeScale.valor().scale()).isEqualTo(2);

        NuevoEgresoData atUpperBound = new NuevoEgresoData(
                3L, "A".repeat(255), new BigDecimal("999999999999.00"),
                "B".repeat(255), T0, "C".repeat(255), 10L, T0);
        assertThat(atUpperBound.valor()).isEqualTo(new BigDecimal("999999999999.00"));
    }

    @Test
    void nuevoEgresoDataShouldRejectInvalidValorAndNumericBounds() {
        assertThatThrownBy(() -> new NuevoEgresoData(
                1L, "Beneficiario", null, "Concepto", T0, "Letras", 1L, T0))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("valor");

        assertThatThrownBy(() -> new NuevoEgresoData(
                1L, "Beneficiario", new BigDecimal("999.99"), "Concepto", T0, "Letras", 1L, T0))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("valor");

        assertThatThrownBy(() -> new NuevoEgresoData(
                1L, "Beneficiario", new BigDecimal("1500.555"), "Concepto", T0, "Letras", 1L, T0))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("valor");

        assertThatThrownBy(() -> new NuevoEgresoData(
                1L, "Beneficiario", new BigDecimal("1500.500"), "Concepto", T0, "Letras", 1L, T0))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("valor");

        assertThatThrownBy(() -> new NuevoEgresoData(
                1L, "Beneficiario", new BigDecimal("999999999999.01"), "Concepto", T0, "Letras", 1L, T0))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("valor");

        assertThatThrownBy(() -> new NuevoEgresoData(
                0L, "Beneficiario", new BigDecimal("1000.00"), "Concepto", T0, "Letras", 1L, T0))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("numero");

        assertThatThrownBy(() -> new NuevoEgresoData(
                1L, "Beneficiario", new BigDecimal("1000.00"), "Concepto", T0, "Letras", 0L, T0))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("createdBy");

        assertThatThrownBy(() -> new NuevoEgresoData(
                1L, "Beneficiario", new BigDecimal("1000.00"), "Concepto", null, "Letras", 1L, T0))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("fecha");

        assertThatThrownBy(() -> new NuevoEgresoData(
                1L, "Beneficiario", new BigDecimal("1000.00"), "Concepto", T0, "Letras", 1L, null))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("createdAt");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "1E+50000000",
            "1E+100000000",
            "1E-100000000",
            "-1E+100000000"
    })
    void nuevoEgresoDataShouldRejectExtremeExponentBigDecimalsInO1WithoutOom(String extremeValor) {
        // SEC-E4-01: compareTo antes de setScale evita expansion de BigInteger
        BigDecimal raw = new BigDecimal(extremeValor);
        assertThatThrownBy(() -> new NuevoEgresoData(
                1L, "Beneficiario", raw, "Concepto", T0, "Letras", 1L, T0))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("valor");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "   ",
            "\u3000",
            "\u2003",
            "\u3000\u3000\u3000\u3000\u3000",
            "Texto\ncon salto",
            "Texto\rcon retorno",
            "Texto\u0000nulo",
            "Texto al final\n",
            "\tCon tabulacion"
    })
    void nuevoEgresoDataShouldRejectBlankOrIsoControlCharactersInTexts(String invalidText) {
        assertThatThrownBy(() -> new NuevoEgresoData(
                1L, invalidText, new BigDecimal("1500.00"), "Concepto", T0, "Letras", 1L, T0))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("nombre");

        assertThatThrownBy(() -> new NuevoEgresoData(
                1L, "Beneficiario", new BigDecimal("1500.00"), invalidText, T0, "Letras", 1L, T0))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("concepto");

        assertThatThrownBy(() -> new NuevoEgresoData(
                1L, "Beneficiario", new BigDecimal("1500.00"), "Concepto", T0, invalidText, 1L, T0))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("letras");
    }

    @Test
    void nuevoEgresoDataShouldRejectTextsExceeding255CharactersOrNull() {
        String tooLong = "X".repeat(256);

        assertThatThrownBy(() -> new NuevoEgresoData(
                1L, tooLong, new BigDecimal("1500.00"), "Concepto", T0, "Letras", 1L, T0))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("nombre");

        assertThatThrownBy(() -> new NuevoEgresoData(
                1L, "Beneficiario", new BigDecimal("1500.00"), tooLong, T0, "Letras", 1L, T0))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("concepto");

        assertThatThrownBy(() -> new NuevoEgresoData(
                1L, "Beneficiario", new BigDecimal("1500.00"), "Concepto", T0, tooLong, 1L, T0))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("letras");

        assertThatThrownBy(() -> new NuevoEgresoData(
                1L, null, new BigDecimal("1500.00"), "Concepto", T0, "Letras", 1L, T0))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("nombre");
    }

    // -------------------------------------------------------------------------
    // UsuarioResumen y AnulacionInfo
    // -------------------------------------------------------------------------

    @Test
    void usuarioResumenShouldValidateAndTrimFields() {
        UsuarioResumen user = new UsuarioResumen(5L, " 005 ", " Maria Gomez ");
        assertThat(user.codigo()).isEqualTo("005");
        assertThat(user.nombre()).isEqualTo("Maria Gomez");

        assertThatThrownBy(() -> new UsuarioResumen(null, "005", "Maria"))
                .isInstanceOf(ValidationDomainException.class).extracting("field").isEqualTo("id");
        assertThatThrownBy(() -> new UsuarioResumen(0L, "005", "Maria"))
                .isInstanceOf(ValidationDomainException.class).extracting("field").isEqualTo("id");
        assertThatThrownBy(() -> new UsuarioResumen(5L, " ", "Maria"))
                .isInstanceOf(ValidationDomainException.class).extracting("field").isEqualTo("codigo");
        assertThatThrownBy(() -> new UsuarioResumen(5L, "005", null))
                .isInstanceOf(ValidationDomainException.class).extracting("field").isEqualTo("nombre");
    }

    @Test
    void anulacionInfoShouldValidateAllFieldsAndMotivoConstraints() {
        AnulacionInfo info = new AnulacionInfo(ADMIN, T1, "  Error de digitacion  ");
        assertThat(info.motivo()).isEqualTo("Error de digitacion");

        // QA-E4-02: limites exactos [5, 500]
        AnulacionInfo minLen = new AnulacionInfo(ADMIN, T1, "12345");
        assertThat(minLen.motivo()).isEqualTo("12345");
        AnulacionInfo maxLen = new AnulacionInfo(ADMIN, T1, "M".repeat(500));
        assertThat(maxLen.motivo()).hasSize(500);

        assertThatThrownBy(() -> new AnulacionInfo(null, T1, "Motivo"))
                .isInstanceOf(ValidationDomainException.class).extracting("field").isEqualTo("anuladoPor");
        assertThatThrownBy(() -> new AnulacionInfo(ADMIN, null, "Motivo"))
                .isInstanceOf(ValidationDomainException.class).extracting("field").isEqualTo("anuladoEn");
        assertThatThrownBy(() -> new AnulacionInfo(ADMIN, T1, "   "))
                .isInstanceOf(ValidationDomainException.class).extracting("field").isEqualTo("motivo");
        assertThatThrownBy(() -> new AnulacionInfo(ADMIN, T1, "1234"))
                .isInstanceOf(ValidationDomainException.class).extracting("field").isEqualTo("motivo");
        assertThatThrownBy(() -> new AnulacionInfo(ADMIN, T1, "  1234  "))
                .isInstanceOf(ValidationDomainException.class).extracting("field").isEqualTo("motivo");
        assertThatThrownBy(() -> new AnulacionInfo(ADMIN, T1, "\u3000"))
                .isInstanceOf(ValidationDomainException.class).extracting("field").isEqualTo("motivo");
        assertThatThrownBy(() -> new AnulacionInfo(ADMIN, T1, "\u2003"))
                .isInstanceOf(ValidationDomainException.class).extracting("field").isEqualTo("motivo");
        assertThatThrownBy(() -> new AnulacionInfo(ADMIN, T1, "\u3000".repeat(5)))
                .isInstanceOf(ValidationDomainException.class).extracting("field").isEqualTo("motivo");
        assertThatThrownBy(() -> new AnulacionInfo(ADMIN, T1, "Motivo\ninvalido"))
                .isInstanceOf(ValidationDomainException.class).extracting("field").isEqualTo("motivo");
        assertThatThrownBy(() -> new AnulacionInfo(ADMIN, T1, "M".repeat(501)))
                .isInstanceOf(ValidationDomainException.class).extracting("field").isEqualTo("motivo");
    }

    // -------------------------------------------------------------------------
    // Egreso invariants
    // -------------------------------------------------------------------------

    @Test
    void egresoShouldEnforceStateAndAuditInvariants() {
        Egreso activo = new Egreso(
                1L, 100L, "Proveedor", new BigDecimal("25000.00"), "Compra", T0,
                "VEINTICINCO MIL PESOS M/L", EstadoEgreso.ACTIVO, CREADOR, T0, null);
        assertThat(activo.estado()).isEqualTo(EstadoEgreso.ACTIVO);
        assertThat(activo.anulacion()).isNull();

        AnulacionInfo anulacionValida = new AnulacionInfo(ADMIN, T1, "Duplicado");
        Egreso anulado = new Egreso(
                1L, 100L, "Proveedor", new BigDecimal("25000.00"), "Compra", T0,
                "VEINTICINCO MIL PESOS M/L", EstadoEgreso.ANULADO, CREADOR, T0, anulacionValida);
        assertThat(anulado.estado()).isEqualTo(EstadoEgreso.ANULADO);
        assertThat(anulado.anulacion()).isEqualTo(anulacionValida);

        // ACTIVO con anulacion prohibido
        assertThatThrownBy(() -> new Egreso(
                1L, 100L, "Proveedor", new BigDecimal("25000.00"), "Compra", T0,
                "VEINTICINCO MIL PESOS M/L", EstadoEgreso.ACTIVO, CREADOR, T0, anulacionValida))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("anulacion");

        // ANULADO sin anulacion prohibido
        assertThatThrownBy(() -> new Egreso(
                1L, 100L, "Proveedor", new BigDecimal("25000.00"), "Compra", T0,
                "VEINTICINCO MIL PESOS M/L", EstadoEgreso.ANULADO, CREADOR, T0, null))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("anulacion");

        // ANULADO con anuladoEn < creadoEn prohibido
        AnulacionInfo anulacionAnterior = new AnulacionInfo(ADMIN, T0.minusSeconds(1), "Retroactivo");
        assertThatThrownBy(() -> new Egreso(
                1L, 100L, "Proveedor", new BigDecimal("25000.00"), "Compra", T0,
                "VEINTICINCO MIL PESOS M/L", EstadoEgreso.ANULADO, CREADOR, T0, anulacionAnterior))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("anuladoEn");

        // Escala de valor distinta de 2 o valor < 1000.00
        assertThatThrownBy(() -> new Egreso(
                1L, 100L, "Proveedor", new BigDecimal("25000"), "Compra", T0,
                "VEINTICINCO MIL PESOS M/L", EstadoEgreso.ACTIVO, CREADOR, T0, null))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("valor");

        assertThatThrownBy(() -> new Egreso(
                1L, 100L, "Proveedor", new BigDecimal("999.99"), "Compra", T0,
                "NOVECIENTOS PESOS M/L", EstadoEgreso.ACTIVO, CREADOR, T0, null))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("valor");
    }

    // -------------------------------------------------------------------------
    // EgresoPageResult y LockedEgresoState
    // -------------------------------------------------------------------------

    @Test
    void egresoPageResultShouldCreateDefensiveCopyAndValidateFields() {
        Egreso egreso = new Egreso(
                1L, 100L, "Proveedor", new BigDecimal("1000.00"), "Compra", T0,
                "MIL PESOS M/L", EstadoEgreso.ACTIVO, CREADOR, T0, null);
        List<Egreso> mutable = new ArrayList<>();
        mutable.add(egreso);

        EgresoPageResult page = new EgresoPageResult(mutable, 0, 20, 1L, 1, new BigDecimal("1000.00"));
        mutable.clear();

        assertThat(page.content()).hasSize(1);
        assertThatThrownBy(() -> page.content().add(egreso))
                .isInstanceOf(UnsupportedOperationException.class);

        assertThatThrownBy(() -> new EgresoPageResult(List.of(), 0, 20, 0L, 0, new BigDecimal("0")))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("totalValorActivo");

        assertThatThrownBy(() -> new EgresoPageResult(List.of(), 0, 20, 0L, 0, new BigDecimal("-1.00")))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("totalValorActivo");
    }

    @Test
    void lockedEgresoStateShouldValidateAllFields() {
        LockedEgresoState state = new LockedEgresoState(1L, 10L, EstadoEgreso.ACTIVO, T0);
        assertThat(state.estado()).isEqualTo(EstadoEgreso.ACTIVO);

        assertThatThrownBy(() -> new LockedEgresoState(0L, 10L, EstadoEgreso.ACTIVO, T0))
                .isInstanceOf(ValidationDomainException.class).extracting("field").isEqualTo("id");
        assertThatThrownBy(() -> new LockedEgresoState(1L, 0L, EstadoEgreso.ACTIVO, T0))
                .isInstanceOf(ValidationDomainException.class).extracting("field").isEqualTo("numero");
        assertThatThrownBy(() -> new LockedEgresoState(1L, 10L, null, T0))
                .isInstanceOf(ValidationDomainException.class).extracting("field").isEqualTo("estado");
        assertThatThrownBy(() -> new LockedEgresoState(1L, 10L, EstadoEgreso.ACTIVO, null))
                .isInstanceOf(ValidationDomainException.class).extracting("field").isEqualTo("creadoEn");
    }
}
