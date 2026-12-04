package com.jafethsoft.auth.application;

import com.jafethsoft.auth.domain.UserAccountPort;
import java.util.Objects;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementacion de {@link UserDetailsService} respaldada por {@link UserAccountPort}
 * sobre PostgreSQL ({@code usuarios} + {@code perfiles}), reemplazando el fallback de E3.1.
 */
@Service
public class JafethUserDetailsService implements UserDetailsService {

    private final UserAccountPort userAccountPort;

    public JafethUserDetailsService(UserAccountPort userAccountPort) {
        this.userAccountPort = Objects.requireNonNull(userAccountPort, "userAccountPort no puede ser nulo");
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        String normalized = username != null ? username.trim() : "";
        if (normalized.isEmpty()) {
            throw new UsernameNotFoundException("Usuario no encontrado.");
        }
        return userAccountPort.findByCodigo(normalized)
                .map(JafethUserPrincipal::from)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado."));
    }
}
