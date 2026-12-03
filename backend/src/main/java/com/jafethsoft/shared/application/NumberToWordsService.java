package com.jafethsoft.shared.application;

import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * Servicio transversal para convertir montos monetarios y enteros a su expresion oficial en letras
 * en espanol en MAYUSCULAS con tildes RAE (UTF-8), corrigiendo el 100% de errores ortograficos y
 * limitaciones de rango de la funcion legada {@code simbolos()} (CMP-18, ADR-008, TC-NTW-01..03).
 */
@Service
public class NumberToWordsService {

    public static final String DEFAULT_CURRENCY_SUFFIX = "PESOS M/L";
    public static final long MAX_SUPPORTED_AMOUNT = 999_999_999_999L;

    private static final Locale ES_CO_LOCALE = Locale.of("es", "CO");
    private static final Pattern MULTI_WHITESPACE = Pattern.compile("\\s+");
    private static final String DEFAULT_SINGULAR_SUFFIX = "PESO M/L";

    private static final String[] HASTA_VEINTINUEVE = {
            "",
            "UNO",
            "DOS",
            "TRES",
            "CUATRO",
            "CINCO",
            "SEIS",
            "SIETE",
            "OCHO",
            "NUEVE",
            "DIEZ",
            "ONCE",
            "DOCE",
            "TRECE",
            "CATORCE",
            "QUINCE",
            "DIECISÉIS",
            "DIECISIETE",
            "DIECIOCHO",
            "DIECINUEVE",
            "VEINTE",
            "VEINTIUNO",
            "VEINTIDÓS",
            "VEINTITRÉS",
            "VEINTICUATRO",
            "VEINTICINCO",
            "VEINTISÉIS",
            "VEINTISIETE",
            "VEINTIOCHO",
            "VEINTINUEVE"
    };

    private static final String[] DECENAS = {
            "",
            "",
            "",
            "TREINTA",
            "CUARENTA",
            "CINCUENTA",
            "SESENTA",
            "SETENTA",
            "OCHENTA",
            "NOVENTA"
    };

    private static final String[] CENTENAS = {
            "",
            "CIENTO",
            "DOSCIENTOS",
            "TRESCIENTOS",
            "CUATROCIENTOS",
            "QUINIENTOS",
            "SEISCIENTOS",
            "SETECIENTOS",
            "OCHOCIENTOS",
            "NOVECIENTOS"
    };

    private final MoneyFormatter moneyFormatter;

    public NumberToWordsService(MoneyFormatter moneyFormatter) {
        this.moneyFormatter = Objects.requireNonNull(
                moneyFormatter, "moneyFormatter no puede ser nulo");
    }

    /**
     * Redondea el valor con {@link MoneyFormatter#redondearVisual(BigDecimal)} ({@code HALF_UP})
     * y lo convierte a letras usando el sufijo por defecto {@value #DEFAULT_CURRENCY_SUFFIX}.
     */
    public String convertir(BigDecimal valor) {
        return convertir(valor, DEFAULT_CURRENCY_SUFFIX);
    }

    /**
     * Redondea el valor con {@link MoneyFormatter#redondearVisual(BigDecimal)} ({@code HALF_UP})
     * y lo convierte a letras usando el sufijo monetario configurable suministrado.
     */
    public String convertir(BigDecimal valor, String sufijoMoneda) {
        if (valor == null) {
            throw new ValidationDomainException("valor", "El valor monetario es obligatorio.");
        }
        if (sufijoMoneda == null || sufijoMoneda.isBlank()) {
            throw new ValidationDomainException(
                    "sufijoMoneda", "El sufijo de moneda es obligatorio.");
        }
        if (valor.signum() < 0) {
            throw new ValidationDomainException(
                    "valor", "El valor monetario no puede ser negativo.");
        }

        long montoRedondeado = moneyFormatter.redondearVisual(valor);
        validarRango(montoRedondeado);

        String sufijoNormalizado = MULTI_WHITESPACE
                .matcher(sufijoMoneda.trim())
                .replaceAll(" ")
                .toUpperCase(ES_CO_LOCALE);

        String palabras = convertirEntero(montoRedondeado, true);

        if (DEFAULT_CURRENCY_SUFFIX.equals(sufijoNormalizado)) {
            if (montoRedondeado == 1L) {
                return palabras + " " + DEFAULT_SINGULAR_SUFFIX;
            }
            if (montoRedondeado > 0L && montoRedondeado % 1_000_000L == 0L) {
                return palabras + " DE " + DEFAULT_CURRENCY_SUFFIX;
            }
            return palabras + " " + DEFAULT_CURRENCY_SUFFIX;
        }

        return palabras + " " + sufijoNormalizado;
    }

    /**
     * Devuelve la expresion numerica cardinal en espanol (MAYUSCULAS con tildes RAE) sin sufijo
     * monetario para valores en el rango {@code [0, 999_999_999_999]}.
     */
    public String convertirNumeroPuro(long numero) {
        validarRango(numero);
        return convertirEntero(numero, false);
    }

    private void validarRango(long numero) {
        if (numero < 0L) {
            throw new ValidationDomainException(
                    "valor", "El valor monetario no puede ser negativo.");
        }
        if (numero > MAX_SUPPORTED_AMOUNT) {
            throw new ValidationDomainException(
                    "valor",
                    "El valor monetario excede el máximo soportado (" + MAX_SUPPORTED_AMOUNT + ").");
        }
    }

    private String convertirEntero(long numero, boolean apocoparUno) {
        if (numero == 0L) {
            return "CERO";
        }

        int millones = (int) (numero / 1_000_000L);
        int resto = (int) (numero % 1_000_000L);

        StringBuilder sb = new StringBuilder();
        if (millones == 1) {
            sb.append("UN MILLÓN");
        } else if (millones > 1) {
            sb.append(convertirHasta999999(millones, true)).append(" MILLONES");
        }

        if (resto > 0) {
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(convertirHasta999999(resto, apocoparUno));
        }
        return sb.toString();
    }

    private String convertirHasta999999(int numero, boolean apocoparUno) {
        int miles = numero / 1_000;
        int unidades = numero % 1_000;

        StringBuilder sb = new StringBuilder();
        if (miles == 1) {
            sb.append("MIL");
        } else if (miles > 1) {
            sb.append(convertirHasta999(miles, true)).append(" MIL");
        }

        if (unidades > 0) {
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(convertirHasta999(unidades, apocoparUno));
        }
        return sb.toString();
    }

    private String convertirHasta999(int numero, boolean apocoparUno) {
        if (numero == 100) {
            return "CIEN";
        }

        int centena = numero / 100;
        int resto = numero % 100;

        StringBuilder sb = new StringBuilder();
        if (centena > 0) {
            sb.append(CENTENAS[centena]);
        }

        if (resto > 0) {
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(convertirHasta99(resto, apocoparUno));
        }
        return sb.toString();
    }

    private String convertirHasta99(int numero, boolean apocoparUno) {
        if (numero < 30) {
            if (apocoparUno && numero == 1) {
                return "UN";
            }
            if (apocoparUno && numero == 21) {
                return "VEINTIÚN";
            }
            return HASTA_VEINTINUEVE[numero];
        }

        int decena = numero / 10;
        int unidad = numero % 10;
        if (unidad == 0) {
            return DECENAS[decena];
        }
        String unidadTexto = (apocoparUno && unidad == 1) ? "UN" : HASTA_VEINTINUEVE[unidad];
        return DECENAS[decena] + " Y " + unidadTexto;
    }
}
