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
 * Filtro de expiracion de sesion basado en {@link Clock} (ADR-010, DEC-IMPL-14):
 * <ol>
 *   <li>Verifica revocacion explicita en {@link ActiveUserSessionRegistry}.</li>
 *   <li>Verifica expiracion absoluta ({@code 8h} por defecto desde {@code JAFETH_SESSION_CREATED_AT}).</li>
 *   <li>Verifica expiracion por inactividad ({@code 30m} por defecto desde {@code JAFETH_SESSION_LAST_ACCESSED_AT}).</li>
 *   <li>Refresca {@code JAFETH_SESSION_LAST_ACCESSED_AT} cuando la sesion continua vigente.</li>
 * </ol>
 */
public class AbsoluteSessionExpirationFilter extends OncePerRequestFilter {

    private final ActiveUserSessionRegistry activeUserSessionRegistry;
    private final HttpSessionManager httpSessionManager;
    private final ProblemDetailResponseWriter problemDetailResponseWriter;
    private final Duration maxAbsoluteDuration;
    private final Duration idleTimeout;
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
        Duration configuredIdleTimeout = authProperties.session().idleTimeout();
        if (configuredIdleTimeout == null || configuredIdleTimeout.isZero() || configuredIdleTimeout.isNegative()) {
            throw new IllegalArgumentException("app.auth.session.idle-timeout debe ser mayor que cero");
        }
        this.maxAbsoluteDuration = Duration.ofHours(hours);
        this.idleTimeout = configuredIdleTimeout;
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

                Instant now = clock.instant();

                Object createdAtObj = session.getAttribute(HttpSessionManager.SESSION_CREATED_AT_ATTR);
                if (createdAtObj instanceof Instant createdAt) {
                    Instant absoluteDeadline = createdAt.plus(maxAbsoluteDuration);
                    if (now.isAfter(absoluteDeadline)) {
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

                Object lastAccessedObj = session.getAttribute(HttpSessionManager.SESSION_LAST_ACCESSED_AT_ATTR);
                if (lastAccessedObj instanceof Instant lastAccessedAt) {
                    Instant idleDeadline = lastAccessedAt.plus(idleTimeout);
                    if (now.isAfter(idleDeadline)) {
                        httpSessionManager.invalidateSessionAndExpireCookie(request, response);
                        problemDetailResponseWriter.write(
                                request,
                                response,
                                HttpStatus.UNAUTHORIZED,
                                "authentication-failed",
                                "Sesión expirada",
                                "La sesión expiró por inactividad. Inicie sesión nuevamente.");
                        return;
                    }
                }

                session.setAttribute(HttpSessionManager.SESSION_LAST_ACCESSED_AT_ATTR, now);
            }
        }

        filterChain.doFilter(request, response);
    }
}
