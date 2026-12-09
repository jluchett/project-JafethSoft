# Estrategia de Pruebas y Seguridad — Ola 1 (Piloto)

**Responsable de ejecución independiente:** `qa-security`  
**Coordinación:** `migration-architect`  
**Fecha:** 2026-12-09 *(actualizada al cerrar el Gate `E4 → E5/E7` con auditoría independiente QA `GO` §17 sobre commit `6023c93`)*
**Estado:** **EN EJECUCIÓN SUPERVISADA (`E0`–`E3` aprobadas e integradas en `main` `37fedb6`; Etapa `E4` `treasury` completada y aprobada por auditoría independiente QA `GO` §17 en `feat/wave1-e4-backend-treasury` [`E4.1`: `9978342`, `E4.2`: `525e9ae`, `E4.3`: `6023c93`, Gate `E4.4`: `322/322` OK en Tomcat `11.0.27` + PG `16.3`, `187` deps `0` AGPL], pendiente aprobación de commit documental `E4.4` y merge a `main`; `E5`–`E8` pendientes y NO iniciadas)**

---

## 1. Principios de Aseguramiento de Calidad

1. **Independencia de verificación:** `qa-security` diseña escenarios adversos, revisa suites de los agentes implementadores y ejecuta validaciones independientes antes de cerrar cada etapa.
2. **Prohibido validar cascarones visuales (*Anti-UI-Only*):** Ninguna historia de usuario se marca `probado` si no se valida integralmente su flujo UI + API + persistencia PostgreSQL + PDF (cuando aplique).
3. **PostgreSQL real para persistencia y concurrencia:** Las pruebas de migraciones Flyway, restricciones `CHECK`/`UNIQUE`/`FK`, bloqueos `SELECT ... FOR UPDATE` y zona horaria `America/Bogota` se ejecutan exclusivamente contra PostgreSQL 16 (nunca sustituidas por H2 en memoria).
4. **Evidencia reproducible:** Toda prueba debe dejar comando ejecutado, resultado exacto y cobertura de escenarios positivos, negativos, límite y de seguridad.

---

## 2. Pirámide de Pruebas de la Ola 1

