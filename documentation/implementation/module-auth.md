# Documentación Técnica del Módulo `com.jafethsoft.auth`

**Responsable:** Especialista Backend Java (`backend-java`)
**Fecha:** 2026-12-04
**Rama:** `feat/wave1-e3-backend-auth` (`E3.1` cerrada: `33dc704`, `906abe3`; `E3.2` cerrada: `3c7ac2c`, `4008730`; `E3.3` implementada y validada por QA `GO` §12, pendiente aprobación de cierre/commit del propietario; `E3.4` Gate `E3 → E4/E6` pendiente)
**Referencias vinculantes:**
- [decisions.md](../architecture/decisions.md) (`ADR-001`, `ADR-003`, `ADR-010`, `ADR-011`)
- [decisions-log.md](decisions-log.md) (`DEC-IMPL-03`, `DEC-IMPL-04`, `DEC-IMPL-13`, `DEC-IMPL-14`, `DEC-IMPL-15`)
- [wave1-openapi-contract.md](wave1-openapi-contract.md) (§1–§3, §6)
- [postgresql-target-model.md](../architecture/postgresql-target-model.md) (`perfiles`, `usuarios`)
- [security-findings.md](../qa/security-findings.md) (`SEC-E1-01`, `SEC-E3-01`, `QA-E3-02`, `SEC-E3-03`, `SEC-E3-04`, `SEC-E3-05`, `QA-E3-06`, `QA-E3-07`, `QA-E3-08`)

---

## 1. Arquitectura de Capas y Reglas ArchUnit (`ADR-001`)

El módulo `com.jafethsoft.auth` implementa la autenticación stateful basada en sesión HTTP, protección CSRF para SPA, hashing `Argon2id`, control contra fuerza bruta, *rate limiting* por IP y bootstrap seguro del Administrador inicial, manteniendo separación estricta por capas:

| Subpaquete | Clases Principales | Restricción de Dependencia |
|---|---|---|
| `auth.domain` | `RoleCode`, `RoleInfo`, `AuthUserAccount`, `UserAccountStatus`, `UserAccountPort`, `RoleCatalogPort`, `InvalidCredentialsException`, `RateLimitExceededException` | **100 % dominio puro:** cero imports de `org.springframework..` ni `jakarta.persistence..` (verificado por ArchUnit `domainLayerShouldNotDependOnSpringOrJpa`). |
| `auth.application` | `AuthService`, `AdminBootstrapService`, `AdminBootstrapRunner`, `JafethUserPrincipal`, `JafethUserDetailsService`, `LoginAttemptTracker`, `LoginRateLimitService`, `SecurityAuditLogger` | Orquestación de casos de uso y demarcación transaccional (`@Transactional`, `Propagation.REQUIRES_NEW` en `LoginAttemptTracker`). Sin acceso a `auth.infrastructure` ni manipulación directa de HTTP. |
| `auth.infrastructure.persistence` | `PerfilEntity`, `UsuarioEntity`, `JpaPerfilRepository`, `JpaUsuarioRepository`, `JpaUserAccountAdapter` | Mapeo 1:1 con `V1__init_security_and_company.sql` (`ddl-auto=validate`, `short` para `SMALLINT`), `JOIN FETCH` para `open-in-view: false`, SQL nativo 100 % parametrizado con casts explícitos `TIMESTAMPTZ`/`SMALLINT`/`BIGINT`. |
| `auth.web` y `auth.web.dto` | `AuthController`, `HttpSessionManager`, `ActiveUserSessionRegistry`, `AuthExceptionHandler`, `ProblemDetailResponseWriter`, `ProblemAuthenticationEntryPoint`, `ProblemAccessDeniedHandler`, `LoginRequest`, `ChangePasswordRequest`, `AuthUserResponse`, `RoleSummaryResponse` | Controladores delgados con DTOs `record` (nunca `@Entity`), enmascaramiento de contraseñas en `toString()`, respuestas RFC 9457 y prohibición de depender de `..infrastructure..`. |
| `auth.web.filter` | `LoginRateLimitFilter`, `CsrfCookieFilter`, `AbsoluteSessionExpirationFilter`, `MustChangePasswordGuardFilter` | Instanciados dentro de `SecurityConfig` (sin `@Component`) para ejecutarse exactamente una vez en su posición exacta dentro de `SecurityFilterChain`. |
| `auth.config` | `SecurityConfig`, `SpaCsrfTokenRequestHandler`, `PasswordEncoderConfig`, `AuthProperties` | Seguridad web/metodológica (`@EnableWebSecurity`, `@EnableMethodSecurity`), CORS *fail-closed* sin `*`, CSRF SPA, headers HTTP de endurecimiento y `DelegatingPasswordEncoder`. |

