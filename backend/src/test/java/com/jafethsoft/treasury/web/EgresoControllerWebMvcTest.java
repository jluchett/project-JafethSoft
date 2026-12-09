package com.jafethsoft.treasury.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import com.jafethsoft.auth.web.filter.MustChangePasswordGuardFilter;
import com.jafethsoft.shared.application.MoneyFormatter;
import com.jafethsoft.shared.config.TimeConfig;
import com.jafethsoft.shared.domain.ConsecutivoProvisional;
import com.jafethsoft.shared.domain.TipoDocumento;
import com.jafethsoft.shared.domain.exception.BusinessConflictException;
import com.jafethsoft.shared.domain.exception.ResourceNotFoundException;
import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import com.jafethsoft.shared.web.CorrelationIdFilter;
import com.jafethsoft.shared.web.GlobalExceptionHandler;
import com.jafethsoft.shared.web.ProblemDetailFactory;
import com.jafethsoft.treasury.application.EgresoCreadoResult;
import com.jafethsoft.treasury.application.EgresoService;
import com.jafethsoft.treasury.domain.AnulacionInfo;
import com.jafethsoft.treasury.domain.Egreso;
import com.jafethsoft.treasury.domain.EgresoPageResult;
import com.jafethsoft.treasury.domain.EstadoEgreso;
import com.jafethsoft.treasury.domain.UsuarioResumen;
import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Pruebas de capa web ({@code @WebMvcTest} con {@code SecurityConfig}) para {@link EgresoController}
 * y {@link TreasuryExceptionHandler}: matriz RBAC completa (4 identidades x 5 endpoints),
 * guardia {@code must_change_password}, CSRF obligatorio, inmutabilidad estructural ({@code TC-IMM-01}),
 * validaciones HTTP {@code DEC-IMPL-17}, serializacion monetaria {@code ADR-008} y conflictos {@code 409}.
 */
@WebMvcTest(
        controllers = {
                EgresoController.class,
                AuthController.class
        },
        useDefaultFilters = false)
