package com.jafethsoft.auth.web;

import jakarta.servlet.http.HttpSession;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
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
 * revocacion inmediata de sesiones previas tras cambio de contraseña o desactivacion
 * (DEC-IMPL-14, AUD-E3-02), con mutaciones atomicas por {@code userId} via
 * {@link ConcurrentHashMap#compute} e invalidacion fuera de los lambdas atomicos.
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
            sessionsByUserId.computeIfPresent(previousUserId, (uid, previousSessions) -> {
                previousSessions.remove(sessionId);
                return previousSessions.isEmpty() ? null : previousSessions;
            });
        }

        sessionsByUserId.compute(userId, (uid, userSessions) -> {
            ConcurrentHashMap<String, HttpSession> active =
                    userSessions != null ? userSessions : new ConcurrentHashMap<>();
            active.put(sessionId, session);
            return active;
        });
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
            sessionsByUserId.computeIfPresent(userId, (uid, userSessions) -> {
                userSessions.remove(sessionId);
                return userSessions.isEmpty() ? null : userSessions;
            });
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

    int getRevokedSessionCount() {
        return revokedSessionIds.size();
    }

    private int revokeSessionsInternal(Long userId, String excludedSessionId) {
        Objects.requireNonNull(userId, "userId no puede ser nulo");
        List<Map.Entry<String, HttpSession>> sessionsToInvalidate = new ArrayList<>();

        sessionsByUserId.computeIfPresent(userId, (uid, userSessions) -> {
            Iterator<Map.Entry<String, HttpSession>> iterator = userSessions.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<String, HttpSession> entry = iterator.next();
                String sessionId = entry.getKey();
                if (excludedSessionId != null && sessionId.equals(excludedSessionId)) {
                    continue;
                }
                revokedSessionIds.add(sessionId);
                userIdBySessionId.remove(sessionId, uid);
                sessionsToInvalidate.add(Map.entry(sessionId, entry.getValue()));
                iterator.remove();
            }
            return userSessions.isEmpty() ? null : userSessions;
        });

        // Invalidar sesiones fuera del lambda de compute(...) para evitar reentrancia/deadlocks
        // con HttpSessionDestroyedEvent -> unregisterSession (AUD-E3-02).
        for (Map.Entry<String, HttpSession> entry : sessionsToInvalidate) {
            String sessionId = entry.getKey();
            HttpSession otherSession = entry.getValue();
            try {
                otherSession.invalidate();
            } catch (IllegalStateException ignored) {
                // La sesion ya estaba invalidada por el contenedor
            } finally {
                revokedSessionIds.remove(sessionId);
            }
        }
        return sessionsToInvalidate.size();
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
            sessionsByUserId.computeIfPresent(userId, (uid, userSessions) -> {
                HttpSession moved = userSessions.remove(oldId);
                if (moved != null) {
                    userSessions.put(newId, moved);
                    userIdBySessionId.put(newId, uid);
                }
                return userSessions.isEmpty() ? null : userSessions;
            });
        }
    }
}
