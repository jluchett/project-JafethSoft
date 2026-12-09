package com.jafethsoft.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jafethsoft.auth.application.AuthService;
import com.jafethsoft.auth.application.JafethUserPrincipal;
import com.jafethsoft.auth.application.LoginRateLimitService;
import com.jafethsoft.auth.application.SecurityAuditLogger;
import com.jafethsoft.auth.config.SecurityConfig;
import com.jafethsoft.auth.domain.AuthUserAccount;
import com.jafethsoft.auth.domain.RoleInfo;
import com.jafethsoft.auth.domain.UserAccountPort;
import com.jafethsoft.auth.domain.UserAccountStatus;
import com.jafethsoft.auth.domain.exception.InvalidCredentialsException;
import com.jafethsoft.auth.web.filter.MustChangePasswordGuardFilter;
import com.jafethsoft.shared.config.TimeConfig;
import com.jafethsoft.shared.web.CorrelationIdFilter;
import com.jafethsoft.shared.web.GlobalExceptionHandler;
import com.jafethsoft.shared.web.ProblemDetailFactory;
import jakarta.servlet.http.Cookie;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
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
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Pruebas de capa web ({@code @WebMvcTest} con {@code spring-boot-starter-security-test})
 * para {@link AuthController}, cadena de seguridad {@link SecurityConfig}, CSRF SPA,
 * rate limiting 429, guardia {@code must_change_password} y {@code TC-SEC-07}
 * ({@code @PreAuthorize} + {@link GlobalExceptionHandler} -> {@code 403}/{@code 401} RFC 9457, nunca {@code 500}).
 */
@WebMvcTest(
        controllers = {
                AuthController.class,
                AuthControllerWebMvcTest.TestAdminProtectedController.class
        },
        useDefaultFilters = false)
