# Matriz de Regresión y Equivalencia Funcional — Ola 1 (Piloto): JafethSoft Web

**Responsable independiente:** Especialista de QA y Seguridad (`qa-security`)  
**Fecha de creación / última actualización:** `2026-12-09` *(cierre del Gate `E4.4` sobre commit `6023c93` en rama `feat/wave1-e4-backend-treasury`)*  
**Estado global de Ola 1:** **`E1`–`E3` aprobadas e integradas en `main` (`37fedb6`); Etapa `E4` (`E4.1` `9978342`, `E4.2` `525e9ae`, `E4.3` `6023c93`, Gate `E4.4`) COMPLETADA Y APROBADA POR QA (`GO` §17, `322/322` OK en Tomcat `11.0.27` + PostgreSQL `16.3`, `187` deps `0` AGPL; pendiente commit documental `E4.4` y `merge --no-ff` a `main`); Etapas `E5`–`E8` pendientes y NO iniciadas.**  
**Referencias vinculantes:**
- [legacy-vs-target-rules-matrix.md](../analysis/legacy-vs-target-rules-matrix.md) (`CMP-01` a `CMP-21`)
- [test-plan.md](test-plan.md) (`TC-DB`, `TC-CON`, `TC-MON`, `TC-NTW`, `TC-AUTH`, `TC-RBAC`, `TC-IMM`, `TC-PDF`, `TC-UI`, `TC-SEC`)
- [security-findings.md](security-findings.md) (§1–§17)
- [wave1-openapi-contract.md](../implementation/wave1-openapi-contract.md) (§1–§6)
- [module-auth.md](../implementation/module-auth.md) y [module-treasury.md](../implementation/module-treasury.md)

---

## 1. Resumen Cuantitativo de Cobertura Ola 1 (`2026-12-09`)

| Bloque de Regresión | Etapas | Casos Totales | Aprobados (`E1`–`E4`) | Parciales (pendiente `E5`/`E6`/`E7`/`E8`) | Pendientes | Evidencia Consolidada (`322/322` OK) |
|---|---|---:|---:|---:|---:|---|
| `TC-DB` (PostgreSQL `16.3` + Flyway `V1`/`V2`) | `E1` | 6 | 6 | 0 | 0 | `FlywaySecurityConfigTest` (`22`), `ApplicationContextAndFlywayIT` (`2`), `CajaMenorPersistenceIT` (`5`), `UsuarioPersistenceIT` (`5`) |
| `TC-CON` (Consecutivos provisional vs atómico) | `E2`/`E4`/`E7` | 4 | 3 | 1 (`TC-CON-04` UI `E7`) | 0 | `ConsecutiveServiceTest` (`9`), `ConsecutiveServiceIT` (`5`), `EgresoServiceTest` (`7`), `EgresoConcurrencyIT` (`3`) |
| `TC-MON` / `TC-NTW` (COP, `HALF_UP`, `America/Bogota`, letras RAE, ArchUnit) | `E2`/`E4` | 7 | 7 | 0 | 0 | `MoneyFormatterTest` (`25`), `NumberToWordsServiceTest` (`56`), `BogotaTimeAndPrecisionIT` (`2`), `ModularArchitectureTest` (`10`), `EgresoDomainTest` (`47`), `EgresoSecurityAndFlowIT` (`5`) |
| `TC-AUTH` (Autenticación, `Argon2id`, sesión, fuerza bruta, `must_change_password`) | `E3`/`E6` | 5 | 4 | 1 (`TC-AUTH-02` UI `E6`) | 0 | `AdminBootstrapServiceTest` (`29`), `AuthServiceTest` (`13`), `AuthControllerWebMvcTest` (`9`), `BruteForceAndRateLimitIT` (`4`), `AuthFlowSecurityIT` (`7`), `AdminBootstrapRunnerIT` (`2`), `AuthEndpointsSmokeIT` (`2`) |
| `TC-RBAC` (Matriz de roles en `/api/v1/egresos/**`) | `E4` | 4 | 4 | 0 | 0 | `EgresoControllerWebMvcTest` (`6`), `EgresoSecurityAndFlowIT` (`5`) |
| `TC-IMM` (Inmutabilidad estructural y anulación auditada) | `E4` | 5 | 5 | 0 | 0 | `CajaMenorPersistenceIT` (`5`), `EgresoServiceTest` (`7`), `EgresoControllerWebMvcTest` (`6`), `EgresoSecurityAndFlowIT` (`5`), `EgresoConcurrencyIT` (`3`) |
| `TC-SEC` (OWASP Top 10 / ASVS transversales) | `E2`–`E8` | 8 | 5 | 3 (`TC-SEC-04/05/08` en `E5`–`E8`) | 0 | `EgresoSecurityAndFlowIT` (`5`), `AuthFlowSecurityIT` (`7`), `BruteForceAndRateLimitIT` (`4`), `GlobalExceptionHandlerTest` (`12`), `THIRD-PARTY.txt` (`0` AGPL) |
| `TC-PDF` (`recibo_egreso.jrxml` activo/anulado) | `E5`/`E8` | 5 | 0 | 0 | 5 | **Pendiente — Etapa `E5` (`reporting`) y `PD-03` (`E8`)** |
| `TC-UI` (Frontend Shell + Caja Menor React) | `E6`/`E7` | 5 | 0 | 0 | 5 | **Pendiente — Etapas `E6` y `E7` (`frontend`)** |

