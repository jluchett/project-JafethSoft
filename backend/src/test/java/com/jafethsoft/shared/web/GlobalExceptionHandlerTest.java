package com.jafethsoft.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.jafethsoft.shared.config.TimeConfig;
import com.jafethsoft.shared.domain.exception.BusinessConflictException;
import com.jafethsoft.shared.domain.exception.ResourceNotFoundException;
import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.SecurityFilterAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.security.test.autoconfigure.webmvc.SecurityMockMvcAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Pruebas de capa web (@WebMvcTest) para GlobalExceptionHandler y CorrelationIdFilter:
 * formato RFC 9457 (application/problem+json), zona horaria -05:00, sanitizacion CRLF
 * de X-Correlation-Id y no exposicion de detalles internos en errores 500.
 */
@WebMvcTest(
        controllers = GlobalExceptionHandlerTest.TestProblemController.class,
        useDefaultFilters = false,
        excludeAutoConfiguration = {
                SecurityAutoConfiguration.class,
                UserDetailsServiceAutoConfiguration.class,
                ServletWebSecurityAutoConfiguration.class,
                SecurityFilterAutoConfiguration.class,
                SecurityMockMvcAutoConfiguration.class
        })
@Import({
        GlobalExceptionHandlerTest.TestProblemController.class,
        GlobalExceptionHandler.class,
        CorrelationIdFilter.class,
        TimeConfig.class
})
class GlobalExceptionHandlerTest {

