# Documentación Técnica del Módulo `com.jafethsoft.treasury`

**Responsable:** Especialista Backend Java (`backend-java`)  
**Fecha:** 2026-12-07  
**Rama:** `feat/wave1-e4-backend-treasury` (`E4.1` integrada en commit `9978342`; `E4.2` completada, verificada con `mvn clean verify` `314/314` OK en PostgreSQL `16.3` y aprobada por auditoría independiente QA `GO` en `security-findings.md` §15; pendiente commit de `E4.2` y posterior `E4.3` de integración end-to-end)  
**Referencias vinculantes:**
- [decisions.md](../architecture/decisions.md) (`ADR-001`, `ADR-003`, `ADR-006`, `ADR-007`, `ADR-008`)
- [decisions-log.md](decisions-log.md) (`DEC-IMPL-17`)
- [wave1-openapi-contract.md](wave1-openapi-contract.md) (§1, §2, §4, §6)
- [postgresql-target-model.md](../architecture/postgresql-target-model.md) (`caja_menor`, `control_consecutivos`)
- [security-findings.md](../qa/security-findings.md) (`SEC-E4-01`, `SEC-E4-02`, `QA-E4-01`, `QA-E4-02`, `QA-E4-03`, `QA-E4-04`, `AUD-E3-05`)

---

## 1. Arquitectura de Capas y Reglas ArchUnit (`ADR-001`, `AUD-E3-05`)

El módulo `com.jafethsoft.treasury` implementa el vertical de **Caja Menor / Egresos inmutables** sobre PostgreSQL `16.3` (`caja_menor`) con separación estricta de capas, desacoplamiento total respecto a `auth.infrastructure` y `auth.web`, y `0` ciclos entre módulos hermanos:

| Subpaquete | Clases Principales | Restricción de Dependencia |
|---|---|---|
| `treasury.domain` | `EstadoEgreso`, `UsuarioResumen`, `AnulacionInfo`, `NuevoEgresoData`, `Egreso`, `EgresoSort`, `EgresoFiltro`, `EgresoPageResult`, `LockedEgresoState`, `EgresoRepositoryPort` | **100 % dominio puro:** cero imports de `org.springframework..`, `jakarta.persistence..` ni `com.jafethsoft.auth..`. Disenado para ser consumido también por `reporting` (`E5`) sin exponer entidades JPA. |
| `treasury.application` | `EgresoService`, `CrearEgresoCommand`, `AnularEgresoCommand`, `EgresoCreadoResult`, `TreasuryAuditLogger` | Orquestación de casos de uso y fronteras `@Transactional` (`readOnly`, `Isolation.REPEATABLE_READ`, escrituras ACID). Cero dependencias de `..web..` ni `..infrastructure..`. |
| `treasury.infrastructure.persistence` | `CajaMenorEntity`, `JdbcEgresoRepositoryAdapter` | `CajaMenorEntity` mapeada 1:1 con `V2__create_caja_menor.sql` (`ddl-auto=validate`) sin `@ManyToOne` a `UsuarioEntity` ni setters públicos en los 9 campos inmutables. `JdbcEgresoRepositoryAdapter` 100 % parametrizado con `JdbcClient`, proyección `JOIN usuarios` de solo lectura, `Propagation.MANDATORY` en escrituras/locks y `SET LOCAL lock_timeout = '5s'`. |
| `treasury.web` y `treasury.web.dto` | `EgresoController`, `TreasuryExceptionHandler`, `ProvisionalConsecutivoResponse`, `CrearEgresoRequest`, `AnularEgresoRequest`, `UsuarioResumenResponse`, `AnulacionResponse`, `EgresoResponse`, `EgresoCreadoResponse`, `EgresoPageResponse` | Controlador delgado con DTOs Java `record` (nunca `@Entity`), `@Valid`, `@PreAuthorize`, `Cache-Control: no-store` y manejo RFC 9457 (`PessimisticLockingFailureException` → `409 Conflict`). Cero dependencias de `..infrastructure..` ni de `auth.web`/`auth.infrastructure` (solo lee `@AuthenticationPrincipal JafethUserPrincipal` de `auth.application`). |

