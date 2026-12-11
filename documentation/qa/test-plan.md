# Plan de Pruebas y Criterios de Seguridad Independientes — Ola 1 (Piloto): JafethSoft Web

**Responsable independiente:** Especialista de QA y Seguridad (`qa-security`)  
**Fecha de elaboración:** 2026-11-27 *(última actualización: `2026-12-10` — Gate `E5 → E7/E8` aprobado por QA `GO` §20 con `345/345` OK y `187` deps `0` AGPL; `E4` integrada en `main` `1da8bdb`)*  
**Estado:** **EN EJECUCIÓN SUPERVISADA (`E0`–`E4` aprobadas e integradas en `main` `1da8bdb`; Etapa `E5` completada y aprobada por auditoría independiente QA `GO` §20 en `feat/wave1-e5-backend-reporting` [`E5.1` `84f995f`, `E5.2` `acd42a7`, `E5.3` `345/345` OK en Tomcat `11.0.27` + PG `16.3`, `187` deps `0` AGPL]; pendiente commit `E5.3` y `merge --no-ff` a `main`; `E6`–`E8` pendientes y NO iniciadas)**
**Alcance:** Ola 1 (Piloto) — Autenticación/RBAC + Layout Web + `shared` (`ConsecutiveService`, `MoneyFormatter`, `NumberToWordsService`) + Caja Menor / Egresos (`treasury`) + Recibo de Caja PDF (`recibo_egreso.jrxml`).  
**Referencias vinculantes:**
- [pilot-proposal.md](../analysis/pilot-proposal.md)
- [target-architecture.md](../architecture/target-architecture.md)
- [decisions.md](../architecture/decisions.md) (`ADR-001` a `ADR-011`)
- [legacy-vs-target-rules-matrix.md](../analysis/legacy-vs-target-rules-matrix.md) (`CMP-01` a `CMP-21`)
- [crystal-reports-inventory.md](../analysis/crystal-reports-inventory.md)
- [implementation-plan.md](../implementation/implementation-plan.md)
- [testing-strategy.md](../implementation/testing-strategy.md)
- [phase-2-technical-gate.md](../implementation/phase-2-technical-gate.md)

---

## 1. Evaluación Independiente de Seguridad — Gate `E0.3` (`ADR-010`)

Esta evaluación se emite de forma independiente conforme a **OWASP Top 10 (2021)** y **OWASP ASVS v4.0.3** para sustentar el cierre del `ADR-010` antes de escribir código en las etapas `E1`–`E8`.

### 1.1 Transporte de Sesión: Cookie HTTP (`HttpOnly + Secure + SameSite=Lax`) + CSRF vs. JWT Bearer en Memoria + Refresh Cookie `HttpOnly`

| Criterio de Seguridad (OWASP ASVS) | Opción A: Sesión HTTP (`JSESSIONID` `HttpOnly` + `Secure` + `SameSite=Lax`) + CSRF (`CookieCsrfTokenRepository` + `XorCsrfTokenRequestAttributeHandler`) | Opción B: JWT Bearer en memoria (vida corta) + Refresh Token en Cookie `HttpOnly` |
|---|---|---|
| **Exposición ante XSS (ASVS §3.4)** | **Superior.** El identificador de sesión es inaccesible desde JavaScript (`HttpOnly`). Ningún secreto de sesión vive en el heap JS ni en `localStorage`/`sessionStorage`. | **Mayor superficie.** El Access Token JWT en memoria es exfiltrable ante un XSS activo durante toda su ventana de vida (ej. 5–15 min). |
| **Revocación inmediata en Logout / desactivación (ASVS §3.3)** | **Inmediata y nativa.** `session.invalidate()` revoca la sesión en milisegundos sin listas negras (blocklist). Si un `ADMIN` desactiva un usuario, se invalida su sesión de forma inmediata. | **Compleja.** Un JWT stateless sigue siendo válido hasta `exp` salvo que se añada una blocklist con estado en BD/caché (lo cual anula la ventaja stateless). |
| **Protección CSRF (ASVS §4.2.2)** | **Requerida y robusta.** Mitigada en defensa en profundidad con `SameSite=Lax` + token CSRF doble envío enmascarado (`CookieCsrfTokenRepository.withHttpOnlyFalse()` + `XorCsrfTokenRequestAttributeHandler` / handler SPA oficial de Spring Security 7 [`7.1.3`]). | **Aún requerida en Refresh.** El endpoint `/refresh` consume cookie `HttpOnly` y sigue requiriendo protección CSRF y `SameSite`; además exige manejo de rotación y detección de reúso de refresh tokens. |
| **Consumo autenticado de PDFs (`GET /api/v1/egresos/{numero}/pdf`)** | **Limpio y seguro.** La cookie acompaña solicitudes *same-origin* sin exponer tokens en query strings (`?token=...`, antipatrón prohibido). Compatible tanto con visor `fetch`+`Blob` (recomendado) como con navegación *same-site*. | **Fricción operativa.** `window.open()` no envía `Authorization: Bearer`; obliga siempre a `fetch`+`Blob` y manejo de renovación silenciosa previa si expiró el Access Token. |
| **Adecuación a Monolito Modular (`ADR-001`)** | **Óptima.** Mínima complejidad, cero gestión de rotación de claves JWT (JWKS/secretos de firma), soporte directo de `sessionFixation().changeSessionId()`. | **Sobre-ingeniería** para un monolito modular interno con 1 SPA y 1 API bajo el mismo origen. |