    private static final String BASE_PATH = "/_test/problems";
    private static final String ALLOWED_CORRELATION_PATTERN = "^[a-zA-Z0-9._-]{1,64}$";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldReturn400WithErrorsArrayOnBeanValidationFailure() throws Exception {
        String invalidPayload = """
                {
                  "nombre": "   ",
                  "valor": 500.00
                }
                """;

        MvcResult result = mockMvc.perform(post(BASE_PATH + "/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(CorrelationIdFilter.CORRELATION_ID_HEADER, "req-validation-001")
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string(CorrelationIdFilter.CORRELATION_ID_HEADER, "req-validation-001"))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/validation-error"))
                .andExpect(jsonPath("$.title").value("Error de validación"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.instance").value(BASE_PATH + "/validate"))
                .andExpect(jsonPath("$.correlationId").value("req-validation-001"))
                .andExpect(jsonPath("$.timestamp", endsWith("-05:00")))
                .andExpect(jsonPath("$.errors", hasSize(2)))
                .andExpect(jsonPath("$.errors[*].field", hasItem("nombre")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("valor")))
                .andReturn();

        assertValidBogotaTimestamp(result.getResponse().getContentAsString());
    }

    @Test
    void shouldReturn400WithErrorsArrayOnConstraintViolationException() throws Exception {
        mockMvc.perform(get(BASE_PATH + "/constraint-violation"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/validation-error"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.timestamp", endsWith("-05:00")))
                .andExpect(jsonPath("$.correlationId", matchesPattern(ALLOWED_CORRELATION_PATTERN)))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("valor"));
    }

    @Test
    void shouldReturn400WithErrorsArrayOnValidationDomainException() throws Exception {
        mockMvc.perform(get(BASE_PATH + "/domain-validation"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/validation-error"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("El valor mínimo permitido para Caja Menor es $1.000 COP."))
                .andExpect(jsonPath("$.errors[0].field").value("valor"))
                .andExpect(jsonPath("$.timestamp", endsWith("-05:00")));
    }

    @Test
    void shouldReturn400OnMalformedJsonWithoutLeakingInternalClasses() throws Exception {
        MvcResult result = mockMvc.perform(post(BASE_PATH + "/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"ok\", \"valor\": \"no-es-numero\""))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/malformed-request"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.timestamp", endsWith("-05:00")))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body)
                .doesNotContain("jackson")
                .doesNotContain("java.math.BigDecimal");
    }

    @Test
    void shouldReturn400OnTypeMismatchWithoutLeakingJavaTypes() throws Exception {
        MvcResult result = mockMvc.perform(get(BASE_PATH + "/param-type").param("numero", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/validation-error"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors[0].field").value("numero"))
                .andReturn();

        assertThat(result.getResponse().getContentAsString())
                .doesNotContain("java.lang.Long")
                .doesNotContain("NumberFormatException");
    }

    @Test
    void shouldReturn404OnResourceNotFoundException() throws Exception {
        mockMvc.perform(get(BASE_PATH + "/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/resource-not-found"))
                .andExpect(jsonPath("$.title").value("Recurso no encontrado"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("No existe el recurso solicitado."))
                .andExpect(jsonPath("$.timestamp", endsWith("-05:00")));
    }

    @Test
    void shouldReturn409OnBusinessConflictException() throws Exception {
        mockMvc.perform(get(BASE_PATH + "/conflict"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/business-conflict"))
                .andExpect(jsonPath("$.title").value("Conflicto de negocio"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("El documento ya se encuentra anulado."))
                .andExpect(jsonPath("$.timestamp", endsWith("-05:00")));
    }

    @Test
    void shouldReturn405OnUnsupportedHttpMethod() throws Exception {
        mockMvc.perform(delete(BASE_PATH + "/only-get"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/method-not-allowed"))
                .andExpect(jsonPath("$.title").value("Método HTTP no permitido"))
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.timestamp", endsWith("-05:00")));
    }

    @Test
    void shouldReturn500WithoutExposingStackTraceInternalMessageOrSql() throws Exception {
        MvcResult result = mockMvc.perform(get(BASE_PATH + "/internal-error"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/internal-server-error"))
                .andExpect(jsonPath("$.title").value("Error interno del servidor"))
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.detail").value("Ocurrió un error inesperado al procesar la solicitud."))
                .andExpect(jsonPath("$.timestamp", endsWith("-05:00")))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body)
                .doesNotContain("SELECT")
                .doesNotContain("usuarios")
                .doesNotContain("TOP_SECRET_SQL_LEAK")
                .doesNotContain("IllegalStateException")
                .doesNotContain("com.jafethsoft")
                .doesNotContain("stackTrace");
    }

    @Test
    void shouldSanitizeCrlfAndControlCharsInCorrelationIdHeader() throws Exception {
        String maliciousHeader = "req-123\r\nFAKE_LOG: injected\u0000\t<script>";

        MvcResult result = mockMvc.perform(get(BASE_PATH + "/not-found")
                        .header(CorrelationIdFilter.CORRELATION_ID_HEADER, maliciousHeader))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn();

        String headerCorrelationId = result.getResponse().getHeader(CorrelationIdFilter.CORRELATION_ID_HEADER);
        JsonNode json = JsonMapper.builder().build().readTree(result.getResponse().getContentAsString());
        String bodyCorrelationId = json.get("correlationId").asString();

        assertThat(headerCorrelationId)
                .isNotBlank()
                .isEqualTo(bodyCorrelationId)
                .doesNotContain("\r", "\n", "\t", " ", ":", "<", ">", "\u0000")
                .matches(ALLOWED_CORRELATION_PATTERN);
        assertThat(headerCorrelationId.length()).isLessThanOrEqualTo(CorrelationIdFilter.MAX_CORRELATION_ID_LENGTH);
    }

    @Test
    void shouldTruncateOverlongCorrelationIdAndFallbackOnControlOnlyHeader() {
        String overlong = "a".repeat(120);
        String sanitizedOverlong = CorrelationIdFilter.sanitizeOrGenerate(overlong);
        assertThat(sanitizedOverlong)
                .hasSize(CorrelationIdFilter.MAX_CORRELATION_ID_LENGTH)
                .matches(ALLOWED_CORRELATION_PATTERN);

        String onlyInvalid = "\r\n\t   \u0007";
        String regenerated = CorrelationIdFilter.sanitizeOrGenerate(onlyInvalid);
        assertThat(regenerated)
                .isNotBlank()
                .matches(ALLOWED_CORRELATION_PATTERN);
    }

    @Test
    void shouldReuseSingleResolvedCorrelationIdBetweenErrorLogAndProblemDetailWhenFilterDidNotRun() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-02T16:00:00Z"), TimeConfig.BOGOTA_ZONE);
        GlobalExceptionHandler directHandler = new GlobalExceptionHandler(fixedClock);

        MDC.remove(CorrelationIdFilter.CORRELATION_ID_MDC_KEY);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", BASE_PATH + "/direct-internal-error");

        Logger logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
        ListAppender<ILoggingEvent> listAppender = new ListAppender<>();
        listAppender.start();
        logger.addAppender(listAppender);

        try {
            ResponseEntity<ProblemDetail> response = directHandler.handleGenericException(
                    new IllegalStateException("INTERNAL_SECRET_DETAIL"), request);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
            assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);

            ProblemDetail problem = response.getBody();
            assertThat(problem).isNotNull();
            assertThat(problem.getProperties()).isNotNull();

            Object bodyCorrelationIdObj = problem.getProperties().get("correlationId");
            assertThat(bodyCorrelationIdObj).isInstanceOf(String.class);
            String bodyCorrelationId = (String) bodyCorrelationIdObj;
            assertThat(bodyCorrelationId)
                    .isNotBlank()
                    .matches(ALLOWED_CORRELATION_PATTERN);

            assertThat(request.getAttribute(CorrelationIdFilter.CORRELATION_ID_MDC_KEY))
                    .isEqualTo(bodyCorrelationId);

            assertThat(listAppender.list)
                    .hasSize(1)
                    .first()
                    .satisfies(event -> {
                        assertThat(event.getLevel()).isEqualTo(Level.ERROR);
                        assertThat(event.getFormattedMessage())
                                .contains("[correlationId=" + bodyCorrelationId + "]");
                    });
        } finally {
            logger.detachAppender(listAppender);
            MDC.remove(CorrelationIdFilter.CORRELATION_ID_MDC_KEY);
        }
    }

    private void assertValidBogotaTimestamp(String jsonBody) {
        JsonNode root = JsonMapper.builder().build().readTree(jsonBody);
        String timestampRaw = root.get("timestamp").asString();
        OffsetDateTime parsed = OffsetDateTime.parse(timestampRaw);
        assertThat(parsed.getOffset()).isEqualTo(ZoneOffset.ofHours(-5));
    }

    record SampleValidationRequest(
            @NotBlank(message = "El nombre es obligatorio.") String nombre,
            @NotNull(message = "El valor es obligatorio.")
            @DecimalMin(value = "1000.00", message = "El valor mínimo es $1.000 COP.") BigDecimal valor) {
    }

    @RestController
    @RequestMapping(BASE_PATH)
    static class TestProblemController {

        private final Validator validator;

        TestProblemController(Validator validator) {
            this.validator = validator;
        }

        @PostMapping("/validate")
        String validate(@Valid @RequestBody SampleValidationRequest request) {
            return request.nombre();
        }

        @GetMapping("/constraint-violation")
        String triggerConstraintViolation() {
            SampleValidationRequest invalid = new SampleValidationRequest("Beneficiario", new BigDecimal("500.00"));
            Set<ConstraintViolation<SampleValidationRequest>> violations = validator.validate(invalid);
            throw new ConstraintViolationException(violations);
        }

        @GetMapping("/domain-validation")
        String triggerDomainValidation() {
            throw new ValidationDomainException("valor", "El valor mínimo permitido para Caja Menor es $1.000 COP.");
        }

        @GetMapping("/param-type")
        Long paramType(@RequestParam @Min(1) Long numero) {
            return numero;
        }

        @GetMapping("/not-found")
        String notFound() {
            throw new ResourceNotFoundException("No existe el recurso solicitado.");
        }

        @GetMapping("/conflict")
        String conflict() {
            throw new BusinessConflictException("El documento ya se encuentra anulado.");
        }

        @GetMapping("/only-get")
        String onlyGet() {
            return "ok";
        }

        @GetMapping("/internal-error")
        String internalError() {
            throw new IllegalStateException("SELECT * FROM usuarios WHERE secret = 'TOP_SECRET_SQL_LEAK'");
        }
    }
}