### Cierre de `AUD-E3-05` en `ModularArchitectureTest` (`10/10` reglas activas)
Se eliminó `.allowEmptyShould(true)` de las 6 reglas previas y se agregaron 4 reglas explícitas de frontera:
1. `sharedShouldNotDependOnFeatureModules`: `shared` ↛ `auth`, `treasury`, `reporting`.
2. `domainLayerShouldNotDependOnSpringOrJpa`: `..domain..` ↛ `org.springframework..`, `jakarta.persistence..`.
3. `applicationLayerShouldNotDependOnWebOrInfrastructure`: `..application..` ↛ `..web..`, `..infrastructure..`.
4. `webLayerShouldNotDependOnInfrastructureLayer`: `..web..` ↛ `..infrastructure..`.
5. `authShouldNotDependOnTreasuryOrReporting`: `auth` ↛ `treasury`, `reporting`.
6. `treasuryShouldNotDependOnAuthInfrastructureOrWeb`: `treasury` ↛ `auth.infrastructure`, `auth.web`.
7. `treasuryDomainShouldNotDependOnAuth`: `treasury.domain` ↛ `auth`.
8. `restControllersShouldNotExposeJpaEntities`: ningún método público en `@RestController` expone `@Entity`.
9. `noFieldInjectionWithAutowired`: prohibido `@Autowired` en atributos (inyección exclusivamente por constructor).
10. `noCyclesBetweenSiblingPackages`: `0` ciclos entre módulos hermanos de `com.jafethsoft.*`.

---

## 2. Endpoints Implementados (`wave1-openapi-contract.md` §4 y §6)

Todos los endpoints bajo `/api/v1/egresos` devuelven `Cache-Control: no-store`, utilizan DTOs `record` y responden errores en `application/problem+json` (RFC 9457) con `timestamp` en `-05:00` (`America/Bogota`) y `correlationId`.

| Método y Ruta | Roles Autorizados (`@PreAuthorize`) | CSRF (`X-XSRF-TOKEN`) | Respuesta Exitosa | Errores RFC 9457 |
|---|---|---|---|---|
| `GET /api/v1/egresos/siguiente-numero-provisional` | `ADMIN`, `ACCOUNTANT`, `SELLER` | No | `200 OK` (`ProvisionalConsecutivoResponse`, sin bloqueo ni reserva) | `401`, `403` |
| `POST /api/v1/egresos` | `ADMIN`, `SELLER` (`ACCOUNTANT` → `403`) | **Obligatorio** | `201 Created` + `Location: /api/v1/egresos/{numero}` + `EgresoCreadoResponse` | `400`, `401`, `403`, `409` |
| `GET /api/v1/egresos` | `ADMIN`, `ACCOUNTANT`, `SELLER` | No | `200 OK` (`EgresoPageResponse` con `totalValorActivoVisual` y `totalValorActivoFormateado`) | `400`, `401`, `403` |
| `GET /api/v1/egresos/{numero}` | `ADMIN`, `ACCOUNTANT`, `SELLER` | No | `200 OK` (`EgresoResponse` con bloque `anulacion` si aplica) | `400`, `401`, `403`, `404` |
| `POST /api/v1/egresos/{numero}/anular` | **Exclusivamente `ADMIN`** (`ACCOUNTANT`/`SELLER` → `403`) | **Obligatorio** | `200 OK` (`EgresoResponse` actualizado en estado `ANULADO`) | `400`, `401`, `403`, `404`, `409` |

### Exclusiones explícitas del alcance `E4`
- **Inmutabilidad estructural (`ADR-003`, `TC-IMM-01`):** `EgresoController` **NO expone ningún endpoint `PUT`, `PATCH` ni `DELETE`**. Cualquier petición con esos verbos recibe `405 Method Not Allowed` (`type = https://jafethsoft.local/problems/method-not-allowed`) con cabecera `Allow`.
- **Recibo PDF (`GET /api/v1/egresos/{numero}/pdf`):** pertenece a la **Etapa `E5` (`com.jafethsoft.reporting`)**, que consumirá directamente el modelo puro `com.jafethsoft.treasury.domain.Egreso` sin acoplarse a `CajaMenorEntity`.

---

## 3. Reglas de Negocio y Controles de Seguridad (`ADR-003`, `ADR-007`, `ADR-008`, `DEC-IMPL-17`)

1. **Minimización de retención de bloqueos (`EgresoService`):**
   - En `crearEgreso`, todas las validaciones (`nombre`, `concepto`, `valor`, `numeroProvisionalMostrado`, `usuarioId`) y el cálculo de `letras` (`NumberToWordsService.convertir`) se ejecutan **antes** de adquirir el bloqueo pesimista `SELECT ... FOR UPDATE` en `control_consecutivos`. Si falla cualquier validación, `control_consecutivos` no se bloquea ni se incrementa.
   - En `anularEgreso`, el `motivo` (`5..500` caracteres tras `strip()`, sin control ISO) se valida **antes** de invocar `lockByNumeroForUpdate`.