@Import({
        EgresoController.class,
        AuthController.class,
        TreasuryExceptionHandler.class,
        MoneyFormatter.class,
        SecurityConfig.class,
        AuthExceptionHandler.class,
        GlobalExceptionHandler.class,
        ProblemDetailFactory.class,
        ProblemDetailResponseWriter.class,
        ProblemAuthenticationEntryPoint.class,
        ProblemAccessDeniedHandler.class,
        HttpSessionManager.class,
        ActiveUserSessionRegistry.class,
        SecurityAuditLogger.class,
        LoginRateLimitService.class,
        CorrelationIdFilter.class,
        EgresoControllerWebMvcTest.FixedClockTestConfig.class
})
class EgresoControllerWebMvcTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-04T15:00:00Z");
    private static final ZoneOffset BOGOTA_OFFSET = ZoneOffset.ofHours(-5);
    private static final OffsetDateTime SAMPLE_TIME = OffsetDateTime.of(2026, 11, 27, 14, 40, 0, 0, BOGOTA_OFFSET);

    private static final RoleInfo ADMIN_ROLE = new RoleInfo(1L, "01", "ADMINISTRADOR", "ROLE_ADMIN");
    private static final RoleInfo ACCOUNTANT_ROLE = new RoleInfo(2L, "02", "CONTADOR", "ROLE_ACCOUNTANT");
    private static final RoleInfo SELLER_ROLE = new RoleInfo(3L, "03", "VENDEDOR", "ROLE_SELLER");

    private static final JafethUserPrincipal ADMIN_PRINCIPAL =
            new JafethUserPrincipal(1L, "001", "ADMINISTRADOR PRINCIPAL", ADMIN_ROLE, true, false);
    private static final JafethUserPrincipal ACCOUNTANT_PRINCIPAL =
            new JafethUserPrincipal(2L, "002", "CONTADOR DEMO", ACCOUNTANT_ROLE, true, false);
    private static final JafethUserPrincipal SELLER_PRINCIPAL =
            new JafethUserPrincipal(3L, "003", "VENDEDOR DEMO", SELLER_ROLE, true, false);
    private static final JafethUserPrincipal MUST_CHANGE_PRINCIPAL =
            new JafethUserPrincipal(4L, "004", "ADMIN TEMPORAL", ADMIN_ROLE, true, true);

    private static final UsuarioResumen SELLER_SUMMARY = new UsuarioResumen(3L, "003", "VENDEDOR DEMO");
    private static final UsuarioResumen ADMIN_SUMMARY = new UsuarioResumen(1L, "001", "ADMINISTRADOR PRINCIPAL");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EgresoService egresoService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private UserAccountPort userAccountPort;

    @BeforeEach
    void setUp() {
        when(userAccountPort.findAccountStatusById(1L))
                .thenReturn(Optional.of(new UserAccountStatus(1L, true, false)));
        when(userAccountPort.findAccountStatusById(2L))
                .thenReturn(Optional.of(new UserAccountStatus(2L, true, false)));
        when(userAccountPort.findAccountStatusById(3L))
                .thenReturn(Optional.of(new UserAccountStatus(3L, true, false)));
        when(userAccountPort.findAccountStatusById(4L))
                .thenReturn(Optional.of(new UserAccountStatus(4L, true, true)));
    }

    // -------------------------------------------------------------------------
    // 1. Matriz RBAC completa (4 identidades x 5 endpoints) + must_change_password
    // -------------------------------------------------------------------------

    @Test
    void rbacShouldReturn401ForAnonymousAcrossAllFiveEndpoints() throws Exception {
        Cookie xsrf = fetchXsrfCookie();

        mockMvc.perform(get("/api/v1/egresos/siguiente-numero-provisional"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/authentication-failed"));

        mockMvc.perform(get("/api/v1/egresos"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/authentication-failed"));

        mockMvc.perform(get("/api/v1/egresos/1002"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/authentication-failed"));

        mockMvc.perform(post("/api/v1/egresos")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Beneficiario\",\"valor\":1500.00,\"concepto\":\"Compra\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/authentication-failed"));

        mockMvc.perform(post("/api/v1/egresos/1002/anular")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Motivo valido de anulacion\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/authentication-failed"));
    }

    @Test
    void rbacShouldEnforceAccountantSellerAndAdminPermissionsAcrossAllFiveEndpoints() throws Exception {
        Cookie xsrf = fetchXsrfCookie();
        Egreso activeEgreso = sampleActiveEgreso(1002L, new BigDecimal("45000.00"));
        Egreso annulledEgreso = sampleAnnulledEgreso(1002L);
        EgresoPageResult pageResult = new EgresoPageResult(
                List.of(activeEgreso), 0, 20, 1L, 1, new BigDecimal("45000.00"));

        when(egresoService.consultarSiguienteNumeroProvisional())
                .thenReturn(ConsecutivoProvisional.of(TipoDocumento.CAJA_MENOR, 1002L, null));
        when(egresoService.listarEgresos(any())).thenReturn(pageResult);
        when(egresoService.obtenerPorNumero(1002L)).thenReturn(activeEgreso);
        when(egresoService.crearEgreso(any())).thenReturn(new EgresoCreadoResult(activeEgreso, false));
        when(egresoService.anularEgreso(any())).thenReturn(annulledEgreso);

        String validCreateBody = "{\"nombre\":\"PAPELERIA CENTRAL\",\"valor\":45000.00,\"concepto\":\"Resmas\",\"numeroProvisionalMostrado\":1002}";
        String validAnnulBody = "{\"motivo\":\"Error en beneficiario registrado\"}";

        // 02 CONTADOR: 200 en los 3 GET, 403 en ambos POST
        mockMvc.perform(get("/api/v1/egresos/siguiente-numero-provisional").with(user(ACCOUNTANT_PRINCIPAL)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.tipoDocumento").value("CAJA_MENOR"))
                .andExpect(jsonPath("$.numeroProvisional").value(1002))
                .andExpect(jsonPath("$.esProvisional").value(true));

        mockMvc.perform(get("/api/v1/egresos").with(user(ACCOUNTANT_PRINCIPAL)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")));

        mockMvc.perform(get("/api/v1/egresos/1002").with(user(ACCOUNTANT_PRINCIPAL)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")));

        mockMvc.perform(post("/api/v1/egresos")
                        .with(user(ACCOUNTANT_PRINCIPAL))
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateBody))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/access-denied"));

        mockMvc.perform(post("/api/v1/egresos/1002/anular")
                        .with(user(ACCOUNTANT_PRINCIPAL))
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validAnnulBody))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/access-denied"));

        // 03 VENDEDOR: 200 en los 3 GET, 201 en POST /egresos, 403 en POST /anular
        mockMvc.perform(get("/api/v1/egresos/siguiente-numero-provisional").with(user(SELLER_PRINCIPAL)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/egresos").with(user(SELLER_PRINCIPAL)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/egresos/1002").with(user(SELLER_PRINCIPAL)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/egresos")
                        .with(user(SELLER_PRINCIPAL))
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateBody))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/v1/egresos/1002"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.numero").value(1002));

        mockMvc.perform(post("/api/v1/egresos/1002/anular")
                        .with(user(SELLER_PRINCIPAL))
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validAnnulBody))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/access-denied"));

        // 01 ADMINISTRADOR: 200 en los 3 GET, 201 en POST /egresos, 200 en POST /anular
        mockMvc.perform(get("/api/v1/egresos/siguiente-numero-provisional").with(user(ADMIN_PRINCIPAL)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/egresos").with(user(ADMIN_PRINCIPAL)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/egresos/1002").with(user(ADMIN_PRINCIPAL)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/egresos")
                        .with(user(ADMIN_PRINCIPAL))
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateBody))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/v1/egresos/1002"));

        mockMvc.perform(post("/api/v1/egresos/1002/anular")
                        .with(user(ADMIN_PRINCIPAL))
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validAnnulBody))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.estado").value("ANULADO"))
                .andExpect(jsonPath("$.anulacion.anuladoPor.codigo").value("001"))
                .andExpect(jsonPath("$.anulacion.anuladoEn", endsWith("-05:00")));

        // Usuario con must_change_password=true bloqueado con 403 password-change-required
        mockMvc.perform(get("/api/v1/egresos").with(user(MUST_CHANGE_PRINCIPAL)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(
                        "https://jafethsoft.local/problems/" + MustChangePasswordGuardFilter.PASSWORD_CHANGE_REQUIRED_SLUG));
    }

    // -------------------------------------------------------------------------
    // 2. CSRF obligatorio + Inmutabilidad estructural (TC-IMM-01)
    // -------------------------------------------------------------------------

    @Test
    void shouldRejectMutatingPostsWithoutCsrfAndReturn405OnPutPatchDelete() throws Exception {
        mockMvc.perform(post("/api/v1/egresos")
                        .with(user(ADMIN_PRINCIPAL))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Beneficiario\",\"valor\":1500.00,\"concepto\":\"Compra\"}"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/access-denied"));

        mockMvc.perform(post("/api/v1/egresos/1/anular")
                        .with(user(ADMIN_PRINCIPAL))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Motivo valido de anulacion\"}"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/access-denied"));

        Cookie xsrf = fetchXsrfCookie();

        // TC-IMM-01: PUT, PATCH, DELETE sobre /api/v1/egresos y /api/v1/egresos/1 -> 405 ProblemDetail + Allow
        for (var builder : List.of(
                put("/api/v1/egresos"),
                patch("/api/v1/egresos"),
                delete("/api/v1/egresos"),
                put("/api/v1/egresos/1"),
                patch("/api/v1/egresos/1"),
                delete("/api/v1/egresos/1"))) {
            mockMvc.perform(builder
                            .with(user(ADMIN_PRINCIPAL))
                            .cookie(xsrf)
                            .header("X-XSRF-TOKEN", xsrf.getValue()))
                    .andExpect(status().isMethodNotAllowed())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(header().exists(HttpHeaders.ALLOW))
                    .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/method-not-allowed"))
                    .andExpect(jsonPath("$.status").value(405));
        }
    }

    // -------------------------------------------------------------------------
    // 3. Validacion HTTP, serializacion JSON (DEC-IMPL-17, ADR-008) y 409 lock
    // -------------------------------------------------------------------------

    @Test
    void postEgresosShouldValidatePayloadsPreserveExactScaleTwoAndFormatVisualHalfUp() throws Exception {
        Cookie xsrf = fetchXsrfCookie();

        // 400 validation-error: valor < 1000.00, scale > 2, exponente extremo SEC-E4-01, nombre vacio/ISO control
        List<String> invalidBodies = List.of(
                "{\"nombre\":\"Beneficiario\",\"valor\":999.99,\"concepto\":\"Compra\"}",
                "{\"nombre\":\"Beneficiario\",\"valor\":1500.555,\"concepto\":\"Compra\"}",
                "{\"nombre\":\"Beneficiario\",\"valor\":1E+50000000,\"concepto\":\"Compra\"}",
                "{\"nombre\":\"   \",\"valor\":1500.00,\"concepto\":\"Compra\"}",
                "{\"nombre\":\"Beneficiario\\nInvalido\",\"valor\":1500.00,\"concepto\":\"Compra\"}");

        for (String body : invalidBodies) {
            mockMvc.perform(post("/api/v1/egresos")
                            .with(user(SELLER_PRINCIPAL))
                            .cookie(xsrf)
                            .header("X-XSRF-TOKEN", xsrf.getValue())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/validation-error"));
        }

        // JSON mal formado -> 400 malformed-request
        mockMvc.perform(post("/api/v1/egresos")
                        .with(user(SELLER_PRINCIPAL))
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{malformed-json"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/malformed-request"));

        // 201 Created con valor 1500.50 -> valor exacto 1500.50, valorVisual 1501, valorFormateado "$ 1.501", -05:00
        Egreso fractional = sampleActiveEgreso(1002L, new BigDecimal("1500.50"));
        when(egresoService.crearEgreso(any())).thenReturn(new EgresoCreadoResult(fractional, true));

        MvcResult created = mockMvc.perform(post("/api/v1/egresos")
                        .with(user(SELLER_PRINCIPAL))
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"PAPELERIA\",\"valor\":1500.50,\"concepto\":\"Compra\",\"numeroProvisionalMostrado\":1001}"))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/v1/egresos/1002"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.numero").value(1002))
                .andExpect(jsonPath("$.numeroCambioRespectoProvisional").value(true))
                .andExpect(jsonPath("$.valor").value(1500.50))
                .andExpect(jsonPath("$.valorVisual").value(1501))
                .andExpect(jsonPath("$.valorFormateado").value("$ 1.501"))
                .andExpect(jsonPath("$.fecha", endsWith("-05:00")))
                .andExpect(jsonPath("$.creadoEn", endsWith("-05:00")))
                .andReturn();

        assertThat(created.getResponse().getContentAsString()).contains("\"valor\":1500.50");
    }

    @Test
    void getEgresosAndDetailShouldValidateQueryParamsReturnTotalsAndHandleErrors() throws Exception {
        // Query params invalidos -> 400 validation-error
        mockMvc.perform(get("/api/v1/egresos").param("sort", "malicioso").with(user(ADMIN_PRINCIPAL)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/validation-error"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("sort")));

        mockMvc.perform(get("/api/v1/egresos").param("estado", "INVALIDO").with(user(ADMIN_PRINCIPAL)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/validation-error"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("estado")));

        mockMvc.perform(get("/api/v1/egresos")
                        .param("fechaDesde", "2026-11-28")
                        .param("fechaHasta", "2026-11-27")
                        .with(user(ADMIN_PRINCIPAL)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/validation-error"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("fechaDesde")));

        mockMvc.perform(get("/api/v1/egresos").param("size", "101").with(user(ADMIN_PRINCIPAL)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/validation-error"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("size")));

        mockMvc.perform(get("/api/v1/egresos").param("nombre", "abc\u0000def").with(user(ADMIN_PRINCIPAL)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/validation-error"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("nombre")));

        // Respuesta paginada valida con totalValorActivoVisual y totalValorActivoFormateado
        Egreso egreso = sampleActiveEgreso(1002L, new BigDecimal("1500.50"));
        when(egresoService.listarEgresos(any())).thenReturn(new EgresoPageResult(
                List.of(egreso), 0, 20, 1L, 1, new BigDecimal("1500.50")));

        mockMvc.perform(get("/api/v1/egresos")
                        .param("estado", "ACTIVO")
                        .param("sort", "fecha,desc")
                        .with(user(ADMIN_PRINCIPAL)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.totalValorActivoVisual").value(1501))
                .andExpect(jsonPath("$.totalValorActivoFormateado").value("$ 1.501"))
                .andExpect(jsonPath("$.content[0].valorVisual").value(1501))
                .andExpect(jsonPath("$.content[0].valorFormateado").value("$ 1.501"));

        // GET /{numero}: numero=0 -> 400, numero=abc -> 400, inexistente -> 404, anulado -> 200 con bloque anulacion
        when(egresoService.obtenerPorNumero(0L))
                .thenThrow(new ValidationDomainException("numero", "El número de egreso debe ser mayor que cero."));
        when(egresoService.obtenerPorNumero(9999L))
                .thenThrow(new ResourceNotFoundException("No existe un egreso registrado con el número 9999."));
        when(egresoService.obtenerPorNumero(1005L))
                .thenReturn(sampleAnnulledEgreso(1005L));

        mockMvc.perform(get("/api/v1/egresos/0").with(user(ADMIN_PRINCIPAL)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/validation-error"));

        mockMvc.perform(get("/api/v1/egresos/abc").with(user(ADMIN_PRINCIPAL)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/validation-error"));

        mockMvc.perform(get("/api/v1/egresos/9999").with(user(ADMIN_PRINCIPAL)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/resource-not-found"));

        mockMvc.perform(get("/api/v1/egresos/1005").with(user(ADMIN_PRINCIPAL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ANULADO"))
                .andExpect(jsonPath("$.anulacion.anuladoPor.codigo").value("001"))
                .andExpect(jsonPath("$.anulacion.anuladoEn", endsWith("-05:00")))
                .andExpect(jsonPath("$.anulacion.motivo").value("Error en el beneficiario registrado"));
    }

    @Test
    void postAnularShouldHandle400404409AndPessimisticLockTimeoutWithoutLeakingSql() throws Exception {
        Cookie xsrf = fetchXsrfCookie();

        // 400: motivo < 5 chars y vacio
        mockMvc.perform(post("/api/v1/egresos/1002/anular")
                        .with(user(ADMIN_PRINCIPAL))
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"1234\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/validation-error"));

        mockMvc.perform(post("/api/v1/egresos/1002/anular")
                        .with(user(ADMIN_PRINCIPAL))
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"     \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/validation-error"));

        // 404 inexistente
        doThrow(new ResourceNotFoundException("No existe un egreso registrado con el número 9999."))
                .when(egresoService).anularEgreso(any());

        mockMvc.perform(post("/api/v1/egresos/9999/anular")
                        .with(user(ADMIN_PRINCIPAL))
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Motivo valido inexistente\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/resource-not-found"));

        // 409 ya anulado
        doThrow(new BusinessConflictException("El egreso #1002 ya se encuentra en estado ANULADO."))
                .when(egresoService).anularEgreso(any());

        mockMvc.perform(post("/api/v1/egresos/1002/anular")
                        .with(user(ADMIN_PRINCIPAL))
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Intento sobre egreso anulado\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/business-conflict"));

        // 409 CannotAcquireLockException (SQLSTATE 55P03) -> sin SQL ni stack trace
        doThrow(new CannotAcquireLockException(
                "ERROR: canceling statement due to lock timeout; SQL [SELECT * FROM caja_menor FOR UPDATE] 55P03"))
                .when(egresoService).anularEgreso(any());

        MvcResult lockResult = mockMvc.perform(post("/api/v1/egresos/1002/anular")
                        .with(user(ADMIN_PRINCIPAL))
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Anulacion durante bloqueo concurrente\"}"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/business-conflict"))
                .andExpect(jsonPath("$.status").value(409))
                .andReturn();

        String lockBody = lockResult.getResponse().getContentAsString();
        assertThat(lockBody)
                .doesNotContain("SELECT")
                .doesNotContain("FOR UPDATE")
                .doesNotContain("55P03")
                .doesNotContain("caja_menor");
    }

    private Cookie fetchXsrfCookie() throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isNoContent())
                .andReturn();
        List<String> setCookies = csrfResult.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        String tokenValue = setCookies.stream()
                .filter(header -> header.startsWith("XSRF-TOKEN="))
                .map(header -> {
                    int end = header.indexOf(';');
                    return header.substring("XSRF-TOKEN=".length(), end >= 0 ? end : header.length());
                })
                .filter(value -> !value.isBlank())
                .reduce((first, second) -> second)
                .orElseThrow(() -> new AssertionError("No se encontro cookie XSRF-TOKEN en la respuesta"));
        return new Cookie("XSRF-TOKEN", tokenValue);
    }

    private static Egreso sampleActiveEgreso(long numero, BigDecimal valor) {
        return new Egreso(
                15L,
                numero,
                "PAPELERIA CENTRAL S.A.S.",
                valor,
                "COMPRA DE RESMAS DE PAPEL",
                SAMPLE_TIME,
                "MIL QUINIENTOS UN PESOS M/L",
                EstadoEgreso.ACTIVO,
                SELLER_SUMMARY,
                SAMPLE_TIME,
                null);
    }

    private static Egreso sampleAnnulledEgreso(long numero) {
        return new Egreso(
                15L,
                numero,
                "PAPELERIA CENTRAL S.A.S.",
                new BigDecimal("45000.00"),
                "COMPRA DE RESMAS DE PAPEL",
                SAMPLE_TIME,
                "CUARENTA Y CINCO MIL PESOS M/L",
                EstadoEgreso.ANULADO,
                SELLER_SUMMARY,
                SAMPLE_TIME,
                new AnulacionInfo(
                        ADMIN_SUMMARY,
                        SAMPLE_TIME.plusMinutes(30),
                        "Error en el beneficiario registrado"));
    }

    @TestConfiguration
    static class FixedClockTestConfig {

        @Bean
        Clock fixedClock() {
            return Clock.fixed(FIXED_NOW, TimeConfig.BOGOTA_ZONE);
        }
    }
}