### Separación `shared` ↛ `auth` (`ModularArchitectureTest`)
- `com.jafethsoft.shared.web.ProblemDetailFactory` concentra la construcción RFC 9457 (`America/Bogota`, `correlationId`, `errors[]`) sin conocer `auth`.
- `com.jafethsoft.shared.web.GlobalExceptionHandler` delega en `ProblemDetailFactory` y relanza explícitamente `org.springframework.security.core.AuthenticationException` y `org.springframework.security.access.AccessDeniedException` para que `ExceptionTranslationFilter` las enrute a `ProblemAuthenticationEntryPoint` (`401`) y `ProblemAccessDeniedHandler` (`403`) sin caer jamás en `500` (`TC-SEC-07`).
- `com.jafethsoft.shared.config.OpenApiConfig` declara los esquemas `cookieAuth` (`JSESSIONID`) y `csrfToken` (`X-XSRF-TOKEN`) usando únicamente tipos de `io.swagger.v3.*`.

---

## 2. Endpoints Implementados (`wave1-openapi-contract.md` §3)

Todos los endpoints bajo `/api/v1/auth/**` emiten `Cache-Control: no-store` y nunca devuelven entidades JPA ni `password_hash`.

| Método y Ruta | Acceso | CSRF (`X-XSRF-TOKEN`) | Respuesta Exitosa | Errores RFC 9457 |
|---|---|---|---|---|
| `GET /api/v1/auth/csrf` | Público (permitido con `mustChangePassword=true`) | No (emite `XSRF-TOKEN`) | `204 No Content` + `Set-Cookie: XSRF-TOKEN=...` | — |
| `POST /api/v1/auth/login` | Público | **Obligatorio** (anti Login CSRF) | `200 OK` (`AuthUserResponse`) + rotación `JSESSIONID` y `XSRF-TOKEN` + `JAFETH_SESSION_CREATED_AT` | `400`, `401` (`authentication-failed`), `403` (`access-denied`), `429` (`rate-limit-exceeded` + `Retry-After`) |
| `POST /api/v1/auth/logout` | Autenticado (permitido con `mustChangePassword=true`) | **Obligatorio** | `204 No Content` + invalida sesión + expira `JSESSIONID` (`Max-Age=0`) + limpia `XSRF-TOKEN` | `401`, `403` |
| `GET /api/v1/auth/me` | Autenticado (permitido con `mustChangePassword=true`) | No | `200 OK` (`AuthUserResponse` fresco desde BD) | `401` |
| `POST /api/v1/auth/change-password` | Autenticado (permitido con `mustChangePassword=true`) | **Obligatorio** | `204 No Content` + hash `Argon2id` + `must_change_password=false` + rotación `JSESSIONID`/`XSRF-TOKEN` conservando `JAFETH_SESSION_CREATED_AT` (`8h`) + revocación de otras sesiones activas | `400` (`validation-error`), `401` (`authentication-failed`), `403` (`access-denied`) |

---

## 3. Cadena de Filtros y Controles de Seguridad (`ADR-010`, `DEC-IMPL-14`)