2. **Precisión monetaria y protección anti-DoS (`ADR-008`, `DEC-IMPL-17`, `SEC-E4-01`):**
   - Almacenamiento exacto en `NUMERIC(14,2)` (`BigDecimal` escala `2`), rango `[1000.00, 999999999999.00]` y máximo `2` decimales (`scale <= 2`, sin truncamiento silencioso).
   - Comparación de rangos (`compareTo`) **antes** de `setScale(2, RoundingMode.UNNECESSARY)` para rechazar en `O(1)` exponentes extremos como `1E+50000000` sin expandir `BigInteger` (`SEC-E4-01`).
   - Presentación visual en DTOs vía `MoneyFormatter` (`HALF_UP`): `valorVisual`, `valorFormateado`, `totalValorActivoVisual` y `totalValorActivoFormateado` sin alterar jamás el `valor` exacto.
3. **Zona horaria `America/Bogota` (`-05:00`) y límites de consulta (`ADR-008`, `QA-E4-04`):**
   - Todas las marcas temporales se vinculan como `OffsetDateTime` en `TimeConfig.BOGOTA_ZONE` truncadas a microsegundos (`ChronoUnit.MICROS`).
   - El filtrado por fechas usa rango semiabierto `[fechaDesde 00:00:00-05:00, (fechaHasta + 1 día) 00:00:00-05:00)` con años acotados a `[1900, 9999]` y rechazo `400` si `fechaDesde > fechaHasta`.
   - En `anularEgreso`, `anuladoEn = max(ahora, locked.creadoEn())` garantiza el cumplimiento de `ck_caja_menor_anulado_en_valido` incluso ante un eventual desfase del reloj.