---

## 2. Matriz Detallada de Equivalencia Legado vs. Nuevo y Regresión (`E1`–`E4`)

### 2.1 Base de Datos, Migración Estructural y Reglas de Integridad (`TC-DB`)

| Caso | Legado VB.NET / Access (`CMP`) | Equivalente Modernizado Verificado | Suite(s) Automatizada(s) | Estado (`2026-12-09`) |
|---|---|---|---|---|
| `TC-DB-01` | `jafeth.mdb` con 165 filas huérfanas (`CMP-01`) | Migraciones Flyway `V1` + `V2` limpias e idempotentes en PG `16.3`; 0 datos históricos migrados, 3 perfiles sembrados, 0 contraseñas en SQL | `FlywaySecurityConfigTest` (`22`), `ApplicationContextAndFlywayIT` (`2`) | **Aprobado (`E1`–`E4`)** |
| `TC-DB-02` | `frm_cajamenor.vb:691` validaba `>= 1000` solo en `LostFocus` (`CMP-16`) | `CHECK (valor >= 1000.00)` en `V2__create_caja_menor.sql` (`SQLSTATE 23514`) | `CajaMenorPersistenceIT`, `EgresoSecurityAndFlowIT` | **Aprobado (`E1`–`E4`)** |
| `TC-DB-03` | `cajamenor.numero` / `usuarios.codigo` sin garantías concurrentes (`CMP-04`) | `UNIQUE (numero)` en `caja_menor` y `UNIQUE (codigo)` en `usuarios` (`SQLSTATE 23505`) | `UsuarioPersistenceIT` (`5`), `CajaMenorPersistenceIT` (`5`) | **Aprobado (`E1`–`E4`)** |
| `TC-DB-04` | `frm_cajamenor.vb:702` cambiaba estado sin auditoría ni trigger (`CMP-07`) | `CHECK` bidireccional `ACTIVO`/`ANULADO` + trigger `trg_caja_menor_proteger_inmutabilidad` (`SQLSTATE 23514`) | `CajaMenorPersistenceIT` (`5`) | **Aprobado (`E1`–`E4`)** |
| `TC-DB-05` | Relaciones con `DELETE CASCADE` en Access (`CMP-06`) | FKs `ON DELETE RESTRICT` en `created_by`/`anulado_por`/`perfil_id`; `0` `ON DELETE CASCADE` | Validación `E1` + `UsuarioPersistenceIT` | **Aprobado (`E1`–`E4`)** |
| `TC-DB-06` | `Double`/`Currency` + fechas Windows (`CMP-11`) | `NUMERIC(14,2)`, `TIMESTAMPTZ`, índices `(fecha DESC, estado)` / parcial `ACTIVO`, `clean-disabled: true` literal fuera de `test` | `FlywaySecurityConfigTest` (`22`), `CajaMenorPersistenceIT` (`5`) | **Aprobado (`E1`–`E4`)** |

### 2.2 Consecutivos, Moneda COP, Zona Horaria, Letras y Arquitectura (`TC-CON`, `TC-MON`, `TC-NTW`)

