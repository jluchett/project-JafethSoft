package com.jafethsoft.auth.web.filter;

import com.jafethsoft.auth.application.JafethUserPrincipal;
import com.jafethsoft.auth.config.AuthProperties;
import com.jafethsoft.auth.web.ActiveUserSessionRegistry;
import com.jafethsoft.auth.web.HttpSessionManager;
import com.jafethsoft.auth.web.ProblemDetailResponseWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Filtro de expiracion absoluta de sesion ({@code 8h} por defecto desde {@code JAFETH_SESSION_CREATED_AT})
 * y verificacion de revocacion explicita en {@link ActiveUserSessionRegistry} (ADR-010, DEC-IMPL-14).
 */
public class AbsoluteSessionExpirationFilter extends OncePerRequestFilter {

    private final ActiveUserSessionRegistry activeUserSessionRegistry;
    private final HttpSessionManager httpSessionManager;
    private final ProblemDetailResponseWriter problemDetailResponseWriter;
    private final Duration maxAbsoluteDuration;
    private final Clock clock;

    public AbsoluteSessionExpirationFilter(
            ActiveUserSessionRegistry activeUserSessionRegistry,
            HttpSessionManager httpSessionManager,
            ProblemDetailResponseWriter problemDetailResponseWriter,
            AuthProperties authProperties,
            Clock clock) {
        this.activeUserSessionRegistry = Objects.requireNonNull(
                activeUserSessionRegistry, "activeUserSessionRegistry no puede ser nulo");
        this.httpSessionManager = Objects.requireNonNull(
                httpSessionManager, "httpSessionManager no puede ser nulo");
        this.problemDetailResponseWriter = Objects.requireNonNull(
                problemDetailResponseWriter, "problemDetailResponseWriter no puede ser nulo");
        Objects.requireNonNull(authProperties, "authProperties no puede ser nulo");
        int hours = authProperties.session().maxAbsoluteHours();
        if (hours < 1) {
            throw new IllegalArgumentException("app.auth.session.max-absolute-hours debe ser >= 1");
        }
        this.maxAbsoluteDuration = Duration.ofHours(hours);
        this.clock = Objects.requireNonNull(clock, "clock no puede ser nulo");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof JafethUserPrincipal) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                if (activeUserSessionRegistry.isRevoked(session.getId())) {
                    httpSessionManager.invalidateSessionAndExpireCookie(request, response);
                    problemDetailResponseWriter.write(
                            request,
                            response,
                            HttpStatus.UNAUTHORIZED,
                            "authentication-failed",
                            "Sesión revocada",
                            "La sesión ya no es válida. Inicie sesión nuevamente.");
                    return;
                }

                Object createdAtObj = session.getAttribute(HttpSessionManager.SESSION_CREATED_AT_ATTR);
                if (createdAtObj instanceof Instant createdAt) {
                    Instant absoluteDeadline = createdAt.plus(maxAbsoluteDuration);
                    if (clock.instant().isAfter(absoluteDeadline)) {
                        httpSessionManager.invalidateSessionAndExpireCookie(request, response);
                        problemDetailResponseWriter.write(
                                request,
                                response,
                                HttpStatus.UNAUTHORIZED,
                                "authentication-failed",
                                "Sesión expirada",
                                "La sesión alcanzó el tiempo máximo permitido. Inicie sesión nuevamente.");
                        return;
                    }
                }
            }
        }

        filterChain.doFilter(request, response);
    }
}