4. **Consultas 100 % parametrizadas y whitelist estricta (`DEC-IMPL-17`, `SEC-E4-02`, `QA-E4-02..04`):**
   - `EgresoSort` restringe `ORDER BY` a 6 valores cerrados mapeados mediante `EnumMap<EgresoSort, String>` con desempate determinista `cm.numero DESC`.
   - Búsqueda `nombre` (`ILIKE ... ESCAPE '\'`) escapa en orden estricto `\` → `%` → `_`, rechaza caracteres de control ISO antes de `strip()` y acota la longitud a `255` caracteres.
   - Recorte unificado con `strip()` en todo `treasury.domain` y `EgresoService` (consistencia total con `isBlank()` ante blancos Unicode `\u3000`, `\u2003`).
   - Cálculo de `totalPages` libre de overflow aritmético (`((totalElements - 1L) / size) + 1L` con saturación segura a `Integer.MAX_VALUE`).
   - Filtro por `estado` emite literal cerrado `'ACTIVO'` / `'ANULADO'` habilitando *Index-Only Scan* sobre `idx_caja_menor_activos_fecha` bajo aislamiento `Isolation.REPEATABLE_READ`.
5. **Concurrencia, inmutabilidad y auditoría sanitizada (`ADR-003`, `ADR-007`):**
   - `lockByNumeroForUpdate` ejecuta `SET LOCAL lock_timeout = '5s'` + `SELECT ... FOR UPDATE`; si ocurre contención o timeout (`PessimisticLockingFailureException` / `SQLSTATE 55P03`), `TreasuryExceptionHandler` responde `409 Conflict` (`business-conflict`, `Cache-Control: no-store`) sin filtrar SQL ni stack traces.
   - `trg_caja_menor_proteger_inmutabilidad` (`V2`) blinda los 9 campos originales y prohíbe re-anulación/reactivación (`SQLSTATE 23514`).
   - `TreasuryAuditLogger` emite `TREASURY_EVENT=EGRESO_CREATED` y `TREASURY_EVENT=EGRESO_ANNULLED` con sanitización anti-CRLF / anti-ISO-control y truncamiento a `64` caracteres.

---

## 4. Equivalencias y Mejoras Frente al Legado (`frm_cajamenor.vb` / `cajamenor`)

| Aspecto | Sistema Legado VB.NET (`frm_cajamenor.vb` + Access) | Sistema Modernizado (`com.jafethsoft.treasury` + PG 16) |
|---|---|---|
| **Consecutivo** | `MAX(numero) + 1` calculado en cliente WinForms (propenso a colisiones y duplicados en concurrencia). | `GET /siguiente-numero-provisional` informativo sin bloqueo + asignación atómica `SELECT ... FOR UPDATE` en `control_consecutivos` dentro de la misma transacción ACID (`ADR-007`); retorna `numeroCambioRespectoProvisional`. |
| **Inmutabilidad y eliminación** | Sin trigger ni prohibición de `UPDATE`/`DELETE` en Access; correcciones destructivas posibles. | Prohibición estructural de `PUT`/`PATCH`/`DELETE` (`405`), entidad sin setters inmutables, trigger `BEFORE UPDATE` (`SQLSTATE 23514`) y transición exclusiva `ACTIVO -> ANULADO` auditada solo por `ADMIN` (`ADR-003`). |
| **Valor monetario y letras** | `Double`/`Currency` + función `simbolos()` con errores ortográficos y tope reducido. | `NUMERIC(14,2)` exacto (`BigDecimal`), presentación `HALF_UP` (`MoneyFormatter`) y `NumberToWordsService` en español RAE hasta `999.999.999.999` (`ADR-008`). |
| **Seguridad SQL y autorización** | Concatenación de strings en `OleDbCommand` y control de acceso únicamente ocultando botones en UI. | `JdbcClient` 100 % parametrizado, whitelist `ORDER BY`, escape `ILIKE`, RBAC en backend (`@PreAuthorize`), CSRF SPA obligatorio y guardia `must_change_password`. |
| **Búsqueda y totales** | Consultas sin paginación ni totalización diferenciada de anulados. | Paginación `REPEATABLE_READ` determinista con `COALESCE(SUM(valor) FILTER (WHERE estado = 'ACTIVO'), 0.00)` (excluye anulados automáticamente). |

---

## 5. Cobertura de Pruebas (`E4.1` + `E4.2`)

### Verificado en `E4.1` (commit `9978342`, `mvn clean verify` aprobado por QA)
- **Unitarias Surefire:** `EgresoDomainTest` (`47`), `JdbcEgresoRepositoryAdapterTest` (`4`).
- **Integración real PostgreSQL `16.3` (`jafethsoft_test`, Failsafe):** `CajaMenorPersistenceIT` (`5`: `ddl-auto=validate`, `NUMERIC(14,2)` y offset `-05:00`, filtros/escape `ILIKE`/borde de medianoche/6 `sort`/`totalValorActivo`, `Propagation.MANDATORY` + anulación idempotente preservando 9 campos, concurrencia real `FOR UPDATE` entre 2 transacciones y trigger `SQLSTATE 23514`).

### Verificado en `E4.2` (`mvn clean verify` — `BUILD SUCCESS` en `01:17 min`, Oracle JDK `21.0.6`, PostgreSQL `16.3` `jafethsoft_test`: `280/280` Surefire + `34/34` Failsafe = **`314/314` OK**)
- **Suites unitarias y arquitectura Surefire (`E4.2` + regresión `E4.1`):**
  - `EgresoServiceTest` (`7/7` OK — provisional, creación nominal con orden estricto `letras` → `lockAndIncrement` → `insert`, cambio de consecutivo y `1500.50`, validaciones previas al bloqueo con `0` llamadas a lock/insert, listado y detalle `400`/`404`, anulación nominal + ajuste de clock skew + auditoría, y rechazos `400`/`404`/`409`).
  - `TreasuryAuditLoggerTest` (`2/2` OK — `EGRESO_CREATED`, `EGRESO_ANNULLED`, sanitización CRLF/ISO-control/Unicode y truncamiento a `64` chars).
  - `ModularArchitectureTest` (`10/10` OK — cierre formal de **`AUD-E3-05`**: `0` `.allowEmptyShould(true)` y `4` reglas nuevas de frontera).
  - `EgresoControllerWebMvcTest` (`6/6` OK — `@WebMvcTest` + `SecurityConfig` + `FixedClockTestConfig`: matriz RBAC completa `4` identidades × `5` endpoints, guardia `must_change_password`, CSRF obligatorio, inmutabilidad `PUT`/`PATCH`/`DELETE` → `405` `TC-IMM-01`, validaciones `400`/`404`/`409` incluyendo `1E+50000000`, `valor: 1500.50` / `valorVisual: 1501` / `"$ 1.501"`, y `CannotAcquireLockException` → `409` sin fuga SQL).
  - Regresión `EgresoDomainTest` (`47/47` OK), `JdbcEgresoRepositoryAdapterTest` (`4/4` OK), `CajaMenorPersistenceIT` (`5/5` OK) y todas las suites `auth`/`shared` (`233/233` OK).
- **Auditoría independiente `qa-security` (`security-findings.md` §15):** dictamen **`GO — SUBTAREA E4.2 APROBADA`** (`0` Críticos, `0` Altos, `0` Medios; `AUD-E3-05` cerrado y verificado; `DOC-E4-05` sincronizado aquí).
- **Pendiente de Subtarea `E4.3`:** pruebas de integración end-to-end sobre Tomcat real + PostgreSQL `16.3` (`*IT.java` de matriz RBAC real, concurrencia HTTP de `20` hilos en creación, anulación concurrente `409`, rechazo `"  1234  "` sin mocks y expulsión `activo = false` sobre `/api/v1/egresos`).

---

## 6. Matriz de Trazabilidad del Módulo `treasury`

| Requisito / Decisión | Implementación Real | Pruebas Asociadas | Estado (`2026-12-07`) |
|---|---|---|---|
| `ADR-001`, `AUD-E3-05`: Pureza de dominio, desacoplamiento `treasury` ↔ `auth` y fronteras ArchUnit | `treasury.domain.*`, `CajaMenorEntity`, `JdbcEgresoRepositoryAdapter`, `ModularArchitectureTest` (`10` reglas) | `ModularArchitectureTest` (`10/10` OK) | **Completado y aprobado por QA (`E4.1` + `E4.2`, §15)** |
| `ADR-007` (`TC-CON-01..03`): Consecutivo provisional sin bloqueo + asignación atómica `FOR UPDATE` | `EgresoService.consultarSiguienteNumeroProvisional`, `EgresoService.crearEgreso`, `EgresoController` | `EgresoServiceTest` (`7/7`), `EgresoControllerWebMvcTest` (`6/6`) *(IT concurrencia HTTP 20 hilos en `E4.3`)* | **Aprobado en `E4.2` (`GO` §15; IT en `E4.3`)** |
| `ADR-008`, `DEC-IMPL-17` (`TC-MON-01`, `TC-MON-03`, `SEC-E4-01`): Precisión `NUMERIC(14,2)`, `HALF_UP`, letras RAE y `America/Bogota` | `NuevoEgresoData`, `EgresoService`, `EgresoResponse`, `EgresoCreadoResponse`, `EgresoPageResponse`, `JdbcEgresoRepositoryAdapter` | `EgresoDomainTest` (`47/47`), `EgresoServiceTest` (`7/7`), `CajaMenorPersistenceIT` (`5/5`), `EgresoControllerWebMvcTest` (`6/6`) | **Aprobado en `E4.1` + `E4.2` (`GO` §15)** |
| `ADR-003`, `DEC-IMPL-17` (`TC-IMM-01`, `QA-E4-02`): Inmutabilidad estructural (`0` `PUT`/`PATCH`/`DELETE`), trigger `V2` y anulación auditada solo `ADMIN` | `EgresoController`, `EgresoService.anularEgreso`, `TreasuryExceptionHandler`, `AnulacionInfo`, `JdbcEgresoRepositoryAdapter`, `V2__create_caja_menor.sql` | `EgresoDomainTest`, `JdbcEgresoRepositoryAdapterTest`, `CajaMenorPersistenceIT`, `EgresoServiceTest`, `EgresoControllerWebMvcTest` | **Aprobado en `E4.1` + `E4.2` (`GO` §15; IT concurrencia en `E4.3`)** |
| `DEC-IMPL-17`, `SEC-E4-02`, `QA-E4-03`, `QA-E4-04`: Listado paginado `REPEATABLE_READ`, whitelist `ORDER BY`, escape `ILIKE`, rango fechas `[1900..9999]` y auditoría anti-CRLF | `EgresoFiltro`, `EgresoSort`, `JdbcEgresoRepositoryAdapter`, `TreasuryAuditLogger` | `EgresoDomainTest`, `JdbcEgresoRepositoryAdapterTest`, `CajaMenorPersistenceIT`, `TreasuryAuditLoggerTest` (`2/2`), `EgresoControllerWebMvcTest` | **Aprobado en `E4.1` + `E4.2` (`GO` §15)** |