**Dictamen QA/Seguridad para `ADR-010` (Transporte de Sesión):**
- **RECOMENDADO: Opción A — Sesión HTTP server-side con Cookie `HttpOnly + Secure + SameSite=Lax` + CSRF activo.**
- **Controles obligatorios exigidos en la implementación (`E3` y `E6`):**
  1. **Atributos de cookie de sesión:** `HttpOnly = true`, `Path = /`, `SameSite = Lax`, `Secure = true` en producción/HTTPS (`false` únicamente parametrizado en perfiles `dev`/`test` sobre `http://localhost`, nunca en `prod`).
  2. **Prevención de Session Fixation:** `sessionFixation().changeSessionId()` habilitado en todo inicio de sesión exitoso y rotación de token CSRF en login/logout.
  3. **Tiempos de expiración:** Timeout por inactividad de **30 minutos** (`server.servlet.session.timeout=30m`) y expiración absoluta máxima recomendada de **8 horas** (jornada laboral).
  4. **Configuración correcta de CSRF en Spring Security 7 (`7.1.3`) para SPA:** Emplear `CookieCsrfTokenRepository.withHttpOnlyFalse()` junto con el patrón oficial SPA (`SpaCsrfTokenRequestHandler`: `XorCsrfTokenRequestAttributeHandler` + lectura del header `X-XSRF-TOKEN`) y emisión inicial de `XSRF-TOKEN`. **Prohibido `.csrf().disable()` con cookies.**
  5. **Proxy *same-origin* y CORS restrictivo:** En desarrollo local, Vite proxifica `/api` hacia el backend para operar *same-origin* sin relajar `SameSite=None`. En CORS, `allowCredentials(true)` con orígenes explícitos por entorno (prohibido `*`), métodos `GET`, `POST`, `OPTIONS` y cabeceras explícitas (`Content-Type`, `X-XSRF-TOKEN`, `X-Correlation-Id`).
  6. **Prohibición absoluta:** No almacenar credenciales, identificadores de sesión ni secretos en `localStorage`, `sessionStorage` ni query strings.

---

### 1.2 Hashing de Contraseñas: `Argon2id` vs. `BCrypt` (`cost >= 12`)

| Criterio | `Argon2id` (`Argon2PasswordEncoder`) | `BCrypt` (`BCryptPasswordEncoder`, `cost >= 12`) |
|---|---|---|
| **Resistencia criptográfica (OWASP 2025)** | **Estándar preferido (PHC).** Resistente a cracking acelerado por GPU y ASIC (*memory-hard*). | **Aceptado como alternativa madura.** Resistente a CPU, menor resistencia que Argon2id frente a GPUs modernas. |
| **Dependencias y licencias** | Requiere `org.bouncycastle:bcprov-jdk18on` (licencia tipo MIT, compatible comercialmente, 0 AGPL). | Incluido nativamente en `spring-security-crypto` (Apache 2.0), sin dependencias extra. |
| **Límites técnicos** | Sin truncamiento práctico en 72 bytes. Hash codificado PHC ~96–110 caracteres. | **Trunca silenciosamente a 72 bytes** (requiere validar `@Size(max = 72)` en backend). Hash fijo de 60 caracteres. |
| **Parámetros mínimos seguros** | `memory = 19456 KiB`, `iterations = 2`, `parallelism = 1`, `saltLength = 16`, `hashLength = 32`. | `strength = 12` (calibrar `>= 250 ms` en hardware destino; nunca `< 12`). |

**Dictamen QA/Seguridad para `ADR-010` (Hashing):**
- **RECOMENDADO:** Envolver el encoder en **`DelegatingPasswordEncoder`** (almacenando el prefijo `{argon2}` o `{bcrypt}` en `usuarios.password_hash VARCHAR(255)`).
  - **Opción primaria:** **`Argon2id`** (`m=19456 KiB`, `t=2`, `p=1`, `salt=16`, `hash=32`) con `org.bouncycastle:bcprov-jdk18on` (MIT), validando latencia `150–400 ms`.
  - **Fallback plenamente aprobado:** **`BCrypt` (`cost = 12`)** exigiendo validación **`12 <= longitud <= 72`** caracteres.
- **Política mínima de contraseñas:** Longitud mínima **12 caracteres**, rechazo de solo espacios y prohibición de loguear contraseñas.

---

### 1.3 Protección contra Fuerza Bruta (Sin Enumeración de Usuarios ni DoS Permanente)

1. **Bloqueo temporal por cuenta en PostgreSQL (`usuarios.failed_login_attempts`, `usuarios.locked_until`):**
   - **Umbral:** **5 intentos fallidos consecutivos** → `locked_until = NOW() + INTERVAL '15 minutes'`.
   - **Anti-DoS permanente:** Auto-desbloqueo al expirar 15 min; reinicio a `0` al autenticar con éxito; actualización atómica en BD.
2. **Rate limiting complementario por IP en `POST /api/v1/auth/login`:**
   - **20 solicitudes / 15 min por IP** → **`429 Too Many Requests`** (`application/problem+json` + `Retry-After`).
