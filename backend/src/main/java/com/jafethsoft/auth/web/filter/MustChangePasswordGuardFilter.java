package com.jafethsoft.auth.web.filter;

import com.jafethsoft.auth.application.JafethUserPrincipal;
import com.jafethsoft.auth.domain.UserAccountPort;
import com.jafethsoft.auth.domain.UserAccountStatus;
import com.jafethsoft.auth.web.ActiveUserSessionRegistry;
import com.jafethsoft.auth.web.HttpSessionManager;
import com.jafethsoft.auth.web.ProblemDetailResponseWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Objects;
import java.util.Optional;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Guardia por peticion autenticada (ADR-010, DEC-IMPL-14, SEC-E3-05):
 * <ol>
 *   <li>Revalida {@code activo} directamente en PostgreSQL para toda peticion autenticada con
 *       {@link JafethUserPrincipal}, invalidando sesion y respondiendo {@code 401} si fue desactivado.</li>
 *   <li>Evalua el alcance {@code /api/v1/**} y la allowlist exacta por metodo HTTP usando
 *       {@link PathPatternRequestMatcher} (mitigacion CWE-436 contra bypass por percent-encoding),
 *       bloqueando con {@code 403 password-change-required} cuando {@code must_change_password = true}.</li>
 * </ol>
 */
public class MustChangePasswordGuardFilter extends OncePerRequestFilter {

    public static final String PASSWORD_CHANGE_REQUIRED_SLUG = "password-change-required";

    private static final RequestMatcher HEALTH_MATCHER =
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/actuator/health");

    private static final RequestMatcher PUBLIC_AUTH_RECOVERY_MATCHER = new OrRequestMatcher(
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/api/v1/auth/csrf"),
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/auth/login"));

    private static final RequestMatcher API_V1_MATCHER =
            PathPatternRequestMatcher.withDefaults().matcher("/api/v1/**");

    private static final RequestMatcher ALLOWLIST_MATCHER = new OrRequestMatcher(
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/api/v1/auth/me"),
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/auth/logout"),
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/auth/change-password"),
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/api/v1/auth/csrf"),
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/auth/login"));

    private final UserAccountPort userAccountPort;
    private final HttpSessionManager httpSessionManager;
    private final ActiveUserSessionRegistry activeUserSessionRegistry;
    private final ProblemDetailResponseWriter problemDetailResponseWriter;

    public MustChangePasswordGuardFilter(
            UserAccountPort userAccountPort,
            HttpSessionManager httpSessionManager,
            ActiveUserSessionRegistry activeUserSessionRegistry,
            ProblemDetailResponseWriter problemDetailResponseWriter) {
        this.userAccountPort = Objects.requireNonNull(userAccountPort, "userAccountPort no puede ser nulo");
        this.httpSessionManager = Objects.requireNonNull(
                httpSessionManager, "httpSessionManager no puede ser nulo");
        this.activeUserSessionRegistry = Objects.requireNonNull(
                activeUserSessionRegistry, "activeUserSessionRegistry no puede ser nulo");
        this.problemDetailResponseWriter = Objects.requireNonNull(
                problemDetailResponseWriter, "problemDetailResponseWriter no puede ser nulo");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        if (HEALTH_MATCHER.matches(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication != null
                && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof JafethUserPrincipal principal) {

            Optional<UserAccountStatus> statusOpt = userAccountPort.findAccountStatusById(principal.getId());
            if (statusOpt.isEmpty() || !statusOpt.get().activo()) {
                httpSessionManager.invalidateSessionAndExpireCookie(request, response);
                activeUserSessionRegistry.revokeAllSessions(principal.getId());
                if (PUBLIC_AUTH_RECOVERY_MATCHER.matches(request)) {
                    filterChain.doFilter(request, response);
                    return;
                }
                problemDetailResponseWriter.write(
                        request,
                        response,
                        HttpStatus.UNAUTHORIZED,
                        "authentication-failed",
                        "Sesión inválida",
                        "La cuenta no se encuentra activa. Inicie sesión nuevamente.");
                return;
            }

            if (statusOpt.get().mustChangePassword()
                    && API_V1_MATCHER.matches(request)
                    && !ALLOWLIST_MATCHER.matches(request)) {
                problemDetailResponseWriter.write(
                        request,
                        response,
                        HttpStatus.FORBIDDEN,
                        PASSWORD_CHANGE_REQUIRED_SLUG,
                        "Cambio de contraseña obligatorio",
                        "Debe cambiar su contraseña antes de acceder a este recurso.");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}
