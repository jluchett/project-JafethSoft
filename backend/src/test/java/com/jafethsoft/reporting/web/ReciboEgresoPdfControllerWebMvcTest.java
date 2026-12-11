package com.jafethsoft.reporting.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jafethsoft.auth.application.AuthService;
import com.jafethsoft.auth.application.JafethUserPrincipal;
import com.jafethsoft.auth.application.LoginRateLimitService;
import com.jafethsoft.auth.application.SecurityAuditLogger;
import com.jafethsoft.auth.config.SecurityConfig;
import com.jafethsoft.auth.domain.RoleInfo;
import com.jafethsoft.auth.domain.UserAccountPort;
import com.jafethsoft.auth.domain.UserAccountStatus;
import com.jafethsoft.auth.web.ActiveUserSessionRegistry;
import com.jafethsoft.auth.web.AuthController;
import com.jafethsoft.auth.web.AuthExceptionHandler;
import com.jafethsoft.auth.web.HttpSessionManager;
import com.jafethsoft.auth.web.ProblemAccessDeniedHandler;
import com.jafethsoft.auth.web.ProblemAuthenticationEntryPoint;
import com.jafethsoft.auth.web.ProblemDetailResponseWriter;
import com.jafethsoft.reporting.application.ReciboEgresoPdfService;
import com.jafethsoft.reporting.domain.PdfDocumentResult;
import com.jafethsoft.reporting.domain.ReportGenerationException;
import com.jafethsoft.shared.config.TimeConfig;
import com.jafethsoft.shared.domain.exception.ResourceNotFoundException;
import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import com.jafethsoft.shared.web.CorrelationIdFilter;
import com.jafethsoft.shared.web.GlobalExceptionHandler;
import com.jafethsoft.shared.web.ProblemDetailFactory;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Pruebas de capa web ({@code @WebMvcTest} con {@code SecurityConfig}) para
 * {@link ReciboEgresoPdfController}, {@link ReportingExceptionHandler} y cabeceras {@code DEC-IMPL-18}:
 * RBAC 3 roles, {@code must_change_password}, {@code inline}/{@code attachment}, {@code SAMEORIGIN} + CSP
 * exclusivos del endpoint PDF frente a {@code DENY} en el resto de la API, y errores RFC 9457.
 */
@WebMvcTest(
        controllers = {
                ReciboEgresoPdfController.class,
                AuthController.class
        },
        properties = {
                "app.auth.cookie.secure=false",
                "app.auth.cookie.same-site=Lax",
                "app.auth.cors.allowed-origins=http://localhost:5173",
                "app.auth.session.max-absolute-hours=8",
                "app.auth.session.idle-timeout=30m",
                "app.auth.brute-force.max-failed-attempts=5",
                "app.auth.brute-force.lockout-minutes=15",
                "app.auth.rate-limit.ip-max-attempts=20",
                "app.auth.rate-limit.ip-window-minutes=15",
                "app.auth.rate-limit.max-tracked-ips=10000"
        })
@Import({
        SecurityConfig.class,
        ProblemDetailFactory.class,
        GlobalExceptionHandler.class,
        AuthExceptionHandler.class,
        ReportingExceptionHandler.class,
        CorrelationIdFilter.class,
        ProblemDetailResponseWriter.class,
        ProblemAuthenticationEntryPoint.class,
        ProblemAccessDeniedHandler.class,
        ActiveUserSessionRegistry.class,
        HttpSessionManager.class,
        ReciboEgresoPdfControllerWebMvcTest.FixedClockTestConfig.class
})
class ReciboEgresoPdfControllerWebMvcTest {

    private static final byte[] SAMPLE_PDF = "%PDF-1.4\nrecibo".getBytes(StandardCharsets.US_ASCII);

    @TestConfiguration
    static class FixedClockTestConfig {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-09T19:00:00Z"), TimeConfig.BOGOTA_ZONE);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReciboEgresoPdfService reciboEgresoPdfService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private LoginRateLimitService loginRateLimitService;

    @MockitoBean
    private SecurityAuditLogger securityAuditLogger;

    @MockitoBean
    private UserAccountPort userAccountPort;

    private JafethUserPrincipal adminPrincipal;
    private JafethUserPrincipal accountantPrincipal;
    private JafethUserPrincipal sellerPrincipal;
    private JafethUserPrincipal mustChangePrincipal;