3. **Anti-enumeración estricta (Código HTTP + Cuerpo + Tiempo):**
   - Usuario inexistente, contraseña incorrecta, usuario inactivo y cuenta temporalmente bloqueada devuelven **exactamente el mismo `401 Unauthorized`** (`ProblemDetail` genérico `"Credenciales inválidas"`), registrando `ACCOUNT_LOCKED` solo en log estructurado.
   - Ejecutar `passwordEncoder.matches(rawPassword, DUMMY_PASSWORD_HASH)` cuando el usuario no existe para mitigar *timing attacks*.
4. **Auditoría estructurada:** `LOGIN_SUCCESS`, `LOGIN_FAILED`, `ACCOUNT_LOCKED`, `RATE_LIMIT_EXCEEDED`, `LOGOUT`, `PASSWORD_CHANGED`, sanitizando CRLF contra *log injection*.

---

### 1.4 Bootstrap Seguro del Administrador Inicial y `must_change_password`

1. **Ejecución condicional e idempotente (`AdminBootstrapRunner`):** Actúa exclusivamente si `COUNT(*) = 0` en `usuarios`.
2. **Cero secretos en Git, SQL o YAML:** Lee `APP_BOOTSTRAP_ADMIN_CODE`, `APP_BOOTSTRAP_ADMIN_NAME`, `APP_BOOTSTRAP_ADMIN_PASSWORD` desde variables de entorno.
3. ***Fail-Fast*:** Aborta el arranque si `usuarios` está vacía y faltan variables o la contraseña tiene `< 12` caracteres (sin imprimir su valor).
4. **Cumplimiento real de `must_change_password = true`:** Incluir en Ola 1 **`POST /api/v1/auth/change-password`** y guardia backend `403 Forbidden` (`https://jafethsoft.local/problems/password-change-required`, normalizado en `DEC-IMPL-14`) en `/api/v1/**` fuera de la *allowlist* mientras `must_change_password = true`.
5. **Higiene post-bootstrap:** Retirar `APP_BOOTSTRAP_ADMIN_*` del entorno tras el primer cambio de clave.

---

### 1.5 Protección del Endpoint `GET /api/v1/egresos/{numero}/pdf`

