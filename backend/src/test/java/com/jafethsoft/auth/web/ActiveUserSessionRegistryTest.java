package com.jafethsoft.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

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
    }
}