Orden exacto en `SecurityFilterChain`:
1. **`LoginRateLimitFilter`** *(antes de `CsrfFilter`)*: intercepta únicamente `POST /api/v1/auth/login` mediante **`PathPatternRequestMatcher`** (alineando la normalización/decodificación de URL con `AuthorizationFilter` y Spring MVC — mitigación CWE-436 / `SEC-E3-05`); extrae la IP exclusivamente de `request.getRemoteAddr()` (`server.forward-headers-strategy: none`); aplica `LoginRateLimitService` (`20 req / 15 min`, ventana deslizante, `Clock` inyectable, purga de ventanas expiradas y cota máxima `10_000` IPs con *eviction* determinista contra OOM); responde `429` RFC 9457 + `Retry-After` y registra `RATE_LIMIT_EXCEEDED`.
2. **`CsrfFilter`** *(CSRF SPA activo, prohibido `.csrf().disable()` y prohibido eximir `/login`)*: `CookieCsrfTokenRepository.withHttpOnlyFalse()` (`Path=/`, `SameSite`, `Secure` según perfil) + `SpaCsrfTokenRequestHandler` (`XorCsrfTokenRequestAttributeHandler` + resolución de cabecera `X-XSRF-TOKEN`).
3. **`CsrfCookieFilter`** *(después de `CsrfFilter`)*: en peticiones `GET`, materializa `DeferredCsrfToken` para emitir la cookie `XSRF-TOKEN`.
4. **`AbsoluteSessionExpirationFilter`** *(después de `AnonymousAuthenticationFilter`)*: evalúa en orden estricto mediante `Clock` inyectable: (a) si la sesión fue revocada en `ActiveUserSessionRegistry` → `401`; (b) si excede `maxAbsoluteHours` (`8h`) desde `JAFETH_SESSION_CREATED_AT` → `401`; (c) si excede `idleTimeout` (`30m`, configurado en `app.auth.session.idle-timeout: ${SESSION_TIMEOUT:30m}`) desde `JAFETH_SESSION_LAST_ACCESSED_AT` → `401`; en los 3 casos invalida sesión, expira `JSESSIONID` (`Max-Age=0`) y responde RFC 9457 (`authentication-failed`). Si sigue vigente, actualiza `JAFETH_SESSION_LAST_ACCESSED_AT = clock.instant()` antes de continuar.
5. **`MustChangePasswordGuardFilter`** *(antes de `AuthorizationFilter`)*:
   - Para **toda** petición autenticada con `JafethUserPrincipal`, consulta la proyección liviana `(id, activo, must_change_password)` en BD; si no existe o `activo = false`, invalida la sesión actual, expira cookie, invoca `activeUserSessionRegistry.revokeAllSessions(userId)` (revocando cualquier otra sesión abierta del usuario y manteniendo el registro consistente) y responde `401` (`authentication-failed`).
   - Evalúa el alcance `/api/v1/**` y la *allowlist* por método HTTP exacto (`GET /api/v1/auth/me`, `POST /api/v1/auth/logout`, `POST /api/v1/auth/change-password`, `GET /api/v1/auth/csrf`) mediante **`PathPatternRequestMatcher`** (protección CWE-436 / `SEC-E3-05`); si `must_change_password = true` fuera de la *allowlist*, responde `403` (`https://jafethsoft.local/problems/password-change-required`).
6. **`AuthorizationFilter`** + **`@EnableMethodSecurity`**: `GET /actuator/health` público; `/v3/api-docs/**` solo si `springdoc.api-docs.enabled=true`; `/swagger-ui/**` solo si `springdoc.swagger-ui.enabled=true`; `GET /api/v1/auth/csrf` y `POST /api/v1/auth/login` públicos; todo lo demás `.authenticated()`.

