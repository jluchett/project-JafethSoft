package com.jafethsoft.treasury.web;

import com.jafethsoft.auth.application.JafethUserPrincipal;
import com.jafethsoft.shared.application.MoneyFormatter;
import com.jafethsoft.shared.config.OpenApiConfig;
import com.jafethsoft.shared.domain.ConsecutivoProvisional;
import com.jafethsoft.treasury.application.AnularEgresoCommand;
import com.jafethsoft.treasury.application.CrearEgresoCommand;
import com.jafethsoft.treasury.application.EgresoCreadoResult;
import com.jafethsoft.treasury.application.EgresoService;
import com.jafethsoft.treasury.domain.Egreso;
import com.jafethsoft.treasury.domain.EgresoFiltro;
import com.jafethsoft.treasury.domain.EgresoPageResult;
import com.jafethsoft.treasury.domain.EgresoSort;
import com.jafethsoft.treasury.domain.EstadoEgreso;
import com.jafethsoft.treasury.web.dto.AnularEgresoRequest;
import com.jafethsoft.treasury.web.dto.CrearEgresoRequest;
import com.jafethsoft.treasury.web.dto.EgresoCreadoResponse;
import com.jafethsoft.treasury.web.dto.EgresoPageResponse;
import com.jafethsoft.treasury.web.dto.EgresoResponse;
import com.jafethsoft.treasury.web.dto.ProvisionalConsecutivoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.Objects;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Adaptador REST del modulo {@code treasury} (Caja Menor / Egresos inmutables) conforme a
 * {@code wave1-openapi-contract.md} §4 y §6, {@code ADR-003}, {@code ADR-007}, {@code ADR-008} y
 * {@code DEC-IMPL-17}.
 *
 * <p>No expone metodos {@code PUT}, {@code PATCH} ni {@code DELETE} (inmutabilidad estructural).</p>
 */
@RestController
@RequestMapping("/api/v1/egresos")
@Tag(
        name = "Caja Menor / Egresos",
        description = "Gestión inmutable de egresos de Caja Menor con consecutivo atómico y anulación auditada")
public class EgresoController {

    private final EgresoService egresoService;
    private final MoneyFormatter moneyFormatter;

    public EgresoController(EgresoService egresoService, MoneyFormatter moneyFormatter) {
        this.egresoService = Objects.requireNonNull(egresoService, "egresoService no puede ser nulo");
        this.moneyFormatter = Objects.requireNonNull(moneyFormatter, "moneyFormatter no puede ser nulo");
    }