    @BeforeEach
    void setUp() {
        adminPrincipal = new JafethUserPrincipal(
                1L, "001", "ADMIN",
                new RoleInfo(1L, "01", "ADMINISTRADOR", "ROLE_ADMIN"), true, false);
        accountantPrincipal = new JafethUserPrincipal(
                2L, "002", "CONTADOR",
                new RoleInfo(2L, "02", "CONTADOR", "ROLE_ACCOUNTANT"), true, false);
        sellerPrincipal = new JafethUserPrincipal(
                3L, "003", "VENDEDOR",
                new RoleInfo(3L, "03", "VENDEDOR", "ROLE_SELLER"), true, false);
        mustChangePrincipal = new JafethUserPrincipal(
                4L, "004", "ADMIN TEMP",
                new RoleInfo(1L, "01", "ADMINISTRADOR", "ROLE_ADMIN"), true, true);

        when(userAccountPort.findAccountStatusById(1L)).thenReturn(Optional.of(new UserAccountStatus(1L, true, false)));
        when(userAccountPort.findAccountStatusById(2L)).thenReturn(Optional.of(new UserAccountStatus(2L, true, false)));
        when(userAccountPort.findAccountStatusById(3L)).thenReturn(Optional.of(new UserAccountStatus(3L, true, false)));
        when(userAccountPort.findAccountStatusById(4L)).thenReturn(Optional.of(new UserAccountStatus(4L, true, true)));
    }

    @Test
    void allThreeRolesShouldDownloadInlineAndAttachmentPdfWithDecImpl18Headers() throws Exception {
        PdfDocumentResult pdf = new PdfDocumentResult(SAMPLE_PDF, "recibo-egreso-1001.pdf", 1001L, false);
        when(reciboEgresoPdfService.generarReciboEgresoPdf(1001L)).thenReturn(pdf);

        for (JafethUserPrincipal principal : new JafethUserPrincipal[] {
                adminPrincipal, accountantPrincipal, sellerPrincipal }) {
            mockMvc.perform(get("/api/v1/egresos/1001/pdf").with(user(principal)))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                    .andExpect(content().bytes(SAMPLE_PDF))
                    .andExpect(header().string(
                            HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"recibo-egreso-1001.pdf\""))
                    .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                    .andExpect(header().string("X-Frame-Options", "SAMEORIGIN"))
                    .andExpect(header().string(
                            "Content-Security-Policy", "default-src 'none'; frame-ancestors 'self'"))
                    .andExpect(header().string("Referrer-Policy", "no-referrer"));
        }

        mockMvc.perform(get("/api/v1/egresos/1001/pdf").param("download", "true").with(user(accountantPrincipal)))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"recibo-egreso-1001.pdf\""));
    }

    @Test
    void nonPdfEndpointsShouldKeepXFrameOptionsDenyWithoutPdfCsp() throws Exception {
        mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isNoContent())
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().doesNotExist("Content-Security-Policy"));
    }

    @Test
    void anonymousAndMustChangePasswordUsersShouldBeRejected() throws Exception {
        mockMvc.perform(get("/api/v1/egresos/1001/pdf"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mockMvc.perform(get("/api/v1/egresos/1001/pdf").with(user(mustChangePrincipal)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/password-change-required"));
    }

    @Test
    void invalidNumberNotFoundAndGenerationFailureShouldReturnRfc9457WithoutInternalLeakage() throws Exception {
        when(reciboEgresoPdfService.generarReciboEgresoPdf(0L))
                .thenThrow(new ValidationDomainException("numero", "El número de egreso debe ser mayor que cero."));
        when(reciboEgresoPdfService.generarReciboEgresoPdf(999L))
                .thenThrow(new ResourceNotFoundException("No existe un egreso registrado con el número 999."));
        when(reciboEgresoPdfService.generarReciboEgresoPdf(500L))
                .thenThrow(new ReportGenerationException("net.sf.jasperreports.engine.JRException: detalle interno"));

        mockMvc.perform(get("/api/v1/egresos/0/pdf").with(user(adminPrincipal)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/validation-error"));

        mockMvc.perform(get("/api/v1/egresos/abc/pdf").with(user(adminPrincipal)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mockMvc.perform(get("/api/v1/egresos/999/pdf").with(user(adminPrincipal)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/resource-not-found"));

        mockMvc.perform(get("/api/v1/egresos/500/pdf").with(user(adminPrincipal)))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/internal-server-error"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty())
                .andExpect(content().string(not(containsString("JRException"))))
                .andExpect(content().string(not(containsString("detalle interno"))));
    }
}