### Política Criptográfica, Anti-Enumeración y Bloqueo
- **Hashing (`PasswordEncoderConfig`):** `DelegatingPasswordEncoder` con `{argon2}` primario (`Argon2id`, `salt=16`, `hash=32`, `p=1`, `m=19456 KiB`, `t=2` vía `org.bouncycastle:bcprov-jdk18on:1.87` MIT) + `{bcrypt}` coste `12`; `{noop}` y texto plano prohibidos.
- **Mitigación de *timing attacks* y anti-enumeración (`AuthService`):** `DUMMY_PASSWORD_HASH` real generado con `Argon2id` al arranque; usuario inexistente, cuenta inactiva o cuenta bloqueada ejecutan verificación dummy y devuelven el mismo `401` (`authentication-failed`).
- **Verificación `Argon2id` fuera de transacciones de escritura (`QA-E3-08`):** ni `AuthService.authenticate` ni `AuthService.changePassword` retienen transacciones JDBC durante `passwordEncoder.matches` / `passwordEncoder.encode`; las escrituras atómicas (`recordFailedLoginAttempt`, `recordSuccessfulLogin` y `updatePasswordAndClearMustChange` con `AND activo = TRUE`) se delegan en `LoginAttemptTracker` (`Propagation.REQUIRES_NEW`).
- **Headers de endurecimiento:** `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, `Cache-Control: no-store`.
- **CORS *fail-closed*:** validación *fail-fast* al arranque rechazando cualquier origen con `*` cuando `allowCredentials=true`; lista vacía en base y `prod`.

---

## 4. Remediación de Hallazgos de Seguridad y Calidad (`E3.1` + `E3.2` Ronda 1 → Ronda 2)

| ID | Origen | Severidad | Remediación Aplicada en `E3.2` | Verificación | Estado |
|---|---|---|---|---|---|
| **`SEC-E3-01`** | `E3.1` | Media | `app.auth.cors.allowed-origins: ${APP_CORS_ALLOWED_ORIGINS:}` (vacío, *fail-closed*) en `application.yml` y `application-prod.yml`; default local `http://localhost:5173` movido exclusivamente a `application-dev.yml`; rechazo *fail-fast* de `*`. | `AuthSecurityYamlConfigTest`, `SecurityConfigCorsValidationTest` | Cerrado y verificado |
| **`QA-E3-02`** | `E3.1` | Baja | `InvalidCredentialsException.ERROR_TYPE` alineado a `"authentication-failed"` conforme a `wave1-openapi-contract.md` §2. | `AuthServiceTest`, `AuthControllerWebMvcTest`, `AuthEndpointsSmokeIT` | Cerrado y verificado |
| **`SEC-E3-03`** | `E3.1` | Baja | Separación independiente de `springdoc.api-docs.enabled` (`/v3/api-docs/**`) y `springdoc.swagger-ui.enabled` (`/swagger-ui.html`, `/swagger-ui/**`) en `SecurityConfig`. | Revisión de `SecurityConfig` | Cerrado y verificado |
| **`SEC-E3-04`** | `E3.1` | Baja | Cláusula `AND activo = TRUE` en `JpaUsuarioRepository.updatePasswordAndClearMustChange`; rechazo de `Character.isISOControl` en `AdminBootstrapService.validateAdminCode`/`validateAdminName`; validación `maxAttempts >= 1` en `JpaUserAccountAdapter.recordFailedLoginAttempt`. | `AdminBootstrapServiceTest`, `UsuarioPersistenceIT` | Cerrado y verificado |
| **`SEC-E3-05`** | `E3.2` R1 | Alta | Uso de `PathPatternRequestMatcher` en `LoginRateLimitFilter` y `MustChangePasswordGuardFilter` (mitigación CWE-436 contra *percent-encoding* como `/%6cogin` y `/%61pi/...`), allowlist con método HTTP exacto y revalidación de `activo` en toda petición autenticada. | `AuthControllerWebMvcTest`, `AuthEndpointsSmokeIT` (Tomcat 11 + PG `16.3`) | Cerrado y verificado |
| **`QA-E3-06`** | `E3.2` R1 | Media | Desvinculación del usuario previo en `ActiveUserSessionRegistry.registerSession` ante re-autenticación sobre el mismo ID de sesión y limpieza de `revokedSessionIds` cuando `invalidate()` lanza `IllegalStateException`. | `ActiveUserSessionRegistryTest` | Cerrado y verificado |
| **`QA-E3-07`** | `E3.2` R1 | Baja | `RoleInfo implements Serializable` (`java.io.Serializable`, `serialVersionUID = 1L`, 0 imports de frameworks) para serialización íntegra de `JafethUserPrincipal` en sesión HTTP. | `AuthServiceTest`, `ModularArchitectureTest` | Cerrado y verificado |
| **`QA-E3-08`** | `E3.2` R1 | Baja | Retirado `@Transactional` de `AuthService.changePassword`; lectura + `Argon2id` (`matches`/`encode`) fuera de transacción y escritura atómica delegada en `LoginAttemptTracker.updatePasswordAndClearMustChange` (`REQUIRES_NEW`). | `AuthServiceTest`, `AuthEndpointsSmokeIT` | Cerrado y verificado |

---

## 5. Cobertura de Pruebas Verificada (`234/234` OK) y Frontera con `E3.4`

