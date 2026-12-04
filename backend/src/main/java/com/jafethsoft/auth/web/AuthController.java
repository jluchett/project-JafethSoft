package com.jafethsoft.auth.web;

import com.jafethsoft.auth.application.AuthService;
import com.jafethsoft.auth.application.JafethUserPrincipal;
import com.jafethsoft.auth.domain.AuthUserAccount;
import com.jafethsoft.auth.domain.exception.InvalidCredentialsException;
import com.jafethsoft.auth.web.dto.AuthUserResponse;
import com.jafethsoft.auth.web.dto.ChangePasswordRequest;
import com.jafethsoft.auth.web.dto.LoginRequest;
import com.jafethsoft.shared.config.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Objects;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Adaptador REST del modulo {@code auth} conforme a {@code wave1-openapi-contract.md} §3 y {@code DEC-IMPL-14}.
 * Mantiene los controladores delgados delegando reglas de negocio a {@link AuthService}
 * y la gestion de sesion/cookies a {@link HttpSessionManager}.
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticación", description = "Gestión de sesión HTTP, CSRF SPA, identidad actual y cambio de contraseña")
public class AuthController {

    private final AuthService authService;
    private final HttpSessionManager httpSessionManager;

    public AuthController(AuthService authService, HttpSessionManager httpSessionManager) {
        this.authService = Objects.requireNonNull(authService, "authService no puede ser nulo");
        this.httpSessionManager = Objects.requireNonNull(httpSessionManager, "httpSessionManager no puede ser nulo");
    }

    @GetMapping("/csrf")
    @Operation(
            summary = "Inicializar token CSRF SPA",
            description = "Fuerza la materialización del DeferredCsrfToken y emite la cookie XSRF-TOKEN.")
    @ApiResponse(responseCode = "204", description = "Cookie XSRF-TOKEN emitida correctamente")
    public ResponseEntity<Void> csrf(@Parameter(hidden = true) CsrfToken csrfToken) {
        if (csrfToken != null) {
            csrfToken.getToken();
        }
        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @PostMapping("/login")
    @Operation(
            summary = "Iniciar sesión con código y contraseña",
            description = "Autentica al usuario, rota JSESSIONID y XSRF-TOKEN, y fija expiración absoluta de 8 horas.",
            security = @SecurityRequirement(name = OpenApiConfig.CSRF_HEADER_SCHEME))
    @ApiResponse(responseCode = "200", description = "Autenticación exitosa")
    @ApiResponse(responseCode = "400", description = "Error de validación de entrada")
    @ApiResponse(responseCode = "401", description = "Credenciales inválidas, cuenta inactiva o bloqueada")
    @ApiResponse(responseCode = "403", description = "Fallo de validación CSRF")
    @ApiResponse(responseCode = "429", description = "Límite de intentos por IP superado")
    public ResponseEntity<AuthUserResponse> login(
            @Valid @RequestBody LoginRequest requestBody,
            HttpServletRequest request,
            HttpServletResponse response) {
        JafethUserPrincipal principal = authService.authenticate(
                requestBody.codigo(),
                requestBody.password(),
                request.getRemoteAddr());
        httpSessionManager.onLoginSuccess(principal, request, response);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(AuthUserResponse.from(principal));
    }

    @PostMapping("/logout")
    @Operation(
            summary = "Cerrar sesión actual",
            description = "Invalida la sesión HTTP en servidor, expira JSESSIONID y limpia la cookie CSRF.",
            security = {
                    @SecurityRequirement(name = OpenApiConfig.COOKIE_AUTH_SCHEME),
                    @SecurityRequirement(name = OpenApiConfig.CSRF_HEADER_SCHEME)
            })
    @ApiResponse(responseCode = "204", description = "Sesión cerrada correctamente")
    @ApiResponse(responseCode = "401", description = "No autenticado")
    @ApiResponse(responseCode = "403", description = "Fallo de validación CSRF")
    public ResponseEntity<Void> logout(
            Authentication authentication,
            HttpServletRequest request,
            HttpServletResponse response) {
        httpSessionManager.onLogout(request, response, authentication);
        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @GetMapping("/me")
    @Operation(
            summary = "Consultar identidad del usuario autenticado",
            description = "Retorna el perfil vigente del usuario consultado desde base de datos sin exponer hashes.",
            security = @SecurityRequirement(name = OpenApiConfig.COOKIE_AUTH_SCHEME))
    @ApiResponse(responseCode = "200", description = "Identidad actual")
    @ApiResponse(responseCode = "401", description = "Sin sesión activa o cuenta desactivada")
    public ResponseEntity<AuthUserResponse> me(
            @AuthenticationPrincipal JafethUserPrincipal principal) {
        if (principal == null) {
            throw new InvalidCredentialsException("Se requiere iniciar sesión para acceder a este recurso.");
        }
        AuthUserAccount currentAccount = authService.getCurrentUser(principal.getId());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(AuthUserResponse.from(currentAccount));
    }

    @PostMapping("/change-password")
    @Operation(
            summary = "Cambiar contraseña del usuario autenticado",
            description = "Actualiza el hash Argon2id, limpia must_change_password, rota JSESSIONID/XSRF-TOKEN preservando el límite absoluto de 8h y revoca otras sesiones del usuario.",
            security = {
                    @SecurityRequirement(name = OpenApiConfig.COOKIE_AUTH_SCHEME),
                    @SecurityRequirement(name = OpenApiConfig.CSRF_HEADER_SCHEME)
            })
    @ApiResponse(responseCode = "204", description = "Contraseña actualizada correctamente")
    @ApiResponse(responseCode = "400", description = "La nueva contraseña incumple la política de seguridad")
    @ApiResponse(responseCode = "401", description = "Sin sesión activa o contraseña actual incorrecta")
    @ApiResponse(responseCode = "403", description = "Fallo de validación CSRF")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal JafethUserPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest requestBody,
            HttpServletRequest request,
            HttpServletResponse response) {
        if (principal == null) {
            throw new InvalidCredentialsException("Se requiere iniciar sesión para acceder a este recurso.");
        }
        JafethUserPrincipal refreshedPrincipal = authService.changePassword(
                principal.getId(),
                requestBody.currentPassword(),
                requestBody.newPassword(),
                request.getRemoteAddr());
        httpSessionManager.onPasswordChanged(refreshedPrincipal, request, response);
        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }
}