    @GetMapping("/siguiente-numero-provisional")
    @PreAuthorize("hasAnyRole('ADMIN','ACCOUNTANT','SELLER')")
    @Operation(
            summary = "Consultar siguiente número provisional de Caja Menor",
            description = "Consulta ultimo_numero + 1 en control_consecutivos para CAJA_MENOR sin bloquear ni reservar.",
            security = @SecurityRequirement(name = OpenApiConfig.COOKIE_AUTH_SCHEME))
    @ApiResponse(responseCode = "200", description = "Número provisional consultado correctamente")
    @ApiResponse(
            responseCode = "401",
            description = "Sin sesión activa o cuenta inactiva",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "403",
            description = "Acceso denegado o cambio de contraseña obligatorio pendiente",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<ProvisionalConsecutivoResponse> consultarSiguienteNumeroProvisional() {
        ConsecutivoProvisional provisional = egresoService.consultarSiguienteNumeroProvisional();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ProvisionalConsecutivoResponse.from(provisional));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','SELLER')")
    @Operation(
            summary = "Registrar un nuevo egreso de Caja Menor",
            description = "Asigna atómicamente el consecutivo definitivo, calcula el valor en letras y persiste el egreso inmutable en estado ACTIVO.",
            security = {
                    @SecurityRequirement(name = OpenApiConfig.COOKIE_AUTH_SCHEME),
                    @SecurityRequirement(name = OpenApiConfig.CSRF_HEADER_SCHEME)
            })
    @ApiResponse(responseCode = "201", description = "Egreso registrado correctamente")
    @ApiResponse(
            responseCode = "400",
            description = "Error de validación o cuerpo JSON mal formado",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "401",
            description = "Sin sesión activa o cuenta inactiva",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "403",
            description = "Rol sin permiso (ej. Contador), fallo CSRF o cambio de contraseña pendiente",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Conflicto de concurrencia al adquirir el consecutivo",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<EgresoCreadoResponse> crearEgreso(
            @Parameter(hidden = true) @AuthenticationPrincipal JafethUserPrincipal principal,
            @Valid @RequestBody CrearEgresoRequest requestBody,
            HttpServletRequest request) {
        JafethUserPrincipal authenticated = requirePrincipal(principal);
        CrearEgresoCommand command = new CrearEgresoCommand(
                requestBody.nombre(),
                requestBody.valor(),
                requestBody.concepto(),
                requestBody.numeroProvisionalMostrado(),
                authenticated.getId(),
                authenticated.getCodigo(),
                request.getRemoteAddr());

        EgresoCreadoResult result = egresoService.crearEgreso(command);
        URI location = URI.create("/api/v1/egresos/" + result.egreso().numero());

        return ResponseEntity.created(location)
                .cacheControl(CacheControl.noStore())
                .body(EgresoCreadoResponse.from(result, moneyFormatter));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','ACCOUNTANT','SELLER')")
    @Operation(
            summary = "Listar egresos de Caja Menor con filtros y paginación",
            description = "Retorna egresos paginados, ordenados mediante whitelist estricta y con el acumulado visual de los registros ACTIVO del filtro.",
            security = @SecurityRequirement(name = OpenApiConfig.COOKIE_AUTH_SCHEME))
    @ApiResponse(responseCode = "200", description = "Página de egresos consultada correctamente")
    @ApiResponse(
            responseCode = "400",
            description = "Parámetros de consulta inválidos",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "401",
            description = "Sin sesión activa o cuenta inactiva",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "403",
            description = "Acceso denegado o cambio de contraseña pendiente",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<EgresoPageResponse> listarEgresos(
            @RequestParam(required = false) Long numero,
            @RequestParam(required = false) String nombre,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "numero,desc") String sort) {
        EstadoEgreso estadoFiltro = (estado == null || estado.isBlank()) ? null : EstadoEgreso.fromCode(estado);
        EgresoSort sortFiltro = EgresoSort.fromParam(sort);
        EgresoFiltro filtro = new EgresoFiltro(
                numero,
                nombre,
                estadoFiltro,
                fechaDesde,
                fechaHasta,
                page,
                size,
                sortFiltro);

        EgresoPageResult pageResult = egresoService.listarEgresos(filtro);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(EgresoPageResponse.from(pageResult, moneyFormatter));
    }

    @GetMapping("/{numero}")
    @PreAuthorize("hasAnyRole('ADMIN','ACCOUNTANT','SELLER')")
    @Operation(
            summary = "Consultar detalle de un egreso por número",
            description = "Retorna el egreso completo incluyendo datos de creación y bloque de anulación si aplica.",
            security = @SecurityRequirement(name = OpenApiConfig.COOKIE_AUTH_SCHEME))
    @ApiResponse(responseCode = "200", description = "Egreso encontrado")
    @ApiResponse(
            responseCode = "400",
            description = "Número de egreso inválido",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "401",
            description = "Sin sesión activa o cuenta inactiva",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "403",
            description = "Acceso denegado o cambio de contraseña pendiente",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Egreso inexistente",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<EgresoResponse> obtenerPorNumero(@PathVariable long numero) {
        Egreso egreso = egresoService.obtenerPorNumero(numero);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(EgresoResponse.from(egreso, moneyFormatter));
    }

    @PostMapping("/{numero}/anular")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Anular un egreso de Caja Menor (solo Administrador)",
            description = "Ejecuta la transición auditada ACTIVO -> ANULADO conservando intactos los 9 campos originales.",
            security = {
                    @SecurityRequirement(name = OpenApiConfig.COOKIE_AUTH_SCHEME),
                    @SecurityRequirement(name = OpenApiConfig.CSRF_HEADER_SCHEME)
            })
    @ApiResponse(responseCode = "200", description = "Egreso anulado correctamente")
    @ApiResponse(
            responseCode = "400",
            description = "Número o motivo de anulación inválido",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "401",
            description = "Sin sesión activa o cuenta inactiva",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "403",
            description = "Rol distinto de Administrador, fallo CSRF o cambio de contraseña pendiente",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Egreso inexistente",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "409",
            description = "El egreso ya estaba anulado o bloqueado por otra operación concurrente",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<EgresoResponse> anularEgreso(
            @Parameter(hidden = true) @AuthenticationPrincipal JafethUserPrincipal principal,
            @PathVariable long numero,
            @Valid @RequestBody AnularEgresoRequest requestBody,
            HttpServletRequest request) {
        JafethUserPrincipal authenticated = requirePrincipal(principal);
        AnularEgresoCommand command = new AnularEgresoCommand(
                numero,
                requestBody.motivo(),
                authenticated.getId(),
                authenticated.getCodigo(),
                request.getRemoteAddr());

        Egreso anulado = egresoService.anularEgreso(command);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(EgresoResponse.from(anulado, moneyFormatter));
    }

    private static JafethUserPrincipal requirePrincipal(JafethUserPrincipal principal) {
        if (principal == null) {
            throw new InsufficientAuthenticationException(
                    "Se requiere iniciar sesión para acceder a este recurso.");
        }
        return principal;
    }
}