| Caso | Legado VB.NET / Access (`CMP`) | Equivalente Modernizado Verificado | Suite(s) Automatizada(s) | Estado (`2026-12-09`) |
|---|---|---|---|---|
| `TC-CON-01` | `frm_cajamenor.vb:12` calculaba `MAX(VAL(numero)) + 1` en UI (`CMP-04`) | `GET /api/v1/egresos/siguiente-numero-provisional` retorna `ultimo_numero + 1` sin bloquear ni incrementar `control_consecutivos` | `ConsecutiveServiceTest`, `EgresoServiceTest`, `EgresoConcurrencyIT` (`L125-144`) | **Aprobado (`E2`, `E4`)** |
| `TC-CON-02` | Colisión/duplicado en guardado simultáneo WinForms (`CMP-04`) | `SELECT ... FOR UPDATE` en `control_consecutivos`; **20 hilos HTTP simultáneos** → `{1..20}` contiguo sin duplicados ni huecos | `ConsecutiveServiceIT` (`5`), `EgresoConcurrencyIT` (`L173-237`) | **Aprobado (`E2`, `E4`)** |
| `TC-CON-03` | Sin transacciones `OleDbTransaction` (`CMP-10`) | Rollback `@Transactional` revierte incremento en `control_consecutivos` sin huecos fantasma | `ConsecutiveServiceIT` (`5`) | **Aprobado (`E2`)** |
| `TC-CON-04` | Sin detección de cambio de consecutivo entre usuarios (`CMP-04`) | Backend detecta cambio entre provisional mostrado y definitivo (`numeroCambioRespectoProvisional = true`). *Aviso visual en UI pendiente en `E7`* | `EgresoServiceTest`, `EgresoConcurrencyIT` (`L145-170`) | **Aprobado backend (`E4`) — Parcial UI (`E7`)** |
| `TC-MON-01` | Montos en `Long`/texto sin política consistente de redondeo (`CMP-11`) | Almacenamiento exacto `NUMERIC(14,2)` intacto en PG + presentación `HALF_UP` (`1002.50 -> 1003 "$ 1.003"`, descartando `HALF_EVEN`) | `MoneyFormatterTest` (`25`), `BogotaTimeAndPrecisionIT` (`2`), `EgresoSecurityAndFlowIT` (`L384-415`) | **Aprobado (`E2`, `E4`)** |
| `TC-MON-02` | Validación `>= 1000` solo en `LostFocus` (`CMP-16`) | Rechazo `400` para `-100`, `0`, `999`, `999.99`, `1500.555`, `> 999999999999.00`, `1e50000000` (`SEC-E4-01`); `201` desde `1000.00` | `EgresoDomainTest` (`47`), `EgresoServiceTest`, `EgresoSecurityAndFlowIT` (`L354-416`) | **Aprobado (`E4`)** |
| `TC-MON-03` | `Now`/`DateValue()` + `AddHours(5)` dependiente de Windows (`CMP-11`) | Rango semiabierto `[inicio, fin)` en `America/Bogota` (`-05:00`) verificado en borde `23:30-05:00` vs `00:15-05:00` | `BogotaTimeAndPrecisionIT` (`2`), `CajaMenorPersistenceIT`, `EgresoSecurityAndFlowIT` (`L419-550`) | **Aprobado (`E2`, `E4`)** |
| `TC-NTW-01..03` | `simbolos()` duplicado con errores (`DOCIENTOS`, `VENTI`, `ONCEMIL`, fallo `< 1000` y `>= 100M`) (`CMP-18`) | `NumberToWordsService` RAE en español hasta `999.999.999.999`, consistente con `HALF_UP` | `NumberToWordsServiceTest` (`56`), `EgresoServiceTest`, `EgresoSecurityAndFlowIT` | **Aprobado (`E2`, `E4`)** |
| `TC-NTW-04` | Monolito acoplado con estado global mutable `mdl_principal` (`CMP-10`) | `ModularArchitectureTest` (`10/10` reglas sin `allowEmptyShould(true)`, cierre `AUD-E3-05`: `shared`/`auth`/`treasury`, capas puras, `0` `@Entity` en REST, `0` ciclos) | `ModularArchitectureTest` (`10/10`) | **Aprobado (`E2`, `E4.2`)** |

### 2.3 Autenticación, Sesiones y Protección contra Fuerza Bruta (`TC-AUTH`)