| Nivel | Alcance | Herramientas fijadas (`ADR-011` / `DEC-IMPL-13`) | Responsable |
|---|---|---|---|
| **1. Pruebas Unitarias** | `MoneyFormatter`, `NumberToWordsService`, validadores de dominio (`auth` y `treasury.domain`), `AdminBootstrapService`, `AuthService`, `LoginRateLimitService`, `ActiveUserSessionRegistry`, `SecurityAuditLogger`, `EgresoService`, `TreasuryAuditLogger`, `JdbcEgresoRepositoryAdapter` y helpers TypeScript (`E6`). | JUnit 5 + Mockito + AssertJ (`Spring Boot 4.1.3` / `backend` — **activo**); Vitest (`frontend` — *pendiente `E6`*). | `backend-java` / `frontend-uiux` (revisado por `qa-security`) |
| **2. Pruebas de Arquitectura** | Fronteras del monolito modular (`shared` aislado, `..domain..` sin Spring/JPA, `..application..` sin `..web..`/`..infrastructure..`, `..web..` sin `..infrastructure..`, `auth` ↛ `treasury`/`reporting`, `treasury` ↛ `auth.infrastructure`/`auth.web`, `treasury.domain` ↛ `auth`, controladores sin `@Entity`, 0 `@Autowired` en campo, 0 ciclos). | ArchUnit `1.5.1` (`ModularArchitectureTest` `10/10` sin `.allowEmptyShould(true)` — **activo**, `AUD-E3-05` cerrado). | `backend-java` + `migration-architect` |
| **3. Pruebas de Integración BD y Concurrencia** | Migraciones Flyway `12.4.0` desde cero, restricciones `PK`/`FK`/`UNIQUE`/`CHECK`, `ConsecutiveService` multi-hilo (`SELECT FOR UPDATE`), rollback sin huecos, `America/Bogota`, persistencia `V1` (`usuarios`/`perfiles`) y `V2` (`caja_menor` + trigger de inmutabilidad), concurrencia de fuerza bruta (`E3.3`) y concurrencia HTTP real de creación (`20` hilos) y anulación (`8` hilos) en `treasury` (`E4.1`/`E4.3`). | Spring Boot Test + Failsafe + PostgreSQL `16.3` nativo (`jafethsoft_test` con `SafeTestFlywayCleanGuard` — **activo**). | `backend-java` + `database-specialist` + `qa-security` |
| **4. Pruebas de API y Seguridad** | Matriz RBAC (`ADMIN`, `ACCOUNTANT`, `SELLER`, anónimo), inmutabilidad (`PUT`/`PATCH`/`DELETE`), fuerza bruta, anti-enumeración, `must_change_password`, `ProblemDetail` RFC 9457 (`TC-SEC-07`), headers HTTP, CSRF SPA, CWE-436 (`SEC-E3-05`), CORS. | `@WebMvcTest` + `spring-boot-starter-security-test` (`7.1.3`) + `RestClient`/`HttpClient` sobre Tomcat 11 (`RANDOM_PORT`) + auditoría OWASP ASVS (**activo**). | `qa-security` + `backend-java` |
| **5. Pruebas de Reportes PDF** | Compilación JRXML, generación de PDF para egreso `ACTIVO` y `ANULADO`, extracción de texto (redondeo COP sin decimales, `DOCUMENTO ANULADO`, marca `ANULADO`, bloque auditoría), fuentes embebidas y ausencia de errores de render. | JasperReports `7.1.1` + OpenPDF `3.x` + Apache PDFBox `3.0.8` (*smoke activo en `E2.1`; pruebas `recibo_egreso.jrxml` pendientes `E5`*) + inspección visual (`PD-03`). | `reports-specialist` + `qa-security` |
| **6. Pruebas de Componentes UI y E2E** | Render condicional por rol, validación `< $1.000`, aviso cambio de consecutivo provisional vs definitivo, modal de anulación obligatorio, banner `DOCUMENTO ANULADO`, accesibilidad teclado/ARIA, flujo E2E completo. | Vitest + React Testing Library + E2E (*pendiente `E6`–`E8`*). | `frontend-uiux` + `qa-security` |

---

## 3. Catálogo de Casos de Prueba Críticos (Ola 1)

### 3.1 Plataforma Base y `shared` (`TS-SHR`)
- **TS-SHR-01 (Precisión y redondeo visual):** Almacenar `1500.50` y `1500.49` en `NUMERIC(14,2)` / `BigDecimal`; verificar que BD conserva `.50` y `.49` intactos y que la presentación UI/PDF muestra `$ 1.501` y `$ 1.500` (`HALF_UP`).
- **TS-SHR-02 (Números a letras):** Probar `1000`, `1001`, `100000`, `200000`, `300000`, `600000`, `1000000`, `1011000`, `21500000`, `100000000` verificando ortografía española exacta (sin `DOCIENTOS`, `TRECIENTOS`, `SIECIENTOS`, `VENTI`, `TRENTA`, `ONCEMIL`, `CIEN UNO`).
- **TS-SHR-03 (Concurrencia consecutivos):** Lanzar >= 20 solicitudes concurrentes de creación de egreso; verificar 20 consecutivos estrictamente secuenciales, 0 duplicados y 0 excepciones no controladas.
- **TS-SHR-04 (Rollback sin huecos):** Inducir falla dentro de la transacción de guardado tras incrementar `control_consecutivos`; verificar que `ultimo_numero` no avanza.
- **TS-SHR-05 (Zona horaria):** Crear egresos cerca de medianoche (`23:30 America/Bogota`, equivalente a día siguiente en UTC) y filtrar por fecha de Colombia; confirmar coincidencia exacta sin desplazamiento de día.
- **TS-SHR-06 (Contrato de errores):** Verificar que errores `400`, `401`, `403`, `404`, `409`, `500` retornan `application/problem+json` sin stack traces ni sentencias SQL.