| Dimensión de Seguridad | Control Exigido y Verificable |
|---|---|
| **Autenticación y RBAC** | `@PreAuthorize("hasAnyRole('ADMIN','ACCOUNTANT','SELLER')")`. Anónimo → `401`. Usuario con `must_change_password = true` → `403`. |
| **Prevención de IDOR / Parámetros** | `{numero}` estrictamente `Long > 0`; no numérico/negativo → `400`; inexistente → `404` (`ProblemDetail`). |
| **Inyección y Path Traversal** | Plantilla fija en classpath, cero SQL en JRXML, `filename` construido exclusivamente con el `Long` del dominio (`"recibo-egreso-" + numero + ".pdf"`). |
| **Cabeceras HTTP Obligatorias** | `Content-Type: application/pdf`, `Content-Disposition: inline; filename="recibo-egreso-{numero}.pdf"`, `Cache-Control: no-store, no-cache, must-revalidate, max-age=0`, `Pragma: no-cache`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: SAMEORIGIN`, `Content-Security-Policy: default-src 'none'; frame-ancestors 'self'`, `Referrer-Policy: no-referrer`. |
| **Integridad Antifraude (Anulados)** | Egreso `ANULADO` **siempre** muestra aviso superior **`DOCUMENTO ANULADO`**, marca de agua diagonal **`ANULADO`** y auditoría (`usuario`, `fecha`, `hora`, `motivo`). |
| **Resiliencia / Anti-DoS** | Plantilla `JasperReport` compilada y cacheada al arranque; `markup="none"` en todos los `textField`. |

---

## 2. Entorno de Pruebas y Aislamiento en PostgreSQL 16.3 Nativo

- **Base de datos local:** PostgreSQL `16.3` nativo con bases y usuarios separados: `jafethsoft_dev` (`jafethsoft_dev_user`) y `jafethsoft_test` (`jafethsoft_test_user`, sin privilegios sobre `dev`). `docker-compose.yml` permanece como alternativa portable y para CI.
- **Protección contra `flyway.clean()` accidental:** `spring.flyway.clean-disabled: true` en `application.yml`, `dev` y `prod`; `false` únicamente en `test`, más aserción programática exigiendo que `current_database()` termine en `_test`.
- **Concurrencia real:** Nunca usar H2 en memoria ni envolver tests multi-hilo/`RANDOM_PORT` en `@Transactional` de prueba.
- **Integridad permanente del legado:** Verificar `legacy-vbnet/` sin cambios y SHA-256 de `legacy-vbnet/jafeth.mdb` (`3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`) en cada cierre de etapa.

---

## 3. Plan Detallado de Pruebas Ejecutables por Etapa (`E1` a `E8`)

- **Etapa `E1` (BD + Flyway):** `flyway clean/migrate/validate`, inspección DDL (`psql`), batería SQL negativa (`23514`, `23505`, `23503`), 0 `ON DELETE CASCADE`, 0 secretos en Git.
- **Etapa `E2` (Backend `shared`):** `mvn test` + `mvn verify` contra `jafethsoft_test`: `MoneyFormatter` (`HALF_UP`), `NumberToWordsService`, `ArchUnit`, `ProblemDetail`, `ConsecutiveService` (`>= 20` hilos + rollback sin huecos), `America/Bogota`, `mvn dependency:tree` (0 AGPL).
- **Etapa `E3` (`auth`):** Bootstrap idempotente y *fail-fast*, `must_change_password` + `change-password`, anti-enumeración (`401` uniforme + dummy hash), bloqueo temporal 5 intentos / 15 min + rate limit IP `429`, CSRF SPA, rotación de sesión y logout.
- **Etapa `E4` (`treasury`):** Matriz RBAC 4 identidades × endpoints, inmutabilidad (`PUT`/`PATCH`/`DELETE` rechazados), límite `$1.000` COP, concurrencia HTTP 20 hilos, anulación exclusiva `ADMIN` (conservación de campos originales, motivo obligatorio, `409` en re-anulación secuencial y concurrente), filtros en `America/Bogota` + SQLi/XSS.
- **Etapa `E5` (`reporting` + PDF):** Compilación JRXML, inspección PDFBox en egreso `ACTIVO` y `ANULADO` (`DOCUMENTO ANULADO`, `ANULADO`, auditoría, redondeo COP sin decimales, fuentes embebidas, UTF-8, textos largos), cabeceras HTTP de seguridad y validación visual con `PD-03`.
- **Etapa `E6` (Frontend Shell):** `npm.cmd run lint`, `npm.cmd test`, `npm.cmd run build`; componentes compartidos, seguridad cliente (0 secretos/tokens en `localStorage`/`dist/`, 0 `dangerouslySetInnerHTML`, `X-XSRF-TOKEN`) y accesibilidad WCAG 2.2 AA.
- **Etapa `E7` (Frontend Caja Menor):** Integración real Frontend + Backend + PostgreSQL + PDF (Anti-UI-Only), los 3 roles, provisional vs definitivo, detalle inmutable, modal anulación Admin, banner `DOCUMENTO ANULADO` y visor PDF.
- **Etapa `E8` (Cierre Ola 1):** E2E completo 3 roles, auditoría OWASP Top 10 / ASVS, paridad VB.NET (`regression-matrix.md`), verificación `pg_dump`/`pg_restore` y dictamen formal `release-readiness.md`.

---

## 4. Matriz Detallada de Casos de Prueba Trazables (Ola 1)

### 4.1 Base de Datos y Migraciones Flyway (`TC-DB`)
| ID | Etapa | Trazabilidad | Objetivo | Precondición | Entrada | Resultado Esperado | Evidencia Requerida |
|---|---|---|---|---|---|---|---|
| `TC-DB-01` | `E1` | `ADR-002`, `TRZ-W1-01..03` | Migración Flyway desde cero e idempotencia en PG 16.3 | `jafethsoft_test` vacía | `flyway clean`, `migrate`, `validate`, segundo `migrate` | 5 tablas creadas, 3 perfiles sembrados, 0 claves en SQL, segundo `migrate` sin cambios | Log Flyway + `\dt` |
| `TC-DB-02` | `E1` | `ADR-008`, `CMP-16` | `CHECK (valor >= 1000.00)` | Esquema migrado | `INSERT` con `valor = 999.99`, `0.00`, `-500.00` | Rechazo SQLSTATE `23514` | Salida `psql` / JUnit |
| `TC-DB-03` | `E1` | `ADR-007` | `UNIQUE` en `caja_menor.numero` y `usuarios.codigo` | Registros existentes | `INSERT` duplicados | Rechazo SQLSTATE `23505` | Salida `psql` / JUnit |
| `TC-DB-04` | `E1` | `ADR-003`, `CMP-07` | Estados válidos y `CHECK` bidireccional de auditoría de anulación | Esquema migrado | Estado inválido; `ANULADO` sin `anulado_por`/`anulado_en`/`motivo` o motivo vacío | Rechazo SQLSTATE `23514` | Log SQL negativo |
| `TC-DB-05` | `E1` | `ADR-002`, `ADR-003` | `ON DELETE RESTRICT` y cero `ON DELETE CASCADE` | Egreso referenciando usuario `U1` | `DELETE FROM usuarios WHERE id = U1` + revisión `pg_constraint` | Rechazo `23503`; 0 `CASCADE` en tablas operativas | Consulta `pg_constraint` |
| `TC-DB-06` | `E1` | `ADR-008`, `CMP-11` | Tipos exactos, índices y `clean-disabled: true` fuera de `test` | Esquema migrado | Inspección catálogo PG y YAMLs | `numeric(14,2)`, `timestamptz`, índice `(fecha, estado)`, `clean-disabled: true` en `dev`/`prod` | Salida SQL + YAML |

### 4.2 Consecutivos Concurrentes (`TC-CON`)
| ID | Etapa | Trazabilidad | Objetivo | Precondición | Entrada | Resultado Esperado | Evidencia Requerida |
|---|---|---|---|---|---|---|---|
| `TC-CON-01` | `E2`/`E4` | `ADR-007`, `CMP-04` | Provisional no bloquea ni reserva | `ultimo_numero = 100` | 3 llamadas `GET /siguiente-numero-provisional` | Las 3 devuelven `101`; BD sigue en `100` | Test + consulta BD |
| `TC-CON-02` | `E2`/`E4` | `ADR-007`, `TS-SHR-03` | Concurrencia 20 hilos (`SELECT FOR UPDATE`) | `ultimo_numero = 100` | 20 hilos simultáneos creando egresos | Conjunto exacto `{101..120}`, 0 duplicados, `ultimo_numero == 120` | Log Surefire/Failsafe |
| `TC-CON-03` | `E2` | `ADR-007`, `TS-SHR-04` | Rollback sin huecos fantasma | `ultimo_numero = 100` | Excepción controlada post-incremento en `@Transactional` | `ultimo_numero` permanece en `100`; siguiente válido recibe `101` | Test integración |
| `TC-CON-04` | `E4`/`E7` | `ADR-007`, `TS-TRS-03` | Flujo provisional vs definitivo 2 usuarios | `ultimo_numero = 100` | A y B consultan `101`; A guarda (`101`); B guarda | B recibe `201` con `102` y `numeroCambioRespectoProvisional = true` | Trazas HTTP |

### 4.3 Moneda COP, `HALF_UP`, `America/Bogota`, Letras y Arquitectura (`TC-MON` / `TC-NTW`)
| ID | Etapa | Trazabilidad | Objetivo | Precondición | Entrada | Resultado Esperado | Evidencia Requerida |
|---|---|---|---|---|---|---|---|
| `TC-MON-01` | `E2`/`E4` | `ADR-008`, `TS-SHR-01` | `HALF_UP` (descartar `HALF_EVEN`) sin mutar BD | `MoneyFormatter` + `POST /egresos` | `1500.49`, `1500.50`, `1002.50`, `1501.50` | BD intacta (`NUMERIC(14,2)`); visual `$ 1.500`, `$ 1.501`, `$ 1.003`, `$ 1.502` | JUnit + `SELECT valor` |
| `TC-MON-02` | `E4` | `ADR-008`, `CMP-16` | Límites de mínimo `$1.000` COP | Sesión `SELLER` | `-100`, `0`, `999`, `999.99`, `1000.00`, `1000.01` | `< 1000` → `400`; `>= 1000` → `201` | Suite API |
| `TC-MON-03` | `E2`/`E4` | `ADR-008`, `TS-SHR-05` | Borde medianoche `America/Bogota` | `Clock` = `2026-11-27T23:30:00-05:00` | Filtro `2026-11-27` vs `2026-11-28` | Aparece solo en `2026-11-27`, hora `23:30` | Test integración |
| `TC-NTW-01` | `E2` | `CMP-18`, `TS-SHR-02` | Corrección ortográfica de `simbolos()` | `NumberToWordsService` | `200000`, `300000`, `600000`, `21000`, `30000`, `11000`, `101000` | Español exacto, 0 errores legados | JUnit parametrizado |
| `TC-NTW-02` | `E2` | `CMP-18` | Millones y `>= 100.000.000` | `NumberToWordsService` | `1000`, `1000000`, `2000000`, `21500000`, `100000000`, `999999999` | Singular/plural correcto sin overflow 32-bit | JUnit parametrizado |
| `TC-NTW-03` | `E2` | `CMP-18`, `ADR-008` | Decimales e inválidos | `NumberToWordsService` | `1500.50`, `1500.49`, `0`, `-10`, `null` | Consistencia `HALF_UP`; negativos/`null` excepción controlada | JUnit |
| `TC-NTW-04` | `E2` | `ADR-001` | Fronteras monolito modular | `ArchUnit` | `mvn test` | `shared` aislado; controllers sin repositorios ni entidades `@Entity` | Reporte ArchUnit |

### 4.4 Autenticación, RBAC, Inmutabilidad, PDF, UI y OWASP (`TC-AUTH` / `TC-RBAC` / `TC-IMM` / `TC-PDF` / `TC-UI` / `TC-SEC`)
| ID | Etapa | Trazabilidad | Objetivo | Entrada clave | Resultado Esperado | Evidencia |
|---|---|---|---|---|---|---|
| `TC-AUTH-01` | `E3` | `ADR-010` | Bootstrap idempotente y *fail-fast* | BD vacía + env válidas / reinicio / clave `< 12` | Crea admin `must_change_password=true`; reinicio idempotente; falla si clave débil sin imprimirla | Logs + BD |
| `TC-AUTH-02` | `E3`/`E6` | `ADR-010`, `DEC-IMPL-14` | Guardia `must_change_password` + `change-password` (`204`, `12..128`, rotación preservando `8h`, revocación otras sesiones) | `GET /egresos` (o `/%61pi/v1/...`) → `POST /auth/change-password` → `GET /egresos` | `403` (`password-change-required`) → `204` + rotación `JSESSIONID`/`XSRF-TOKEN` → `200` | Trazas HTTP |
| `TC-AUTH-03` | `E3` | `ADR-010`, `CMP-09` | Anti-enumeración y *timing* en login | Usuario inexistente vs clave errónea vs inactivo vs bloqueado | Idéntico `401` + `ProblemDetail` genérico + dummy hash | Aserciones HTTP |
| `TC-AUTH-04` | `E3` | `ADR-010`, `CMP-09` | Fuerza bruta (5 intentos/15 min) y rate limit IP (20/15 min) | 5 fallos + acierto; +15m01s; 21 req misma IP | Bloqueo temporal sin DoS permanente; desbloqueo automático; `429` + `Retry-After` por IP | Suite `auth` + logs |
| `TC-AUTH-05` | `E3` | `ADR-010` | Cookie `HttpOnly`/`SameSite`, `sessionFixation` y logout | Login → logout → reintento `/me` con cookie previa | Rotación ID en login; `401` tras logout | Headers + test |
| `TC-RBAC-01..04` | `E4` | `ADR-003`, `CMP-05` | Matriz RBAC completa (Anónimo, `Contador`, `Vendedor`, `Admin`) | Todos los endpoints de `/api/v1/egresos/**` | Anónimo `401`; `Contador` solo `GET` (`403` crear/anular); `Vendedor` `GET`+crear (`403` anular); `Admin` todo | Matriz `MockMvc` |
| `TC-IMM-01..05` | `E4` | `ADR-003`, `CMP-06..07` | Inmutabilidad (`PUT`/`PATCH`/`DELETE` inexistentes), conservación al anular, motivo obligatorio y `409` en re-anulación secuencial/concurrente | Verbos mutadores, anulación válida, motivo vacío, 2 hilos anulando el mismo egreso | `405`/`404` en editar/borrar; 0 alteración en columnas originales al anular; `400` motivo vacío; `409` en re-anulación; `404` inexistente | Diff BD + tests |
| `TC-PDF-01..05` | `E5`/`E8` | `ADR-004`, `PD-03` | PDF `ACTIVO` y `ANULADO`, textos largos UTF-8, fuentes embebidas, negativos/path traversal y paridad visual | `GET /egresos/{n}/pdf` activo, anulado, textos 255/500 chars, `-5`, `..%2F`, `999999` | PDFBox confirma `%PDF-`, redondeo sin decimales, fuentes embebidas, headers `no-store`/`nosniff`/`CSP`, y en anulado `DOCUMENTO ANULADO` + `ANULADO` + auditoría | PDFBox + muestra |
| `TC-UI-01..05` | `E6`/`E7` | `ADR-005`, WCAG 2.2 AA | Render por rol, 0 editar/borrar, aviso cambio consecutivo, `AnnulmentModal`, 5 estados UI, teclado/ARIA/contraste | Recorrido completo en Vitest/RTL y navegador desktop/tablet | Visibilidad exacta por rol, foco atrapado en modal, contraste `>= 4.5:1`, manejo `ProblemDetail` | Vitest + capturas |
| `TC-SEC-01..08` | `E2`–`E8` | OWASP Top 10 / ASVS | Bypass RBAC por API, CSRF obligatorio (`GET /auth/csrf` + `POST /login` + CWE-436 `%XX`), SQLi/Log Injection, XSS en React/PDF, 0 secretos en Git/`dist`/`localStorage`, headers/CORS/Actuator/Swagger, `ProblemDetail` sin stack trace (`401`/`403` nunca `500`), 0 dependencias AGPL | Payloads adversos + `mvn dependency:tree` + `npm.cmd audit` | 0 vulnerabilidades Críticas/Altas; 0 AGPL | `security-findings.md` |

### 4.5 Estado de Cobertura Real de `E3` (`2026-12-04` — Cierre del Gate `E3 → E4/E6`)

| Caso | Estado Real (`E3.1`–`E3.4`) | Evidencia Ejecutada (`239/239` OK en Tomcat `11.0.27` + PG `16.3`) | Seguimiento / Estado de Cierre |
|---|---|---|---|
| `TC-AUTH-01` | **Completado y aprobado por QA (`GO` §10, §12, §13)** | `AdminBootstrapServiceTest` (`29`), `AdminBootstrapRunnerIT` (`2`), `BruteForceAndRateLimitIT` (`a2`: `8` hilos simultáneos, `pg_advisory_xact_lock`, `COUNT(*)=1`), `SEC-E1-01` cerrado | Gate `E3` aprobado (`E3.4.3`) e integrado en `main` (`37fedb6`). |
| `TC-AUTH-02` | **Completado y aprobado por QA (`GO` §11–§13)** | `AuthServiceTest` (`13`, incl. `logPasswordChangeFailed` `SEC-E3-10`), `SecurityAuditLoggerTest` (`1`), `AuthControllerWebMvcTest` (`9`), `AuthEndpointsSmokeIT` (`2`), `AuthFlowSecurityIT` (`c1`: rotación, revocación multi-sesión real, `8h` preservado; `f1`: `ROLE_ADMIN` bloqueado hasta cambiar clave; `g1`: `POST /login` permitido desde `must_change_password`) | Gate `E3` aprobado (`E3.4.3`); rate limit dedicado en `change-password` diferido a `E8`. |
| `TC-AUTH-03` | **Completado y aprobado por QA (`GO` §11–§13)** | `AuthServiceTest` (spy `DUMMY_PASSWORD_HASH` Argon2id), `AuthControllerWebMvcTest`, `BruteForceAndRateLimitIT` (`a3`: comparación 4 vías en Tomcat real 100 % idéntica) | Gate `E3` aprobado (`E3.4.3`). |
| `TC-AUTH-04` | **Completado y aprobado por QA (`GO` §11–§13)** | `UsuarioPersistenceIT` (`5`), `LoginRateLimitServiceTest` (`2`), `AuthSecurityYamlConfigTest` (`8`, incl. *fail-fast* `BruteForce` `AUD-E3-06`), `AuthEndpointsSmokeIT` (`2`), `BruteForceAndRateLimitIT` (`a1`: `12` hilos simultáneos `failed_login_attempts=5`; `a3`: `Clock` `+15m01s`; `e1`: `20` + `#21 -> 429` anti-spoofing `X-Forwarded-For`/`X-Real-IP`/`Forwarded` + `+15m01s`) | Gate `E3` aprobado (`E3.4.3`). |
| `TC-AUTH-05` | **Completado y aprobado por QA (`GO` §11–§13)** | `AuthSecurityYamlConfigTest` (`8`), `ActiveUserSessionRegistryTest` (`5`: reentrancia `HttpSessionDestroyedEvent` + `12` hilos mismo `userId`, `0` huérfanos `AUD-E3-02`), `AuthEndpointsSmokeIT` (`2`), `AuthFlowSecurityIT` (`b1`: inactividad `30m` por `Clock`; `b2`: absoluto `8h`; `d1`: `activo=false` `activeSessionCount=0`; `f1`: matriz RBAC 3 roles + anónimo + `logout` + headers/CORS; `g1`: recuperación limpia de `GET /csrf` y `POST /login` con sesiones obsoletas manteniendo CSRF obligatorio `AUD-E3-01`; `g2`: `/v3/api-docs` sin `CsrfToken` `AUD-E3-03(b)`) | Gate `E3` aprobado (`E3.4.3`). |
| `TC-SEC-02/03/05/06/07/08` | **Completados y aprobados por QA (`GO` §10–§13)** | `SecurityConfigCorsValidationTest` (`6`), `SecurityAuditLoggerTest` (`1`, anti-CRLF `TC-SEC-03`), `UsuarioPersistenceIT` (`5`, SQL parametrizado `TC-SEC-03`), `AuthControllerWebMvcTest` (`TC-SEC-07`, `SEC-E3-05`), `AuthEndpointsSmokeIT` (`SEC-E3-05`), `AuthFlowSecurityIT` (`7`), `ModularArchitectureTest` (`10`, `AUD-E3-05` cerrado en `E4.2`), `THIRD-PARTY.txt` (`187` deps `0` AGPL) | Integrada en `main` (`37fedb6`); `AUD-E3-05` cerrado en `E4.2`; SCA CVEs diferido a `E8`. |

### 4.6 Estado de Cobertura Real de `E4` (`2026-12-09` — Cierre del Gate `E4 → E5/E7`, Aprobado por QA `GO` §17 sobre commit `6023c93`)

| Caso | Estado Real (`E4.1`–`E4.4`) | Evidencia Ejecutada (`322/322` OK en `55.075 s` en Tomcat `11.0.27` + PG `16.3`) | Seguimiento / Estado de Cierre |
|---|---|---|---|
| `TC-RBAC-01..04` | **Completado y aprobado por QA (`GO` §15–§17)** | `EgresoControllerWebMvcTest` (`6`), `EgresoSecurityAndFlowIT` (`L124-262`: 4 identidades × 5 endpoints, `must_change_password` `403`, expulsión `activo = FALSE` `401` + `Max-Age=0` en `GET`, sesión hermana y `POST`) | **Gate `E4` aprobado (`GO` §17)**; pendiente commit `E4.4` y merge a `main`. |
| `TC-IMM-01..05` | **Completado y aprobado por QA (`GO` §14–§17)** | `CajaMenorPersistenceIT` (`5`), `EgresoServiceTest` (`7`), `EgresoControllerWebMvcTest` (`6`), `EgresoSecurityAndFlowIT` (`L264-351`: `405` `PUT`/`PATCH`/`DELETE`, `"  1234  "` sin mocks, diff `9/9` columnas originales en BD, `404`, `409`), `EgresoConcurrencyIT` (`8` hilos `ADMIN` → `1` `200` + `7` `409` + `0` `500`) | **Gate `E4` aprobado (`GO` §17)**. |
| `TC-CON-01/02/04` | **Completado backend y aprobado por QA (`GO` §15–§17)** | `EgresoServiceTest` (`7`), `EgresoConcurrencyIT` (`3`: 3 provisionales sin reserva, cambio 2 usuarios `numeroCambioRespectoProvisional = true`, **`20` hilos HTTP simultáneos** → `{1..20}` sin duplicados/huecos) | **Gate `E4` aprobado (`GO` §17)**; aviso visual `TC-CON-04` en UI pendiente de `E7`. |
| `TC-MON-01..03` | **Completado y aprobado por QA (`GO` §14–§17)** | `EgresoDomainTest` (`47`), `CajaMenorPersistenceIT` (`5`), `EgresoSecurityAndFlowIT` (`L353-551`: límites `$1.000`, `1e50000000`, `NUMERIC(14,2)` intacto en BD, `HALF_UP` `1002.50 -> 1003`, borde medianoche `23:30-05:00` vs `00:15-05:00`, `6` `sort`, totales activos) | **Gate `E4` aprobado (`GO` §17)**. |
| `TC-SEC-01/02/03/07/08` | **Completado backend y aprobado por QA (`GO` §14–§17)** | `ModularArchitectureTest` (`10/10`, `AUD-E3-05` cerrado), `TreasuryAuditLoggerTest` (`2`), `EgresoSecurityAndFlowIT` (`L553-655`: CSRF `403`, escape `LIKE`, SQLi, `%00` `400`, XSS literal + `nosniff`, RFC 9457 sin stack traces ni SQL), auditoría fresca `THIRD-PARTY.txt` + `dependency-tree.txt` (`187` artefactos, `0` AGPL, `0` `itext`/`lowagie`) | **Gate `E4` aprobado (`GO` §17)** e integrado en `main` (`1da8bdb`). |

### 4.7 Estado de Cobertura Real de `E5` (`2026-12-10` — Cierre del Gate `E5 → E7/E8`, Aprobado por QA `GO` §20)

| Caso | Estado Real (`E5.1`–`E5.3`) | Evidencia Ejecutada (`345/345` OK en `01:03 min` en Tomcat `11.0.27` + PG `16.3`) | Seguimiento / Estado de Cierre |
|---|---|---|---|
| `TC-PDF-01..04` | **Completado y aprobado por QA (`GO` §18–§20)** | `ReciboEgresoTemplateTest` (`3`), `ReciboEgresoPdfServiceTest` (`4`), `JasperReciboEgresoRendererTest` (`3`), `ReciboEgresoPdfControllerWebMvcTest` (`4`), `CompanyConfigPersistenceIT` (`1`), `ReciboEgresoPdfIT` (`5` en `4.313 s`: RBAC 3 roles, `must_change_password` + CWE-436 `%61pi`, `activo=false` `401`+`Max-Age=0`, `SAMEORIGIN`+`CSP` exclusivos del PDF vs `DENY` en JSON, `ACTIVO`/`ANULADO` con texto + render visual 150 DPI `PDFRenderer`, `HALF_UP` sin mutar BD, `America/Bogota` con JVM en `UTC`, `100 %` fuentes Liberation embebidas, `< 150 KB`, negativos RFC 9457, concurrencia `12` hilos), `ModularArchitectureTest` (`13/13`), `THIRD-PARTY.txt` (`187` deps `0` AGPL) | **Gate `E5` aprobado (`GO` §20)**; pendiente commit `E5.3` y merge a `main`. |
| `TC-PDF-05` | **Condicionado a entrega `PD-03` (`E8`)** | Plantilla técnica parametrizable verificada; pendiente muestra física y logo oficial del propietario | Trazado para cierre visual en `E8`. |

---

## 5. Criterios de Bloqueo (`Go / No-Go`) por Etapa y Cierre de Ola 1

### 5.1 Política de Severidad
- **Crítica (NO-GO absoluto):** Corrupción/pérdida de datos, bypass auth/RBAC, SQLi/XSS/CSRF explotable, ruptura de inmutabilidad, consecutivo duplicado, error de redondeo/almacenamiento, PDF anulado sin marca, dependencia AGPL o secreto en Git.
- **Alta (NO-GO):** Funcionalidad clave inoperante, enumeración de usuarios, `must_change_password` inoperante, falla de concurrencia/rollback, fuga de stack traces/SQL.
- **Media (Go Condicionado):** Solo con plan de remediación registrado y riesgo residual aceptado por `migration-architect`.
- **Baja:** No bloqueante (backlog).

### 5.2 Gates por Etapa (`E0` → `E8`)
- **`E0` → `E1`:** `E0.1`–`E0.5` cerrados, `ADR-010` y `ADR-011` aprobados, 0 AGPL, aprobación explícita del propietario.
- **`E1` → `E2`:** `TC-DB-01..06` 100% verdes en PostgreSQL 16.3 `jafethsoft_test`, `clean-disabled: true` fuera de `test`, 0 secretos.
- **`E2` → `E3`:** `mvn verify` verde en `shared`, ArchUnit sin violaciones, `HALF_UP` y concurrencia 20 hilos verdes.
- **`E3` → `E4`/`E6`:** `TC-AUTH-01..05`, CSRF, anti-enumeración y `must_change_password` 100% verdes; 0 hallazgos Críticos/Altos.
- **`E4` → `E5`/`E7`:** `TC-RBAC-01..04`, `TC-IMM-01..05`, concurrencia HTTP y mínimo `$1.000` verdes.
- **`E5` → `E7`/`E8`:** `TC-PDF-01..04` verdes con PDFBox, cabeceras seguras, fuentes embebidas, 0 AGPL.
- **`E6` → `E7`:** Lint/test/build frontend verdes, 0 tokens en `localStorage`/`dist/`, accesibilidad base aprobada.
- **`E7` → `E8`:** Integración real Frontend + Backend + PostgreSQL + PDF (Anti-UI-Only) verde para los 3 roles.
- **Cierre Ola 1 (`E8` — `release-readiness.md`):** 100% suites verdes, 0 defectos Críticos/Altos, 100% RTM `TRZ-W1-01..06` en `probado`, SHA-256 `jafeth.mdb` intacto, backup/restore probado. Si `PD-03` ya fue entregado y aprobado visualmente → **`GO Completo`**; si solo faltara ajuste estético `PD-03` con `TC-PDF-01..04` verdes → **`GO Técnico Condicionado`**.
