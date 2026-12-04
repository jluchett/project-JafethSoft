package com.jafethsoft.auth.web.filter;

import com.jafethsoft.auth.application.LoginRateLimitService;
import com.jafethsoft.auth.application.SecurityAuditLogger;
import com.jafethsoft.auth.web.ProblemDetailResponseWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Objects;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Filtro de rate limiting por IP para {@code POST /api/v1/auth/login} (ADR-010, DEC-IMPL-14).
 * Usa {@link PathPatternRequestMatcher} para alinear la normalizacion de rutas con Spring Security
 * y Spring MVC (mitigacion CWE-436 / SEC-E3-05), extrae la IP exclusivamente desde
 * {@link HttpServletRequest#getRemoteAddr()} y responde {@code 429} RFC 9457 con {@code Retry-After}.
 */
public class LoginRateLimitFilter extends OncePerRequestFilter {

    private static final RequestMatcher LOGIN_MATCHER =
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/auth/login");

    private final LoginRateLimitService loginRateLimitService;
    private final SecurityAuditLogger securityAuditLogger;
    private final ProblemDetailResponseWriter problemDetailResponseWriter;

    public LoginRateLimitFilter(
            LoginRateLimitService loginRateLimitService,
            SecurityAuditLogger securityAuditLogger,
            ProblemDetailResponseWriter problemDetailResponseWriter) {
        this.loginRateLimitService = Objects.requireNonNull(
                loginRateLimitService, "loginRateLimitService no puede ser nulo");
        this.securityAuditLogger = Objects.requireNonNull(
                securityAuditLogger, "securityAuditLogger no puede ser nulo");
        this.problemDetailResponseWriter = Objects.requireNonNull(
                problemDetailResponseWriter, "problemDetailResponseWriter no puede ser nulo");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        if (LOGIN_MATCHER.matches(request)) {
            String remoteIp = request.getRemoteAddr();
            LoginRateLimitService.RateLimitDecision decision = loginRateLimitService.checkAndRecord(remoteIp);
            if (!decision.allowed()) {
                securityAuditLogger.logRateLimitExceeded(remoteIp, decision.retryAfterSeconds());
                problemDetailResponseWriter.writeRateLimited(
                        request,
                        response,
                        decision.retryAfterSeconds(),
                        "Demasiados intentos de autenticación. Intente nuevamente más tarde.");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}