| Caso | Legado VB.NET / Access (`CMP`) | Equivalente Modernizado Verificado | Suite(s) Automatizada(s) | Estado (`2026-12-09`) |
|---|---|---|---|---|
| `TC-AUTH-01` | Usuarios/claves fijos en `jafeth.mdb` (`CMP-09`) | `AdminBootstrapRunner` condicional (`COUNT(*)=0`), `pg_advisory_xact_lock` (8 hilos), *fail-fast* (`>= 12` chars), `0` secretos en Git | `AdminBootstrapServiceTest` (`29`), `AdminBootstrapRunnerIT` (`2`), `BruteForceAndRateLimitIT` | **Aprobado (`E3`)** |
| `TC-AUTH-02` | Sin cambio obligatorio de contraseña inicial (`CMP-09`) | Guardia `403 password-change-required` en los 5 endpoints de `/api/v1/egresos/**` + `POST /api/v1/auth/change-password` (`204`, rotación preservando `8h`, revocación otras sesiones). *Flujo visual pendiente en `E6`* | `AuthFlowSecurityIT` (`7`), `EgresoSecurityAndFlowIT` (`L206-229`) | **Aprobado backend (`E3`, `E4`) — Parcial UI (`E6`)** |
| `TC-AUTH-03` | `frm_controlacceso` enumeraba usuario al salir de `txt_codigo` (`CMP-09`) | `401 authentication-failed` idéntico 4 vías + `DUMMY_PASSWORD_HASH` `Argon2id` | `AuthServiceTest` (`13`), `BruteForceAndRateLimitIT` (`4`) | **Aprobado (`E3`)** |
| `TC-AUTH-04` | `CANTINTENTO` declarado sin uso (`CMP-09`) | Bloqueo `5` fallos / `15m` concurrente (`12` hilos) + auto-desbloqueo `+15m01s` + rate limit IP `20/15m` (`429`) anti-spoofing | `BruteForceAndRateLimitIT` (`4`), `AuthControllerWebMvcTest` (`9`) | **Aprobado (`E3`)** |
| `TC-AUTH-05` | Variable global mutable de sesión en `mdl_principal` (`CMP-09`) | Cookie `JSESSIONID` `HttpOnly`/`SameSite=Lax`/`Secure` (`prod`), rotación `changeSessionId()`, expiración `30m`/`8h`, expulsión inmediata `activo = FALSE` y `logout` | `AuthFlowSecurityIT` (`7`), `ActiveUserSessionRegistryTest` (`5`), `EgresoSecurityAndFlowIT` (`L231-261`) | **Aprobado (`E3`, `E4`)** |

### 2.4 RBAC, Inmutabilidad, Anulación y Seguridad Web en Caja Menor (`TC-RBAC`, `TC-IMM`, `TC-SEC`)

