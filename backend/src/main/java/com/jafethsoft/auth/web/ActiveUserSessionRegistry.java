package com.jafethsoft.auth.web;

import jakarta.servlet.http.HttpSession;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.event.EventListener;
import org.springframework.security.web.session.HttpSessionDestroyedEvent;
import org.springframework.security.web.session.HttpSessionIdChangedEvent;
import org.springframework.stereotype.Component;

/**
 * Registro en memoria de sesiones HTTP activas por {@code userId} para soportar
 * revocacion inmediata de sesiones previas tras cambio de contraseña (DEC-IMPL-14)
 * y limpieza automatica ante eventos del ciclo de vida del contenedor Servlet.
 */
@Component
public class ActiveUserSessionRegistry {

    private final ConcurrentHashMap<Long, ConcurrentHashMap<String, HttpSession>> sessionsByUserId =
            new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> userIdBySessionId = new ConcurrentHashMap<>();
    private final Set<String> revokedSessionIds = ConcurrentHashMap.newKeySet();

    public void registerSession(Long userId, HttpSession session) {
        Objects.requireNonNull(userId, "userId no puede ser nulo");
        Objects.requireNonNull(session, "session no puede ser nula");
        String sessionId = session.getId();
        revokedSessionIds.remove(sessionId);

        Long previousUserId = userIdBySessionId.put(sessionId, userId);
        if (previousUserId != null && !previousUserId.equals(userId)) {
            ConcurrentHashMap<String, HttpSession> previousSessions = sessionsByUserId.get(previousUserId);
            if (previousSessions != null) {
                previousSessions.remove(sessionId);
                if (previousSessions.isEmpty()) {
                    sessionsByUserId.remove(previousUserId, previousSessions);
                }
            }
        }

        sessionsByUserId
                .computeIfAbsent(userId, ignored -> new ConcurrentHashMap<>())
                .put(sessionId, session);
    }

    public void onSessionIdChanged(Long userId, String oldSessionId, HttpSession session) {
        Objects.requireNonNull(userId, "userId no puede ser nulo");
        Objects.requireNonNull(session, "session no puede ser nula");
        if (oldSessionId != null && !oldSessionId.equals(session.getId())) {
            unregisterSession(oldSessionId);
        }
        registerSession(userId, session);
    }

    public void unregisterSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }
        Long userId = userIdBySessionId.remove(sessionId);
        if (userId != null) {
            ConcurrentHashMap<String, HttpSession> userSessions = sessionsByUserId.get(userId);
            if (userSessions != null) {
                userSessions.remove(sessionId);
                if (userSessions.isEmpty()) {
                    sessionsByUserId.remove(userId, userSessions);
                }
            }
        }
        revokedSessionIds.remove(sessionId);
    }

    public int revokeOtherSessions(Long userId, String currentSessionId) {
        return revokeSessionsInternal(userId, currentSessionId);
    }

    public int revokeAllSessions(Long userId) {
        return revokeSessionsInternal(userId, null);
    }

    public boolean isRevoked(String sessionId) {
        return sessionId != null && revokedSessionIds.contains(sessionId);
    }

    public int activeSessionCount(Long userId) {
        if (userId == null) {
            return 0;
        }
        ConcurrentHashMap<String, HttpSession> userSessions = sessionsByUserId.get(userId);
        return userSessions != null ? userSessions.size() : 0;
    }

    public int getActiveSessionCount(Long userId) {
        return activeSessionCount(userId);
    }

    private int revokeSessionsInternal(Long userId, String excludedSessionId) {
        Objects.requireNonNull(userId, "userId no puede ser nulo");
        ConcurrentHashMap<String, HttpSession> userSessions = sessionsByUserId.get(userId);
        if (userSessions == null || userSessions.isEmpty()) {
            return 0;
        }

        int revokedCount = 0;
        for (Map.Entry<String, HttpSession> entry : userSessions.entrySet()) {
            String sessionId = entry.getKey();
            if (excludedSessionId != null && sessionId.equals(excludedSessionId)) {
                continue;
            }
            HttpSession otherSession = entry.getValue();
            revokedSessionIds.add(sessionId);
            userSessions.remove(sessionId, otherSession);
            userIdBySessionId.remove(sessionId);
            try {
                otherSession.invalidate();
            } catch (IllegalStateException ignored) {
                // La sesion ya estaba invalidada por el contenedor; limpiar entrada para evitar huerfanos (QA-E3-06)
                revokedSessionIds.remove(sessionId);
            }
            revokedCount++;
        }
        if (userSessions.isEmpty()) {
            sessionsByUserId.remove(userId, userSessions);
        }
        return revokedCount;
    }

    @EventListener
    public void handleSessionDestroyed(HttpSessionDestroyedEvent event) {
        unregisterSession(event.getId());
    }

    @EventListener
    public void handleSessionIdChanged(HttpSessionIdChangedEvent event) {
        String oldId = event.getOldSessionId();
        String newId = event.getNewSessionId();
        if (oldId == null || newId == null || oldId.equals(newId)) {
            return;
        }
        Long userId = userIdBySessionId.remove(oldId);
        if (userId != null) {
            ConcurrentHashMap<String, HttpSession> userSessions = sessionsByUserId.get(userId);
            if (userSessions != null) {
                HttpSession moved = userSessions.remove(oldId);
                if (moved != null) {
                    userSessions.put(newId, moved);
                    userIdBySessionId.put(newId, userId);
                }
            }
        }
    }
}