### 3.2 Autenticación, Sesión y RBAC (`TS-AUTH`)
- **TS-AUTH-01:** Login exitoso para `01 Administrador`, `02 Contador`, `03 Vendedor`; `/api/v1/auth/me` devuelve identidad y rol exacto (sin hash de contraseña).
- **TS-AUTH-02 (No enumeración):** Login con usuario inexistente y login con usuario válido + clave incorrecta devuelven idéntico código HTTP (`401`) y mensaje genérico.
- **TS-AUTH-03 (Fuerza bruta y rate limit IP):** Superar `5` intentos fallidos consecutivos activa bloqueo temporal por cuenta (`15 min`) manteniendo respuesta uniforme `401` sin enumeración (sin `423`); superar `20 req / 15 min` por IP activa `429 Too Many Requests` + `Retry-After` y registra evento de seguridad (`ACCOUNT_LOCKED` / `RATE_LIMIT_EXCEEDED`).
- **TS-AUTH-04 (Logout):** Tras `POST /api/v1/auth/logout`, llamadas subsecuentes a `/me` o `/egresos` con la sesión previa retornan `401`.
- **TS-AUTH-05 (Secretos):** Verificar que no existen contraseñas en texto plano ni en Git, ni en logs, ni en respuestas API, y que el hash cumple `Argon2id` (`m=19456 KiB, t=2, p=1, salt=16, hash=32`) bajo `DelegatingPasswordEncoder` (sin `{noop}`).
- **TS-AUTH-06 (Cambio obligatorio `must_change_password`, rotación y expiración `8h`):** Verificar bloqueo `403` (`password-change-required`) en rutas `/api/v1/**` fuera de allowlist mientras `must_change_password = true`, expulsión inmediata `401` si `activo = false`, cambio de clave `POST /api/v1/auth/change-password` (`204`, `12..128` chars) con rotación de `JSESSIONID`/`XSRF-TOKEN` conservando `JAFETH_SESSION_CREATED_AT` (`8h`) y revocación de otras sesiones activas.
- **TS-AUTH-07 (CSRF SPA, CWE-436 y `TC-SEC-07`):** Verificar `GET /api/v1/auth/csrf` (`204`), obligatoriedad de `X-XSRF-TOKEN` en todos los `POST` (incluido `/login`), inmunidad frente a *percent-encoding* (`POST /api/v1/auth/%6cogin`, `GET /%61pi/v1/...`, `SEC-E3-05`), y retorno `401`/`403` en `application/problem+json` (nunca `500`) tanto desde filtros como desde `@PreAuthorize`.

### 3.3 Caja Menor / Egresos (`TS-TRS`)
- **TS-TRS-01 (Matriz RBAC completa):**

| Endpoint | Anónimo | `02 Contador` | `03 Vendedor` | `01 Administrador` |
|---|:---:|:---:|:---:|:---:|
| `GET /api/v1/egresos` | `401` | `200` | `200` | `200` |
| `GET /api/v1/egresos/siguiente-numero-provisional` | `401` | `200` | `200` | `200` |
| `GET /api/v1/egresos/{numero}` | `401` | `200` | `200` | `200` |
| `GET /api/v1/egresos/{numero}/pdf` | `401` | `200` | `200` | `200` |
| `POST /api/v1/egresos` | `401` | **`403`** | `201` | `201` |
| `POST /api/v1/egresos/{numero}/anular` | `401` | **`403`** | **`403`** | `200` |
| `PUT` / `PATCH` / `DELETE /api/v1/egresos/{numero}` | `401`/`405` | **`405`/`404`** | **`405`/`404`** | **`405`/`404`** |

