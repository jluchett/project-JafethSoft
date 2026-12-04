package com.jafethsoft.auth.web;

import com.jafethsoft.auth.application.JafethUserPrincipal;
import com.jafethsoft.auth.application.SecurityAuditLogger;
import com.jafethsoft.auth.config.AuthProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Component;

/**
 * Orquestador de sesion HTTP y cookies de seguridad ({@code JSESSIONID} y {@code XSRF-TOKEN})
 * conforme a {@code ADR-010} y {@code DEC-IMPL-14}: rotacion {@code changeSessionId()},
 * preservacion del instante absoluto {@code JAFETH_SESSION_CREATED_AT} (tope {@code 8h})
 * y revocacion de otras sesiones activas al cambiar contraseña.
 */
@Component
public class HttpSessionManager {

    public static final String SESSION_CREATED_AT_ATTR = "JAFETH_SESSION_CREATED_AT";
    public static final String SESSION_LAST_ACCESSED_AT_ATTR = "JAFETH_SESSION_LAST_ACCESSED_AT";
    public static final String SESSION_COOKIE_NAME = "JSESSIONID";

    private final CsrfTokenRepository csrfTokenRepository;
    private final SecurityContextRepository securityContextRepository;
    private final ActiveUserSessionRegistry activeUserSessionRegistry;
    private final SecurityAuditLogger securityAuditLogger;
    private final AuthProperties authProperties;
    private final Clock clock;
    private final ChangeSessionIdAuthenticationStrategy sessionFixationStrategy;
    private final SecurityContextLogoutHandler logoutHandler;

    public HttpSessionManager(
            CsrfTokenRepository csrfTokenRepository,
            SecurityContextRepository securityContextRepository,
            ActiveUserSessionRegistry activeUserSessionRegistry,
            SecurityAuditLogger securityAuditLogger,
            AuthProperties authProperties,
            Clock clock) {
        this.csrfTokenRepository = Objects.requireNonNull(
                csrfTokenRepository, "csrfTokenRepository no puede ser nulo");
        this.securityContextRepository = Objects.requireNonNull(
                securityContextRepository, "securityContextRepository no puede ser nulo");
        this.activeUserSessionRegistry = Objects.requireNonNull(
                activeUserSessionRegistry, "activeUserSessionRegistry no puede ser nulo");
        this.securityAuditLogger = Objects.requireNonNull(
                securityAuditLogger, "securityAuditLogger no puede ser nulo");
        this.authProperties = Objects.requireNonNull(authProperties, "authProperties no puede ser nulo");
        this.clock = Objects.requireNonNull(clock, "clock no puede ser nulo");
        this.sessionFixationStrategy = new ChangeSessionIdAuthenticationStrategy();
        this.logoutHandler = new SecurityContextLogoutHandler();
        this.logoutHandler.setInvalidateHttpSession(true);
        this.logoutHandler.setClearAuthentication(true);
    }

    public void onLoginSuccess(
            JafethUserPrincipal principal,
            HttpServletRequest request,
            HttpServletResponse response) {
        Objects.requireNonNull(principal, "principal no puede ser nulo");
        HttpSession existing = request.getSession(true);
        String oldSessionId = existing.getId();

        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                principal, null, principal.getAuthorities());

        sessionFixationStrategy.onAuthentication(authentication, request, response);
        HttpSession activeSession = request.getSession(true);
        Instant now = clock.instant();
        activeSession.setAttribute(SESSION_CREATED_AT_ATTR, now);
        activeSession.setAttribute(SESSION_LAST_ACCESSED_AT_ATTR, now);

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        activeUserSessionRegistry.onSessionIdChanged(principal.getId(), oldSessionId, activeSession);
        rotateCsrfToken(request, response);
    }

    public void onPasswordChanged(
            JafethUserPrincipal refreshedPrincipal,
            HttpServletRequest request,
            HttpServletResponse response) {
        Objects.requireNonNull(refreshedPrincipal, "refreshedPrincipal no puede ser nulo");

        HttpSession existingSession = request.getSession(false);
        String oldSessionId = existingSession != null ? existingSession.getId() : null;
        Instant now = clock.instant();
        Instant originalCreatedAt = (existingSession != null
                && existingSession.getAttribute(SESSION_CREATED_AT_ATTR) instanceof Instant preserved)
                ? preserved
                : now;

        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                refreshedPrincipal, null, refreshedPrincipal.getAuthorities());

        if (existingSession != null) {
            sessionFixationStrategy.onAuthentication(authentication, request, response);
            HttpSession afterStrategy = request.getSession(false);
            if (afterStrategy != null && afterStrategy.getId().equals(oldSessionId)) {
                request.changeSessionId();
            }
        }
        HttpSession activeSession = request.getSession(true);
        activeSession.setAttribute(SESSION_CREATED_AT_ATTR, originalCreatedAt);
        activeSession.setAttribute(SESSION_LAST_ACCESSED_AT_ATTR, now);

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        activeUserSessionRegistry.onSessionIdChanged(refreshedPrincipal.getId(), oldSessionId, activeSession);
        activeUserSessionRegistry.revokeOtherSessions(refreshedPrincipal.getId(), activeSession.getId());
        rotateCsrfToken(request, response);
    }

    public void onLogout(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) {
        Long userId = null;
        String codigo = null;
        if (authentication != null && authentication.getPrincipal() instanceof JafethUserPrincipal principal) {
            userId = principal.getId();
            codigo = principal.getCodigo();
        }

        HttpSession session = request.getSession(false);
        if (session != null) {
            activeUserSessionRegistry.unregisterSession(session.getId());
        }

        logoutHandler.logout(request, response, authentication);
        expireSessionCookie(response);
        csrfTokenRepository.saveToken(null, request, response);

        securityAuditLogger.logLogout(userId, codigo, request.getRemoteAddr());
    }

    public void invalidateSessionAndExpireCookie(HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            activeUserSessionRegistry.unregisterSession(session.getId());
            try {
                session.invalidate();
            } catch (IllegalStateException ignored) {
                // La sesion ya estaba invalidada
            }
        }
        SecurityContextHolder.clearContext();
        expireSessionCookie(response);
    }

    private void rotateCsrfToken(HttpServletRequest request, HttpServletResponse response) {
        CsrfToken newToken = csrfTokenRepository.generateToken(request);
        csrfTokenRepository.saveToken(newToken, request, response);
        request.setAttribute(CsrfToken.class.getName(), newToken);
        request.setAttribute(newToken.getParameterName(), newToken);
    }

    private void expireSessionCookie(HttpServletResponse response) {
        AuthProperties.Cookie cookieConfig = authProperties.cookie();
        ResponseCookie expiredCookie = ResponseCookie.from(SESSION_COOKIE_NAME, "")
                .httpOnly(true)
                .secure(cookieConfig.secure())
                .path("/")
                .sameSite(cookieConfig.sameSite())
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, expiredCookie.toString());
    }
}