| Caso | Legado VB.NET / Access (`CMP`) | Equivalente Modernizado Verificado | Suite(s) Automatizada(s) | Estado (`2026-12-09`) |
|---|---|---|---|---|
| `TC-RBAC-01..04` | `frm_cajamenor.vb` sin control de rol real; cualquiera creaba o anulaba (`CMP-05`) | Backend `@PreAuthorize`: Anónimo (`401`), `02 Contador` (solo `GET`, `403` crear/anular), `03 Vendedor` (`GET` + `201` crear, `403` anular), `01 Administrador` (todos) | `EgresoControllerWebMvcTest` (`6`), `EgresoSecurityAndFlowIT` (`L124-205`) | **Aprobado (`E4.2`, `E4.3`)** |
| `TC-IMM-01` | Sin prohibición de mutaciones/borrados directos en BD (`CMP-06`) | Cero endpoints `PUT`/`PATCH`/`DELETE` → `405 method-not-allowed` + cabecera `Allow` en `/api/v1/egresos` y `/api/v1/egresos/{n}` | `EgresoControllerWebMvcTest` (`6`), `EgresoSecurityAndFlowIT` (`L280-287`) | **Aprobado (`E4.2`, `E4.3`)** |
| `TC-IMM-02` | `frm_cajamenor.vb:702` anulaba sin guardar usuario/fecha/motivo (`CMP-07`) | Snapshot directo en PG confirma `9` campos originales intactos + `estado = ANULADO`, `anulado_por`, `anulado_en >= created_at` (`-05:00`) y `motivo_anulacion` | `CajaMenorPersistenceIT` (`5`), `EgresoSecurityAndFlowIT` (`L314-344`) | **Aprobado (`E4.1`, `E4.3`)** |
| `TC-IMM-03` | No exigía motivo de anulación (`CMP-07`) | `400 validation-error` ante motivo vacío, `< 5` chars (incl. `"  1234  "` sin mocks), `> 500` chars, Unicode blank o control ISO | `EgresoDomainTest` (`47`), `EgresoServiceTest`, `EgresoSecurityAndFlowIT` (`L289-302`) | **Aprobado (`E4.1`–`E4.3`)** |
| `TC-IMM-04` | Permitía re-anular sin control ni concurrencia (`CMP-07`) | Re-anulación secuencial → `409 Conflict`; **8 hilos `ADMIN` simultáneos** (`SET LOCAL lock_timeout='5s'` + `FOR UPDATE`) → `1` `200 OK` + `7` `409 Conflict` + `0` `500` | `CajaMenorPersistenceIT`, `EgresoSecurityAndFlowIT` (`L345-350`), `EgresoConcurrencyIT` (`L240-337`) | **Aprobado (`E4.1`, `E4.3`)** |
| `TC-IMM-05` | Sin manejo uniforme de registro inexistente | `GET`/`POST anular` sobre `numero` inexistente → `404 resource-not-found`; `numero <= 0` → `400 validation-error` | `EgresoControllerWebMvcTest`, `EgresoSecurityAndFlowIT` (`L304-312`, `L621`) | **Aprobado (`E4.2`, `E4.3`)** |
| `TC-SEC-01` | Control de acceso solo ocultando botones en WinForms (`CMP-05`) | Enforcement real en Spring Security (`@PreAuthorize` + `MustChangePasswordGuardFilter` + expulsión inmediata `activo = FALSE`) | `AuthFlowSecurityIT`, `EgresoSecurityAndFlowIT` | **Aprobado (`E3`, `E4`)** |
| `TC-SEC-02` | N/A en WinForms; crítico en SPA con cookie (`ADR-010`) | CSRF `X-XSRF-TOKEN` obligatorio en todos los `POST` (`auth` y `treasury`) + defensa CWE-436 (`%XX`) | `AuthControllerWebMvcTest`, `AuthEndpointsSmokeIT`, `EgresoSecurityAndFlowIT` (`L558-590`) | **Aprobado (`E3`, `E4`)** |
| `TC-SEC-03` | 48 sentencias SQL Injection concatenadas en VB.NET (`CMP-10`) | `JdbcClient` 100 % parametrizado, whitelist `EnumMap` `ORDER BY`, escape `ILIKE` (`\`, `%`, `_`), rechazo `%00` (`400`, nunca `500`) y sanitización anti-CRLF en logs | `JdbcEgresoRepositoryAdapterTest`, `TreasuryAuditLoggerTest`, `CajaMenorPersistenceIT`, `EgresoSecurityAndFlowIT` (`L591-611`) | **Aprobado (`E3`, `E4`)** |
| `TC-SEC-04` | Sin sanitización de texto en UI ni reportes | Backend devuelve XSS literal con `X-Content-Type-Options: nosniff`; PDF con `markup="none"` en 16/16 `textField` (`JasperReciboEgresoRendererTest`). *Verificación React (0 `dangerouslySetInnerHTML`) pendiente en `E6`/`E7`* | `EgresoSecurityAndFlowIT` (`L612-619`), `JasperReciboEgresoRendererTest` | **Aprobado backend/PDF (`E4`, `E5`) — pendiente UI (`E6`/`E7`)** |
| `TC-SEC-05` | Contraseñas reversibles `+127` en `jafeth.mdb` (`CMP-09`) | `0` secretos en Git/código/YAML backend. *Revisión de bundle `dist/` y `localStorage` pendiente en `E6`/`E7`* | Auditorías `E1`–`E4` | **Parcial backend (`E1`–`E4`) — pendiente `E6`–`E8`** |
| `TC-SEC-06` | N/A en escritorio | Headers `nosniff`/`DENY`/`no-referrer`/`no-store`, CORS *fail-closed*, Actuator `health` sin detalles, Swagger `false` en `prod` | `AuthSecurityYamlConfigTest` (`8`), `SecurityConfigCorsValidationTest` (`6`), `AuthFlowSecurityIT`, `EgresoSecurityAndFlowIT` | **Aprobado (`E3`, `E4`)** |
| `TC-SEC-07` | Excepciones OLE DB / WinForms sin control | RFC 9457 (`application/problem+json`) sin stack traces ni SQL en `400`/`401`/`403`/`404`/`405`/`409`/`429` (`0` `500` indebidos) | `GlobalExceptionHandlerTest` (`12`), `AuthControllerWebMvcTest`, `EgresoControllerWebMvcTest`, `EgresoSecurityAndFlowIT` (`L635-655`) | **Aprobado (`E2`–`E4`)** |
| `TC-SEC-08` | Dependencia propietaria Crystal Reports / COM | Auditoría fresca `E5.3` (`2026-12-10`): `THIRD-PARTY.txt` y `dependency-tree.txt` (`187` artefactos, `0` AGPL, `0` `itext`/`lowagie`) + fuentes oficiales `Liberation Sans` v2.1.5 (SIL OFL 1.1) y `Liberation Sans Narrow` v1.07.6 (GPL-2.0 con Font Exception §1(a)); `0` nuevas deps Maven en `E5`. *Revalidación frontend y SCA CVEs en `E8`* | Auditoría `E5.3` (`2026-12-10`, `GO` §20) | **Aprobado `E1`–`E5` — revalidar frontend/SCA en `E8`** |

### 2.5 Reportes PDF (`TC-PDF` — Etapa `E5`, `reporting`)

| Caso | Legado VB.NET / Crystal (`CMP`) | Equivalente Modernizado Verificado | Suite(s) Automatizada(s) | Estado (`2026-12-10`) |
|---|---|---|---|---|
| `TC-PDF-01..04` | `rpt_egreso.rpt` / `frm_rpt_egreso.vb` (SQL concatenado, imprimía anulados sin marca, datos emisor fijos, fuentes Windows, `CanGrow=False`) (`CMP-19`, `ADR-004`) | `reports/templates/recibo_egreso.jrxml` (JRXML 7.1.1, `0 <queryString>`) + Font Extensions Liberation (`100 %` embebidas, `0` `Helvetica`) + `ReciboEgresoPdfService` + `GET /api/v1/egresos/{numero}/pdf`: `ACTIVO` y `ANULADO` (`DOCUMENTO ANULADO`, marca diagonal PNG en `<background>` + auditoría completa), `HALF_UP` sin mutar BD, `America/Bogota` con JVM en `UTC`, render visual 150 DPI (`PDFRenderer`), RBAC 3 roles + `must_change_password`/CWE-436 + `activo=false`, cabeceras `DEC-IMPL-18` (`SAMEORIGIN`+`CSP` solo en PDF vs `DENY` en JSON), RFC 9457 negativos y concurrencia `12` hilos | `ReciboEgresoTemplateTest` (`3`), `ReciboEgresoPdfServiceTest` (`4`), `JasperReciboEgresoRendererTest` (`3`), `ReciboEgresoPdfControllerWebMvcTest` (`4`), `CompanyConfigPersistenceIT` (`1`), `ReciboEgresoPdfIT` (`5`), `ModularArchitectureTest` (`13`) | **Aprobado (`E5.1`–`E5.3`, `GO` §20)** |
| `TC-PDF-05` | Paridad visual fina contra impresión física / logo oficial (`PD-03`) | Plantilla parametrizable lista para ajuste fino de papel/márgenes/logo oficial sin cambios en Java | Cierre visual `PD-03` | **Pendiente de insumos `PD-03` (`E8`)** |

### 2.6 Interfaz Web Pendiente de Olas Posteriores de Ola 1 (`E6`–`E8`)

| Caso | Legado VB.NET (`CMP`) | Equivalente Modernizado Planificado | Etapa Destino | Estado (`2026-12-10`) |
|---|---|---|---|---|
| `TC-UI-01..05` | `frm_controlacceso`, `frm_esc`, `frm_cajamenor`, `frm_consultas`, `Class1.vb` (`CMP-21`) | SPA React + Vite + TypeScript + Bootstrap 5 (login, menú por rol, listado paginado, creación con provisional, detalle inmutable, modal anulación Admin, banner `DOCUMENTO ANULADO`, visor PDF, WCAG 2.2 AA) | **`E6` (Shell) y `E7` (Caja Menor)** | **Pendiente** |

---

## 3. Verificación Permanente de Integridad del Sistema Legado

- **Directorio `legacy-vbnet/`:** `0` modificaciones en todas las etapas (`E0`–`E5.3`).
- **SHA-256 verificado de `legacy-vbnet/jafeth.mdb`:** `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B` *(idéntico a la línea base de Fase 1)*.