### Formalmente cerrado en `E3.1` (`33dc704`, `906abe3`) y `E3.2` (`3c7ac2c`, `4008730`) + Validado por QA en `E3.3` (`GO` §12, pendiente cierre/commit)
- **Unitarias Surefire (`207/207` totales junto con `shared`):** `PasswordEncoderConfigTest` (`5`), `AdminBootstrapServiceTest` (`29`), `AuthSecurityYamlConfigTest` (`7`, incluye `app.auth.session.idle-timeout`), `AuthServiceTest` (`13`), `LoginRateLimitServiceTest` (`2`), `SecurityAuditLoggerTest` (`1`), `SecurityConfigCorsValidationTest` (`6`), `ActiveUserSessionRegistryTest` (`3`, incluye `revokeAllSessions` y `activeSessionCount`), `ModularArchitectureTest` (`6`, incluye pureza `..domain..`), `GlobalExceptionHandlerTest` (`12`).
- **Capa Web `@WebMvcTest` Surefire:** `AuthControllerWebMvcTest` (`9` — CSRF SPA, `GET /csrf`, `POST /login`, `GET /me`, `POST /change-password`, `POST /logout`, `@Valid` `400`, `401`, `403` CSRF, `429` + `Retry-After`, guardia `password-change-required`, mitigación `SEC-E3-05` `%6cogin`/`/%61pi/...` y **`TC-SEC-07`** con `@PreAuthorize("hasRole('ADMIN')")`).
- **Integración real Tomcat 11 + PG `16.3` (`jafethsoft_test`, Failsafe `27/27` totales junto con `shared`):**
  - `UsuarioPersistenceIT` (`5`), `AdminBootstrapRunnerIT` (`2`), `AuthEndpointsSmokeIT` (`2`).
  - `BruteForceAndRateLimitIT` (`4` — `E3.3`: `12` hilos concurrentes en login fallido → `failed_login_attempts=5` sin `500`, `8` hilos concurrentes en `AdminBootstrapService`, anti-enumeración 4 vías en HTTP real + desbloqueo determinista `+15m01s`, rate limit `20/15m` inmune a spoofing de `X-Forwarded-For`/`X-Real-IP`/`Forwarded` + recuperación `+15m01s`).
  - `AuthFlowSecurityIT` (`5` — `E3.3`: inactividad `30m` por `MutableTestClock`, expiración absoluta `8h` con actividad continua, rotación + revocación multi-sesión + preservación de `8h` tras `change-password`, expulsión inmediata `activo=false` con `activeSessionCount == 0`, y matriz RBAC completa de los 3 roles + anónimo + `must_change_password` en `ROLE_ADMIN` + headers/CORS).

### Pendiente — Reservado para Subetapa `E3.4` (`Gate E3 → E4 / E6`)
- **`E3.4` (Cierre formal `Gate E3 → E4 / E6`):** auditoría consolidada QA/Seguridad sobre estado commiteado final, verificación `mvn dependency:tree` (`0` AGPL), verificación formal de `DOC-E3-09`, SHA-256 `jafeth.mdb` y dictamen `GO` de cierre de Etapa `E3` antes de integrar en `main`.

---

## 6. Matriz de Trazabilidad del Módulo `auth`