- **TS-TRS-02 (Monto mínimo `$1.000`):** Intentar registrar egresos de `0`, `-500`, `999`, `999.99` → rechazados en UI, backend (`400`) y BD (`CHECK`). Registrar `1000.00` → `201 Created`.
- **TS-TRS-03 (Provisional vs Definitivo):** Usuario A y Usuario B consultan provisional (ambos ven `N`). Usuario A guarda (`N`); Usuario B guarda y recibe `N+1` con aviso claro en UI.
- **TS-TRS-04 (Inmutabilidad y Anulación):** Verificar que tras anular un egreso: (a) se conservan `numero`, `nombre`, `valor`, `concepto`, `fecha`, `letras`, `created_by`, `created_at` sin alteración; (b) `estado = 'ANULADO'`; (c) se registran `anulado_por`, `anulado_en` (`America/Bogota`) y `motivo_anulacion`; (d) un segundo intento de anulación devuelve `409 Conflict`; (e) motivo vacío o solo espacios devuelve `400 Bad Request`.

### 3.4 Reportes PDF (`TS-RPT`)
- **TS-RPT-01 (Egreso ACTIVO):** Generar PDF; verificar `Content-Type: application/pdf`, texto extraíble completo, monto sin decimales (`HALF_UP`), fecha `America/Bogota`, datos del emisor parametrizados y **ausencia** de `DOCUMENTO ANULADO`.
- **TS-RPT-02 (Egreso ANULADO):** Generar PDF de un egreso anulado; verificar presencia de aviso superior **`DOCUMENTO ANULADO`**, marca de agua **`ANULADO`**, y datos de auditoría (**usuario, fecha, hora y motivo**).
- **TS-RPT-03 (Textos largos y acentos):** Probar beneficiario, concepto y valor en letras extensos con tildes y `ñ`; verificar ausencia de truncamiento crítico y correcta codificación UTF-8 / fuentes embebidas.
- **TS-RPT-04 (Egreso inexistente):** Solicitar PDF de número inexistente devuelve `404 ProblemDetail`.

### 3.5 Seguridad Web (OWASP Top 10 / ASVS) (`TS-SEC`)
- **TS-SEC-01 (Inyección SQL):** Probar payloads SQLi en filtros de listado (`nombre`, `numero`) y login → neutralizados por consultas parametrizadas.
- **TS-SEC-02 (XSS):** Registrar beneficiario/concepto/motivo con `<script>` o HTML → escapado seguro en React y tratado como texto literal en JRXML/PDF.
- **TS-SEC-03 (Control de acceso roto):** Intentar llamadas directas por HTTP con sesión de `Contador` a `POST /api/v1/egresos` y con sesión de `Vendedor` a `POST /api/v1/egresos/{n}/anular` → `403 Forbidden`.
- **TS-SEC-04 (CSRF / CORS / Headers):** Validar rechazo de orígenes no autorizados, protección CSRF acorde al transporte de sesión y headers (`X-Content-Type-Options: nosniff`, `X-Frame-Options` / `frame-ancestors`, `Cache-Control: no-store` en datos sensibles y PDFs).

---

## 4. Estado Real de Ejecución y Trazabilidad de Pruebas (`2026-12-09`)