@Import({
        AuthController.class,
        AuthControllerWebMvcTest.TestAdminProtectedController.class,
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
        AuthControllerWebMvcTest.FixedClockTestConfig.class
})
class AuthControllerWebMvcTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-04T15:00:00Z");
    private static final RoleInfo ADMIN_ROLE = new RoleInfo(1L, "01", "ADMINISTRADOR", "ROLE_ADMIN");
    private static final RoleInfo SELLER_ROLE = new RoleInfo(3L, "03", "VENDEDOR", "ROLE_SELLER");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private LoginRateLimitService loginRateLimitService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private UserAccountPort userAccountPort;

    @BeforeEach
    void setUp() {
        loginRateLimitService.clear();
    }

    @Test
    void shouldEmitXsrfCookieOnGetCsrfWithNoStoreHeader() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, org.hamcrest.Matchers.containsString("no-store")))
                .andReturn();

        Cookie xsrfCookie = result.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrfCookie).isNotNull();
        assertThat(xsrfCookie.getValue()).isNotBlank();
        assertThat(xsrfCookie.getPath()).isEqualTo("/");
        assertThat(xsrfCookie.isHttpOnly()).isFalse();
        assertThat(xsrfCookie.getAttribute("SameSite")).isEqualTo("Lax");
    }

    @Test
    void shouldRejectPostLoginWithoutCsrfTokenWith403ProblemDetail() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(CorrelationIdFilter.CORRELATION_ID_HEADER, "req-csrf-missing-001")
                        .content("{\"codigo\":\"001\",\"password\":\"ClaveSegura2026!\"}"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string(CorrelationIdFilter.CORRELATION_ID_HEADER, "req-csrf-missing-001"))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/access-denied"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.correlationId").value("req-csrf-missing-001"))
                .andExpect(jsonPath("$.timestamp", endsWith("-05:00")));
    }

    @Test
    void shouldReturn400ValidationProblemDetailOnInvalidLoginPayloadWithValidCsrf() throws Exception {
        Cookie xsrfCookie = fetchXsrfCookie();

        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"   \",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/validation-error"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors[*].field", hasItem("codigo")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("password")));
    }

    @Test
    void shouldLoginRotateCsrfSetSessionCreatedAtAndReturnAuthUserResponseWithoutHash() throws Exception {
        Cookie initialXsrf = fetchXsrfCookie();
        JafethUserPrincipal principal = new JafethUserPrincipal(
                1L, "001", "ADMINISTRADOR PRINCIPAL", ADMIN_ROLE, true, true);
        when(authService.authenticate(eq("001"), eq("ClaveSegura2026!"), anyString()))
                .thenReturn(principal);

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(initialXsrf)
                        .header("X-XSRF-TOKEN", initialXsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"001\",\"password\":\"ClaveSegura2026!\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.codigo").value("001"))
                .andExpect(jsonPath("$.nombre").value("ADMINISTRADOR PRINCIPAL"))
                .andExpect(jsonPath("$.rol.codigo").value("01"))
                .andExpect(jsonPath("$.rol.authority").value("ROLE_ADMIN"))
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        Cookie rotatedXsrf = extractXsrfCookie(loginResult);
        assertThat(rotatedXsrf.getValue()).isNotEqualTo(initialXsrf.getValue());
        assertThat(loginResult.getRequest().getSession(false)).isNotNull();
        assertThat(loginResult.getRequest().getSession(false)
                .getAttribute(HttpSessionManager.SESSION_CREATED_AT_ATTR))
                .isInstanceOf(Instant.class);
    }

    @Test
    void shouldReturn401AuthenticationFailedOnInvalidCredentials() throws Exception {
        Cookie xsrfCookie = fetchXsrfCookie();
        when(authService.authenticate(eq("001"), eq("Incorrecta2026!"), anyString()))
                .thenThrow(new InvalidCredentialsException());

        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"001\",\"password\":\"Incorrecta2026!\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/authentication-failed"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.timestamp", endsWith("-05:00")));
    }

    @Test
    void shouldReturn429WithRetryAfterWhenLoginRateLimitExceeded() throws Exception {
        Cookie xsrfCookie = fetchXsrfCookie();
        when(authService.authenticate(anyString(), anyString(), anyString()))
                .thenThrow(new InvalidCredentialsException());

        for (int i = 0; i < 20; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .with(req -> {
                                req.setRemoteAddr("10.99.99.99");
                                return req;
                            })
                            .cookie(xsrfCookie)
                            .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"codigo\":\"001\",\"password\":\"Incorrecta2026!\"}"))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(req -> {
                            req.setRemoteAddr("10.99.99.99");
                            return req;
                        })
                        .header(CorrelationIdFilter.CORRELATION_ID_HEADER, "req-ratelimit-001")
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"001\",\"password\":\"Incorrecta2026!\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(header().string(CorrelationIdFilter.CORRELATION_ID_HEADER, "req-ratelimit-001"))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/rate-limit-exceeded"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.correlationId").value("req-ratelimit-001"));
    }

    @Test
    void shouldServeMeChangePasswordAndLogoutPreservingSessionCreatedAtAndRotatingTokens() throws Exception {
        Cookie xsrfCookie = fetchXsrfCookie();
        JafethUserPrincipal adminPrincipal = new JafethUserPrincipal(
                1L, "001", "ADMINISTRADOR PRINCIPAL", ADMIN_ROLE, true, true);
        AuthUserAccount freshAccount = new AuthUserAccount(
                1L, "001", "ADMINISTRADOR PRINCIPAL", "{argon2}$argon2id$hash",
                ADMIN_ROLE, true, true, (short) 0, null, null);

        when(userAccountPort.findAccountStatusById(1L))
                .thenReturn(Optional.of(new UserAccountStatus(1L, true, true)));
        when(authService.getCurrentUser(1L)).thenReturn(freshAccount);
        when(authService.changePassword(eq(1L), eq("ClaveActual2026!"), eq("ClaveNuevaSegura2026!"), anyString()))
                .thenReturn(adminPrincipal.withMustChangePassword(false));

        MockHttpSession session = new MockHttpSession();
        Instant initialCreatedAt = Instant.parse("2026-12-04T13:00:00Z");
        session.setAttribute(HttpSessionManager.SESSION_CREATED_AT_ATTR, initialCreatedAt);
        session.setAttribute(HttpSessionManager.SESSION_LAST_ACCESSED_AT_ATTR, Instant.parse("2026-12-04T14:55:00Z"));
        String originalSessionId = session.getId();

        // /me permitido incluso con mustChangePassword=true
        mockMvc.perform(get("/api/v1/auth/me")
                        .session(session)
                        .with(user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("001"))
                .andExpect(jsonPath("$.mustChangePassword").value(true));

        // Ruta operativa bloqueada con 403 password-change-required cuando mustChangePassword=true
        mockMvc.perform(get("/api/v1/_test/admin-only")
                        .session(session)
                        .with(user(adminPrincipal)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(
                        "https://jafethsoft.local/problems/" + MustChangePasswordGuardFilter.PASSWORD_CHANGE_REQUIRED_SLUG))
                .andExpect(jsonPath("$.status").value(403));

        // /change-password rota JSESSIONID y XSRF-TOKEN conservando JAFETH_SESSION_CREATED_AT
        MvcResult changeResult = mockMvc.perform(post("/api/v1/auth/change-password")
                        .session(session)
                        .with(user(adminPrincipal))
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"ClaveActual2026!\",\"newPassword\":\"ClaveNuevaSegura2026!\"}"))
                .andExpect(status().isNoContent())
                .andReturn();

        assertThat(session.getId()).isNotEqualTo(originalSessionId);
        assertThat(session.getAttribute(HttpSessionManager.SESSION_CREATED_AT_ATTR)).isEqualTo(initialCreatedAt);
        Cookie rotatedXsrf = extractXsrfCookie(changeResult);
        assertThat(rotatedXsrf.getValue()).isNotEqualTo(xsrfCookie.getValue());

        // /logout expira JSESSIONID (Max-Age=0) y limpia XSRF-TOKEN
        MvcResult logoutResult = mockMvc.perform(post("/api/v1/auth/logout")
                        .session(session)
                        .with(user(adminPrincipal.withMustChangePassword(false)))
                        .cookie(rotatedXsrf)
                        .header("X-XSRF-TOKEN", rotatedXsrf.getValue()))
                .andExpect(status().isNoContent())
                .andReturn();

        List<String> logoutCookies = logoutResult.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        assertThat(logoutCookies)
                .anySatisfy(c -> assertThat(c).startsWith("JSESSIONID=").contains("Max-Age=0").contains("HttpOnly"))
                .anySatisfy(c -> assertThat(c).startsWith("XSRF-TOKEN=").contains("Max-Age=0"));
    }

    @Test
    void tcSec07ShouldReturn401And403Rfc9457WithCorrelationIdOnPreAuthorizeAndNever500() throws Exception {
        // 1) Anonimo -> 401 RFC 9457 (nunca 500 ni 302 ni WWW-Authenticate)
        mockMvc.perform(get("/api/v1/_test/admin-only")
                        .header(CorrelationIdFilter.CORRELATION_ID_HEADER, "tc-sec-07-anon"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE))
                .andExpect(header().string(CorrelationIdFilter.CORRELATION_ID_HEADER, "tc-sec-07-anon"))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/authentication-failed"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.correlationId").value("tc-sec-07-anon"));

        // 2) Vendedor autenticado invocando endpoint @PreAuthorize("hasRole('ADMIN')") -> 403 RFC 9457 (nunca 500)
        JafethUserPrincipal sellerPrincipal = new JafethUserPrincipal(
                3L, "003", "VENDEDOR DEMO", SELLER_ROLE, true, false);
        when(userAccountPort.findAccountStatusById(3L))
                .thenReturn(Optional.of(new UserAccountStatus(3L, true, false)));

        mockMvc.perform(get("/api/v1/_test/admin-only")
                        .header(CorrelationIdFilter.CORRELATION_ID_HEADER, "tc-sec-07-seller")
                        .with(user(sellerPrincipal)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string(CorrelationIdFilter.CORRELATION_ID_HEADER, "tc-sec-07-seller"))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/access-denied"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.correlationId").value("tc-sec-07-seller"))
                .andExpect(jsonPath("$.timestamp", endsWith("-05:00")));

        // 3) Admin autenticado -> 200 OK
        JafethUserPrincipal adminPrincipal = new JafethUserPrincipal(
                1L, "001", "ADMINISTRADOR PRINCIPAL", ADMIN_ROLE, true, false);
        when(userAccountPort.findAccountStatusById(1L))
                .thenReturn(Optional.of(new UserAccountStatus(1L, true, false)));

        mockMvc.perform(get("/api/v1/_test/admin-only")
                        .with(user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(content().string("admin-ok"));
    }

    @Test
    void secE305ShouldEnforceRateLimitAndGuardsOnPercentEncodedUrls() throws Exception {
        Cookie xsrfCookie = fetchXsrfCookie();
        when(authService.authenticate(anyString(), anyString(), anyString()))
                .thenThrow(new InvalidCredentialsException());

        // 1) 20 intentos en /api/v1/auth/login + intento 21 en /api/v1/auth/%6cogin -> 429 (sin bypass)
        for (int i = 0; i < 20; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .with(req -> {
                                req.setRemoteAddr("10.88.88.88");
                                return req;
                            })
                            .cookie(xsrfCookie)
                            .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"codigo\":\"001\",\"password\":\"Incorrecta2026!\"}"))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post(URI.create("/api/v1/auth/%6cogin"))
                        .with(req -> {
                            req.setRemoteAddr("10.88.88.88");
                            return req;
                        })
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"001\",\"password\":\"Incorrecta2026!\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/rate-limit-exceeded"))
                .andExpect(jsonPath("$.status").value(429));

        // 2) GET /%61pi/v1/_test/admin-only con mustChangePassword=true -> 403 password-change-required
        JafethUserPrincipal mustChangeAdmin = new JafethUserPrincipal(
                1L, "001", "ADMIN", ADMIN_ROLE, true, true);
        when(userAccountPort.findAccountStatusById(1L))
                .thenReturn(Optional.of(new UserAccountStatus(1L, true, true)));

        mockMvc.perform(get(URI.create("/%61pi/v1/_test/admin-only"))
                        .with(user(mustChangeAdmin)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(
                        "https://jafethsoft.local/problems/" + MustChangePasswordGuardFilter.PASSWORD_CHANGE_REQUIRED_SLUG))
                .andExpect(jsonPath("$.status").value(403));

        // 3) GET /%61pi/v1/_test/admin-only con usuario desactivado (activo=false) -> 401 e invalida sesion
        MockHttpSession inactiveSession = new MockHttpSession();
        when(userAccountPort.findAccountStatusById(1L))
                .thenReturn(Optional.of(new UserAccountStatus(1L, false, false)));

        mockMvc.perform(get(URI.create("/%61pi/v1/_test/admin-only"))
                        .session(inactiveSession)
                        .with(user(mustChangeAdmin)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://jafethsoft.local/problems/authentication-failed"))
                .andExpect(jsonPath("$.status").value(401));
        assertThat(inactiveSession.isInvalid()).isTrue();
    }

    private Cookie fetchXsrfCookie() throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isNoContent())
                .andReturn();
        return extractXsrfCookie(csrfResult);
    }

    private Cookie extractXsrfCookie(MvcResult result) {
        List<String> setCookies = result.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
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

    @TestConfiguration
    static class FixedClockTestConfig {

        @Bean
        Clock fixedClock() {
            return Clock.fixed(FIXED_NOW, TimeConfig.BOGOTA_ZONE);
        }
    }

    @RestController
    @RequestMapping("/api/v1/_test")
    static class TestAdminProtectedController {

        @GetMapping("/admin-only")
        @PreAuthorize("hasRole('ADMIN')")
        public String adminOnly() {
            return "admin-ok";
        }
    }
}