| Requisito / Decisión | Implementación Real | Pruebas Ejecutadas (`234/234`) | Hallazgos QA Asociados | Estado Real (`2026-12-04`) |
|---|---|---|---|---|
| `ADR-010`, `SEC-E1-01` (`TC-AUTH-01`): Bootstrap idempotente, concurrente y *fail-fast* | `AdminBootstrapService`, `AdminBootstrapRunner`, `JpaUserAccountAdapter` (`pg_advisory_xact_lock`, `ON CONFLICT DO NOTHING`) | `AdminBootstrapServiceTest` (`29`), `AdminBootstrapRunnerIT` (`2`), `BruteForceAndRateLimitIT` (`a2`: `8` hilos) | `SEC-E1-01` (Cerrado `E3.1`), `SEC-E3-04` (Cerrado `E3.2`) | **Validado por QA (`E3.1` cerrado + concurrencia validada en `E3.3` `GO` §12)** |
| `ADR-010`, `DEC-IMPL-04` (`TC-SEC-05`): Hashing `Argon2id` + 0 secretos | `PasswordEncoderConfig`, `AuthProperties` (`toString` enmascarado), `AuthUserAccount` | `PasswordEncoderConfigTest` (`5`), `AuthSecurityYamlConfigTest` (`7`) | `QA-E3-08` (Cerrado `E3.2`) | **Validado y cerrado (`E3.1` + `E3.2` `3c7ac2c`)** |
| `ADR-010`, `DEC-IMPL-14` (`TC-AUTH-02`): Guardia `must_change_password` + `change-password` (`204`, `12..128`, rotación preservando `8h`, revocación multi-sesión) | `AuthController`, `AuthService`, `HttpSessionManager`, `ActiveUserSessionRegistry`, `MustChangePasswordGuardFilter`, `LoginAttemptTracker` | `AuthServiceTest` (`13`), `ActiveUserSessionRegistryTest` (`3`), `AuthControllerWebMvcTest` (`9`), `AuthEndpointsSmokeIT` (`2`), `AuthFlowSecurityIT` (`c1`, `f1`) | `SEC-E3-04`, `SEC-E3-05`, `QA-E3-06`, `QA-E3-08` (Cerrados `E3.2`) | **Validado integralmente por QA (`E3.3` `GO` §12, pendiente cierre/commit `E3.3`)** |
| `ADR-010`, `CMP-09` (`TC-AUTH-03`): Anti-enumeración `401` 4 vías + `DUMMY_PASSWORD_HASH` Argon2id | `AuthService`, `InvalidCredentialsException`, `AuthExceptionHandler` | `AuthServiceTest` (`13`), `AuthControllerWebMvcTest` (`9`), `BruteForceAndRateLimitIT` (`a3` 4 vías en Tomcat real) | `QA-E3-02` (Cerrado `E3.2`) | **Validado integralmente por QA (`E3.3` `GO` §12, pendiente cierre/commit `E3.3`)** |
| `ADR-010`, `DEC-IMPL-14` (`TC-AUTH-04`): Fuerza bruta `5/15m` concurrente + rate limit IP acotado (`20/15m` `remoteAddr`, anti-spoofing) | `JpaUsuarioRepository`, `LoginAttemptTracker`, `LoginRateLimitService`, `LoginRateLimitFilter`, `SecurityAuditLogger` | `UsuarioPersistenceIT` (`5`), `LoginRateLimitServiceTest` (`2`), `SecurityAuditLoggerTest` (`1`), `AuthEndpointsSmokeIT` (`2`), `BruteForceAndRateLimitIT` (`a1`, `a3`, `e1`) | `SEC-E3-04`, `SEC-E3-05` (Cerrados `E3.2`) | **Validado integralmente por QA (`E3.3` `GO` §12, pendiente cierre/commit `E3.3`)** |
| `ADR-010`, `ADR-003`, `DEC-IMPL-14` (`TC-AUTH-05`, `TC-SEC-02`, `TC-SEC-06`): Sesión `30m`/`8h` por `Clock`, expulsión inmediata `activo=false`, CSRF SPA, CORS, headers y RBAC 3 roles | `SecurityConfig`, `SpaCsrfTokenRequestHandler`, `CsrfCookieFilter`, `AbsoluteSessionExpirationFilter`, `MustChangePasswordGuardFilter`, `ActiveUserSessionRegistry`, `JafethUserPrincipal`, `RoleInfo` | `SecurityConfigCorsValidationTest` (`6`), `AuthSecurityYamlConfigTest` (`7`), `ActiveUserSessionRegistryTest` (`3`), `AuthControllerWebMvcTest` (`9`), `AuthEndpointsSmokeIT` (`2`), `AuthFlowSecurityIT` (`b1`, `b2`, `c1`, `d1`, `f1`) | `SEC-E3-01`, `SEC-E3-03`, `QA-E3-07` (Cerrados `E3.2`) | **Validado integralmente por QA (`E3.3` `GO` §12, pendiente cierre/commit `E3.3`)** |
| `ADR-001`, `TC-SEC-07`, `TC-NTW-04`, `TC-SEC-08`: RFC 9457 (`401`/`403` nunca `500`), fronteras ArchUnit y `0` AGPL | `ProblemDetailFactory`, `GlobalExceptionHandler`, `ProblemAuthenticationEntryPoint`, `ProblemAccessDeniedHandler`, `ModularArchitectureTest` | `ModularArchitectureTest` (`6`), `GlobalExceptionHandlerTest` (`12`), `AuthControllerWebMvcTest` (`9`), `THIRD-PARTY.txt` (`187` deps) | `0` hallazgos técnicos abiertos (`DOC-E3-09` remediado en docs, verificación `E3.4`) | **Validado por QA (`E3.1`–`E3.3`; Gate consolidado pendiente en `E3.4`)** |