| Bloque / Subtarea | Estado Real | Evidencia Verificada | Pendiente |
|---|---|---|---|
| **Etapa `E1` (`TC-DB-01..06`)** | **Validado y Aprobado (`GO`)** | `e1_verify_tc_db.sql` `6/6` en PG `16.3` (`8b0ea52`) | Seguimiento `SEC-E1-03` en `E8`. |
| **Etapa `E2` (`TS-SHR-01..06`)** | **Validado y Aprobado (`GO`)** | `140/140` OK en PG `16.3`, ArchUnit, `0` AGPL (`785118f`) | `QA-E2-04` diferido a `E5`/`PD-05`. |
| **Etapa `E3` (`E3.1`–`E3.4`, `Gate E3 → E4/E6`)** | **Completada, Aprobada (`GO` §13) e Integrada en `main` (`37fedb6`)** | `239/239` OK (`210` Surefire + `29` Failsafe en Tomcat `11.0.27` + PG `16.3`), `187` deps `0` AGPL, `0` secretos, SHA-256 `jafeth.mdb` intacto (`security-findings.md` §13) | `SEC-E3-10` y SCA CVEs diferidos a `E8`; `AUD-E3-05` cerrado en `E4.2`. |
| **Subtarea `E4.1` (Dominio `treasury.domain` + Persistencia `caja_menor`)** | **Cerrada y Aprobada (`GO` §14.4, commit `9978342`)** | `295/295` OK (`261` Surefire + `34` Failsafe en PG `16.3`; `EgresoDomainTest` `47/47`, `JdbcEgresoRepositoryAdapterTest` `4/4`, `CajaMenorPersistenceIT` `5/5`, `QA-E4-01` cerrado en `AuthControllerWebMvcTest`), `6/6` hallazgos cerrados | — |
| **Subtarea `E4.2` (`EgresoService`, `EgresoController`, RBAC, CSRF, `AUD-E3-05`)** | **Cerrada y Aprobada (`GO` §15, commit `525e9ae`)** | `314/314` OK (`280` Surefire + `34` Failsafe en PG `16.3`; `ModularArchitectureTest` `10/10` sin `allowEmptyShould`, `EgresoServiceTest` `7/7`, `TreasuryAuditLoggerTest` `2/2`, `EgresoControllerWebMvcTest` `6/6`), `module-treasury.md` | Cobertura IT `QA-E4-06` cerrada en `E4.3`; `DOC-E4-05` verificado en `E4.4`. |
| **Subtarea `E4.3` (Suites IT reales HTTP Tomcat `11` + PG `16.3` y `regression-matrix.md`)** | **Cerrada y Aprobada (`GO` §16, commit `6023c93`)** | `322/322` OK (`280` Surefire + `42` Failsafe; `EgresoSecurityAndFlowIT` `5/5` + `EgresoConcurrencyIT` `3/3`: `20` hilos creación + `8` hilos anulación, `0` mocks, `0` `Thread.sleep`), `regression-matrix.md` | Gate consolidado ejecutado en `E4.4`. |
| **Subtarea `E4.4` (Auditoría Consolidada QA/Seguridad y Gate `E4 → E5/E7`)** | **Completada y Aprobada por QA (`GO` §17 — pendiente commit documental y merge a `main`)** | Corrida fresca `mvn clean verify` sobre `6023c93`: **`322/322` OK** (`55.075 s`), auditoría fresca `THIRD-PARTY.txt`/`dependency-tree.txt` (`187` deps `0` AGPL, `0` `itext`/`lowagie`), `0` secretos, `DOC-E4-05` cerrado, SHA-256 `jafeth.mdb` intacto (`security-findings.md` §17) | Aprobación del propietario para commit documental `E4.4` y `merge --no-ff` a `main`. |
| **Etapas `E5`–`E8` (`TS-RPT`, Frontend, E2E)** | **Pendiente (no iniciadas)** | — | Implementación y verificación posterior al cierre/merge de `E4` y autorización expresa. |

---

## 5. Criterios de Salida de Calidad (Definition of Done de Ola 1)

1. 100% de pruebas unitarias, arquitectura, integración BD, concurrencia, seguridad API, PDF y UI en verde.
2. 0 defectos críticos o altos abiertos en `documentation/qa/security-findings.md` y `documentation/qa/regression-matrix.md`.
3. `legacy-vbnet/` y `legacy-vbnet/jafeth.mdb` verificados sin modificaciones (SHA-256 intacto).
4. Documentación de todos los módulos y dictamen `documentation/qa/release-readiness.md` completos.
