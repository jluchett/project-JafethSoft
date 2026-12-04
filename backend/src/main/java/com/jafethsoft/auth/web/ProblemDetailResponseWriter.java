package com.jafethsoft.auth.web;

import com.jafethsoft.shared.web.CorrelationIdFilter;
import com.jafethsoft.shared.web.ProblemDetailFactory;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Objects;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Escritor directo de respuestas RFC 9457 ({@code application/problem+json;charset=UTF-8})
 * desde filtros de seguridad, {@code AuthenticationEntryPoint} y {@code AccessDeniedHandler},
 * usando Jackson 3 ({@link JsonMapper}) y propagando {@code X-Correlation-Id}.
 */
@Component
public class ProblemDetailResponseWriter {

    public static final String PROBLEM_JSON_UTF8 = "application/problem+json;charset=UTF-8";

    private final ProblemDetailFactory problemDetailFactory;
    private final JsonMapper jsonMapper;

    @Autowired
    public ProblemDetailResponseWriter(
            ProblemDetailFactory problemDetailFactory,
            ObjectProvider<JsonMapper> jsonMapperProvider) {
        this.problemDetailFactory = Objects.requireNonNull(
                problemDetailFactory, "problemDetailFactory no puede ser nulo");
        Objects.requireNonNull(jsonMapperProvider, "jsonMapperProvider no puede ser nulo");
        this.jsonMapper = jsonMapperProvider.getIfAvailable(() -> JsonMapper.builder().build());
    }

    public ProblemDetailResponseWriter(ProblemDetailFactory problemDetailFactory, JsonMapper jsonMapper) {
        this.problemDetailFactory = Objects.requireNonNull(
                problemDetailFactory, "problemDetailFactory no puede ser nulo");
        this.jsonMapper = Objects.requireNonNull(jsonMapper, "jsonMapper no puede ser nulo");
    }

    public void write(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            String errorSlug,
            String title,
            String detail) throws IOException {
        writeInternal(request, response, status, errorSlug, title, detail, null);
    }

    public void writeRateLimited(
            HttpServletRequest request,
            HttpServletResponse response,
            long retryAfterSeconds,
            String detail) throws IOException {
        writeInternal(
                request,
                response,
                HttpStatus.TOO_MANY_REQUESTS,
                "rate-limit-exceeded",
                "Demasiados intentos",
                detail,
                Math.max(1L, retryAfterSeconds));
    }

    private void writeInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            String errorSlug,
            String title,
            String detail,
            Long retryAfterSeconds) throws IOException {

        String correlationId = problemDetailFactory.resolveCorrelationId(request);
        if (response.getHeader(CorrelationIdFilter.CORRELATION_ID_HEADER) == null) {
            response.setHeader(CorrelationIdFilter.CORRELATION_ID_HEADER, correlationId);
        }
        if (retryAfterSeconds != null) {
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        }

        ProblemDetail problem = problemDetailFactory.create(
                status,
                errorSlug,
                title,
                detail,
                request,
                null,
                correlationId);

        response.setStatus(status.value());
        response.setContentType(PROBLEM_JSON_UTF8);
        byte[] payload = jsonMapper.writeValueAsBytes(problem);
        response.getOutputStream().write(payload);
        response.getOutputStream().flush();
    }
}
