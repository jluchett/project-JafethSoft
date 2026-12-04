package com.jafethsoft.auth.application;

import com.jafethsoft.auth.domain.AuthUserAccount;
import com.jafethsoft.auth.domain.RoleInfo;
import java.io.Serial;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Principal autenticado inmutable de JafethSoft Web almacenado en la sesion HTTP.
 * Nunca conserva ni serializa {@code passwordHash}.
 */
public final class JafethUserPrincipal implements UserDetails {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Long id;
    private final String codigo;
    private final String nombre;
    private final RoleInfo rol;
    private final boolean activo;
    private final boolean mustChangePassword;
    private final List<GrantedAuthority> authorities;

    public JafethUserPrincipal(
            Long id,
            String codigo,
            String nombre,
            RoleInfo rol,
            boolean activo,
            boolean mustChangePassword) {
        this.id = Objects.requireNonNull(id, "id no puede ser nulo");
        if (codigo == null || codigo.isBlank()) {
            throw new IllegalArgumentException("codigo no puede ser nulo ni vacio");
        }
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("nombre no puede ser nulo ni vacio");
        }
        this.codigo = codigo;
        this.nombre = nombre;
        this.rol = Objects.requireNonNull(rol, "rol no puede ser nulo");
        this.activo = activo;
        this.mustChangePassword = mustChangePassword;
        this.authorities = List.of(new SimpleGrantedAuthority(rol.authority()));
    }

    public static JafethUserPrincipal from(AuthUserAccount account) {
        Objects.requireNonNull(account, "account no puede ser nulo");
        return new JafethUserPrincipal(
                account.id(),
                account.codigo(),
                account.nombre(),
                account.rol(),
                account.activo(),
                account.mustChangePassword());
    }

    public JafethUserPrincipal withMustChangePassword(boolean updatedMustChangePassword) {
        return new JafethUserPrincipal(
                this.id,
                this.codigo,
                this.nombre,
                this.rol,
                this.activo,
                updatedMustChangePassword);
    }

    public Long getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getNombre() {
        return nombre;
    }

    public RoleInfo getRol() {
        return rol;
    }

    public boolean isActivo() {
        return activo;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return "";
    }

    @Override
    public String getUsername() {
        return codigo;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return activo;
    }

    @Override
    public String toString() {
        return "JafethUserPrincipal[id=" + id
                + ", codigo=" + codigo
                + ", authority=" + rol.authority()
                + ", activo=" + activo
                + ", mustChangePassword=" + mustChangePassword
                + "]";
    }
}
