package com.jafethsoft.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.http.HttpSession;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.web.session.HttpSessionDestroyedEvent;

/**
 * Pruebas unitarias de {@link ActiveUserSessionRegistry} (QA-E3-06):
 * reasignacion limpia al re-autenticar otro usuario en la misma sesion HTTP y
 * limpieza de {@code revokedSessionIds} cuando una sesion ya fue invalidada por el contenedor.
 */
class ActiveUserSessionRegistryTest {

    @Test
    void shouldDetachSessionFromPreviousUserWhenReauthenticatedAsAnotherUser() {
        ActiveUserSessionRegistry registry = new ActiveUserSessionRegistry();
        MockHttpSession sharedSession = new MockHttpSession(null, "sess-shared-01");
        MockHttpSession user1OtherSession = new MockHttpSession(null, "sess-user1-02");

        // Usuario 1 registra dos sesiones
        registry.registerSession(1L, sharedSession);
        registry.registerSession(1L, user1OtherSession);
        assertThat(registry.getActiveSessionCount(1L)).isEqualTo(2);

        // Usuario 2 se re-autentica sobre el mismo ID de sesion
        registry.registerSession(2L, sharedSession);
        assertThat(registry.getActiveSessionCount(1L)).isEqualTo(1);
        assertThat(registry.getActiveSessionCount(2L)).isEqualTo(1);

        // Cambio de contraseña de Usuario 1 revoca solo otras sesiones de Usuario 1 y JAMAS la de Usuario 2
        int revoked = registry.revokeOtherSessions(1L, user1OtherSession.getId());
        assertThat(revoked).isZero();
        assertThat(sharedSession.isInvalid()).isFalse();
        assertThat(registry.isRevoked(sharedSession.getId())).isFalse();
        assertThat(registry.getActiveSessionCount(2L)).isEqualTo(1);
    }

    @Test
    void shouldRemoveOrphanedRevokedEntryWhenSessionWasAlreadyInvalidated() {
        ActiveUserSessionRegistry registry = new ActiveUserSessionRegistry();
        HttpSession currentSession = mock(HttpSession.class);
        when(currentSession.getId()).thenReturn("sess-current");

        HttpSession alreadyDeadSession = mock(HttpSession.class);
        when(alreadyDeadSession.getId()).thenReturn("sess-already-dead");
        doThrow(new IllegalStateException("Session already invalidated"))
                .when(alreadyDeadSession).invalidate();

        registry.registerSession(10L, currentSession);
        registry.registerSession(10L, alreadyDeadSession);

        int revoked = registry.revokeOtherSessions(10L, "sess-current");
        assertThat(revoked).isEqualTo(1);
        assertThat(registry.isRevoked("sess-already-dead"))
                .as("No deben quedar entradas huerfanas en revokedSessionIds si la sesion ya estaba invalidada")
                .isFalse();
        assertThat(registry.getActiveSessionCount(10L)).isEqualTo(1);
        verify(currentSession, never()).invalidate();
    }

    @Test
    void shouldRevokeAllSessionsAndKeepActiveSessionCountConsistent() {
        ActiveUserSessionRegistry registry = new ActiveUserSessionRegistry();
        MockHttpSession session1 = new MockHttpSession(null, "sess-u9-1");
        MockHttpSession session2 = new MockHttpSession(null, "sess-u9-2");
        MockHttpSession otherUserSession = new MockHttpSession(null, "sess-u10-1");

        registry.registerSession(9L, session1);
        registry.registerSession(9L, session2);
        registry.registerSession(10L, otherUserSession);

        assertThat(registry.activeSessionCount(9L)).isEqualTo(2);
        assertThat(registry.activeSessionCount(10L)).isEqualTo(1);
        assertThat(registry.activeSessionCount(null)).isZero();

        int revoked = registry.revokeAllSessions(9L);
        assertThat(revoked).isEqualTo(2);
        assertThat(session1.isInvalid()).isTrue();
        assertThat(session2.isInvalid()).isTrue();
        assertThat(registry.activeSessionCount(9L)).isZero();
        assertThat(registry.activeSessionCount(10L)).isEqualTo(1);
        assertThat(otherUserSession.isInvalid()).isFalse();
        assertThat(registry.isRevoked(session1.getId())).isFalse();
        assertThat(registry.isRevoked(session2.getId())).isFalse();
        assertThat(registry.getRevokedSessionCount()).isZero();
    }

    @Test
    void shouldInvalidateSessionsOutsideComputeLambdaAllowingSynchronousDestroyedEventCallback() {
        ActiveUserSessionRegistry registry = new ActiveUserSessionRegistry();
        Long userId = 42L;
        AtomicInteger callbackCount = new AtomicInteger();

        MockHttpSession session1 = new MockHttpSession(null, "sess-reentrant-1") {
            @Override
            public void invalidate() {
                super.invalidate();
                callbackCount.incrementAndGet();
                registry.handleSessionDestroyed(new HttpSessionDestroyedEvent(this));
            }
        };
        MockHttpSession session2 = new MockHttpSession(null, "sess-reentrant-2") {
            @Override
            public void invalidate() {
                super.invalidate();
                callbackCount.incrementAndGet();
                registry.handleSessionDestroyed(new HttpSessionDestroyedEvent(this));
            }
        };

        registry.registerSession(userId, session1);
        registry.registerSession(userId, session2);

        int revoked = registry.revokeAllSessions(userId);

        assertThat(revoked).isEqualTo(2);
        assertThat(callbackCount.get()).isEqualTo(2);
        assertThat(session1.isInvalid()).isTrue();
        assertThat(session2.isInvalid()).isTrue();
        assertThat(registry.activeSessionCount(userId)).isZero();
        assertThat(registry.getRevokedSessionCount()).isZero();
    }

    @Test
    void shouldMaintainAtomicityAndZeroOrphansUnderConcurrentOperationsOnSameUserId() throws Exception {
        ActiveUserSessionRegistry registry = new ActiveUserSessionRegistry();
        Long targetUserId = 77L;
        int threads = 12;
        int iterationsPerThread = 60;

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        try {
            for (int t = 0; t < threads; t++) {
                final int workerIndex = t;
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    for (int i = 0; i < iterationsPerThread; i++) {
                        String sessionId = "sess-u77-w" + workerIndex + "-i" + i;
                        MockHttpSession session = new MockHttpSession(null, sessionId) {
                            @Override
                            public void invalidate() {
                                super.invalidate();
                                registry.handleSessionDestroyed(new HttpSessionDestroyedEvent(this));
                            }
                        };
                        registry.registerSession(targetUserId, session);
                        if (i % 7 == 0) {
                            registry.revokeOtherSessions(targetUserId, sessionId);
                        } else if (i % 11 == 0) {
                            registry.revokeAllSessions(targetUserId);
                        } else {
                            registry.unregisterSession(sessionId);
                        }
                    }
                    return null;
                }));
            }

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            for (Future<?> future : futures) {
                future.get(15, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
            pool.awaitTermination(5, TimeUnit.SECONDS);
        }

        // Registrar una sesion final limpia y verificar invariante exacta antes y despues de revocar todo
        MockHttpSession finalSession = new MockHttpSession(null, "sess-u77-final");
        registry.registerSession(targetUserId, finalSession);
        assertThat(registry.activeSessionCount(targetUserId)).isGreaterThanOrEqualTo(1);

        registry.revokeAllSessions(targetUserId);
        assertThat(finalSession.isInvalid()).isTrue();
        assertThat(registry.activeSessionCount(targetUserId)).isZero();
        assertThat(registry.getRevokedSessionCount()).isZero();
    }
}
