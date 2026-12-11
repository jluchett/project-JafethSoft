# Plan Detallado de Implementación — Ola 1 (Piloto): JafethSoft Web

**Coordinador:** Arquitecto Principal (`migration-architect`)
**Fecha de creación:** 2026-11-27 *(actualizado el `2026-12-10` al cerrar Gate `E5 → E7/E8` — `E4` integrada en `main` `1da8bdb`; `E5.1` `84f995f`, `E5.2` `acd42a7`, `E5.3` aprobada por QA `GO` §20)*
**Estado:** **EN EJECUCIÓN SUPERVISADA (`E0`–`E4` aprobadas e integradas en `main` `1da8bdb`; Etapa `E5` completada y aprobada por auditoría independiente QA `GO` §20 en `feat/wave1-e5-backend-reporting` [`345/345` OK en Tomcat `11.0.27` + PG `16.3`, `187` deps `0` AGPL], pendiente autorización expresa para commit `E5.3` y `merge --no-ff` a `main`; `E6`–`E8` pendientes y NO iniciadas)**
**Documentos fuente vinculantes:**
- [AGENTS.md](../../AGENTS.md) y reglas en `.agents/rules/`
- [phase1-consolidated-report.md](../analysis/phase1-consolidated-report.md)
- [pilot-proposal.md](../analysis/pilot-proposal.md)
- [target-architecture.md](../architecture/target-architecture.md)
- [decisions.md](../architecture/decisions.md) (`ADR-001` a `ADR-011`) y [decisions-log.md](decisions-log.md) (`DEC-IMPL-01` a `DEC-IMPL-17`)
- [legacy-vs-target-rules-matrix.md](../analysis/legacy-vs-target-rules-matrix.md)
- [data-reconciliation-plan.md](../analysis/data-reconciliation-plan.md)
- [crystal-reports-inventory.md](../analysis/crystal-reports-inventory.md)

---

## 1. Propósito y Principios de Ejecución

Este plan gobierna la implementación incremental, supervisada y verificable de la **Ola 1 — Piloto** de la modernización de JafethSoft 1.0 (VB.NET 2008 / Access / Crystal Reports → Java 21 + Spring Boot `4.1.x` [`4.1.3`, `ADR-011`/`DEC-IMPL-13`] + React/Vite/TypeScript + PostgreSQL `16.3` + JasperReports `7.1.1`/OpenPDF 3.x).

### Reglas innegociables que rigen la Ola 1
1. **Protección total del sistema legado:** `legacy-vbnet/` y `legacy-vbnet/jafeth.mdb` permanecen en modo solo lectura estricto (SHA-256 verificado: `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`).
2. **Sin migración de datos históricos:** PostgreSQL inicia limpio con esquema normalizado y semillas controladas (`DC-01`, `ADR-002`).
3. **Continuidad de consecutivos sin fijar valores productivos aún:** `control_consecutivos` + `SELECT ... FOR UPDATE` en la misma transacción + `UNIQUE`. Valores semilla configurables en `dev`/`test`; los números definitivos los entregará el propietario antes de producción (`DC-02`, `ADR-007`).
4. **Inmutabilidad total de operaciones guardadas:** Sin endpoints `PUT`/`PATCH`/`DELETE` ni acciones UI de edición/eliminación sobre egresos; únicamente anulación por `Administrador` con `usuario`, `fecha`, `hora` y `motivo` obligatorio (`DC-04`, `ADR-003`).
5. **RBAC exacto en backend y frontend:** `01 Administrador` (consultar, crear, anular, administrar usuarios), `02 Contador` (exclusivamente consulta), `03 Vendedor` (consultar y crear; sin anulación ni administración de usuarios) (`DC-03`, `ADR-003`).
6. **Caja Menor y moneda COP:** Monto mínimo `$1.000` COP (`valor >= 1000.00`), almacenamiento `NUMERIC(14,2)` / `BigDecimal`, presentación en UI y PDF **sin decimales** redondeando con `RoundingMode.HALF_UP` sin modificar el valor almacenado, zona horaria `America/Bogota` (`DC-05`, `DC-07`, `ADR-008`).
7. **Documentos anulados en UI y PDF:** Aviso superior **`DOCUMENTO ANULADO`**, marca de agua diagonal **`ANULADO`** (en Recibo de Caja) y bloque visible de auditoría (**usuario, fecha, hora y motivo**) (`DC-08`, `ADR-004`).
8. **Flujo supervisado de 10 pasos por etapa:** Ninguna etapa inicia sin cierre y aprobación de la anterior; QA (`qa-security`) valida de forma independiente; ningún agente edita archivos simultáneamente con otro.

---

## 2. Mapa de Dependencias entre Etapas de la Ola 1

```mermaid
flowchart TD
    E0["Etapa 0: Higiene Git + Gate Técnico\n(Versiones, Licencias, Auth, Contratos)"]
    E1["Etapa 1: Entorno Local + Esquema PostgreSQL/Flyway\n(devops + database-specialist)"]
    E2["Etapa 2: Esqueleto Backend Modular + shared\n(Consecutivos FOR UPDATE, MoneyFormatter, NumberToWords)"]
    E3["Etapa 3: Backend auth\n(Login, Logout, Me, Fuerza Bruta, RBAC 3 roles)"]
    E4["Etapa 4: Backend treasury\n(Caja Menor / Egresos inmutables + Anulación Admin)"]
    E5["Etapa 5: Backend reporting + JRXML\n(recibo_egreso.jrxml + Font Extensions + PDF)"]
    E6["Etapa 6: Frontend Base + Sistema Visual + Auth\n(React/TS/Bootstrap 5, Layout, Componentes)"]
    E7["Etapa 7: Frontend Caja Menor / Egresos\n(Listado, Registro, Detalle Inmutable, Anulación, PDF)"]
    E8["Etapa 8: Verificación Integral QA/Seguridad\n(E2E, OWASP, Paridad, Cierre Ola 1)"]

    E0 --> E1
    E0 --> E6
    E1 --> E2
    E2 --> E3
    E3 --> E4
    E4 --> E5
    E3 --> E6
    E4 --> E7
    E5 --> E7
    E6 --> E7
    E5 --> E8
    E7 --> E8
```

> **Coordinación de paralelismo seguro:** Una vez aprobado el contrato OpenAPI en **E0** y completada **E3** (`auth`), `frontend-uiux` (en `frontend/`) puede avanzar en **E6** mientras `backend-java` (en `backend/`) implementa **E4** (`treasury`) y `reports-specialist` (en `reports/`) prepara el diseño JRXML de **E5**, manteniendo fronteras estrictas de carpetas sin solapamiento de archivos.

---

## 3. Desglose Detallado por Etapas, Tareas y Subtareas

### Etapa 0 (`E0`) — Higiene del Repositorio y Gate Técnico (Pre-Código)
**Objetivo:** Limpiar el estado Git de Fase 1, endurecer `.gitignore`, validar y fijar versiones exactas/licencias/arquitectura de sesión y publicar los contratos técnicos antes de escribir la primera línea de código.  
**Agentes participantes:** `migration-architect` (líder), `database-specialist`, `backend-java`, `frontend-uiux`, `reports-specialist`, `devops`, `qa-security`.

| ID | Tarea y Subtareas | Agente | Archivos / Alcance Permitido | Entregable Verificable |
|---|---|---|---|---|
| **E0.1** | **Higiene Git y cierre documental de Fase 1**<br>- Revisar y consolidar en commit los 8 archivos modificados de Ronda 2 en `documentation/`.<br>- Confirmar política de saltos de línea (`.gitattributes` LF) y endurecer `.gitignore` (Maven `target/`, Node `node_modules/`, `dist/`, `.env*`, logs, IDE, salidas PDF temporales) preservando `/legacy-vbnet`. | `migration-architect` + `devops` | `.gitignore`, `.gitattributes`, `documentation/` | Working tree limpio y commits ordenados de cierre Fase 1 + Plan Ola 1. |
| **E0.2** | **Gate Técnico: Versiones, Compatibilidad y Licencias**<br>- Validar versiones exactas: Java `21.0.6` (instalado), Spring Boot `3.4.x`/`3.5.x`, Maven `3.9.9` (instalado), PostgreSQL `16.x`, Flyway (`flyway-core` + `flyway-database-postgresql`), `springdoc-openapi`, React + Vite + TypeScript + Bootstrap 5.<br>- Validar compatibilidad de **Node `v26.13.0`** (instalado localmente) y política de ejecución PowerShell para `npm`.<br>- **Validación crítica JasperReports + OpenPDF:** definir rama exacta (`6.21.x` vs `7.0.x`), compatibilidad con Java 21 / Spring Boot 3.x, confirmación de **cero dependencias AGPL** (solo LGPL/MPL/Apache/MIT) y fuentes libres (OFL/Apache) para Font Extensions. | `migration-architect` + `backend-java` + `frontend-uiux` + `reports-specialist` + `devops` | `documentation/implementation/phase-2-technical-gate.md`, `documentation/architecture/decisions.md` | Matriz completa de versiones y licencias aprobada en `phase-2-technical-gate.md`. |
| **E0.3** | **Diseño de Autenticación, Sesión y Protección contra Fuerza Bruta**<br>- Evaluar y cerrar transporte de sesión (`HttpOnly Cookie` vs `JWT Bearer` de vida corta), protección CSRF/CORS, política de hashing (`BCrypt` cost >= 12 vs `Argon2id`), bloqueo progresivo/temporal por intentos fallidos, y bootstrap seguro del `Administrador` inicial por variables de entorno.<br>- Registrar decisión como `ADR-010`. | `migration-architect` + `backend-java` + `qa-security` | `documentation/implementation/phase-2-technical-gate.md`, `documentation/architecture/decisions.md` | `ADR-010` redactado y aprobado por el propietario. |
| **E0.4** | **Estrategia de Entorno Local (Docker vs PostgreSQL 16 Nativo)**<br>- Verificar ausencia actual de Docker en el equipo local y presencia de PostgreSQL `16.3`.<br>- Definir soporte dual: `docker-compose.yml` para entornos con Docker/CI y perfil reproducible para PostgreSQL `16.3` local con bases aisladas (`jafethsoft_dev`, `jafethsoft_test`), definiendo cómo correrán pruebas de integración (Testcontainers vs PostgreSQL local). | `devops` + `database-specialist` | `documentation/implementation/phase-2-technical-gate.md`, `documentation/implementation/decisions-log.md` | Estrategia de entorno local y de pruebas acordada sin bloqueos. |
| **E0.5** | **Contratos Pre-Código (Contract-First)**<br>- Especificar contrato OpenAPI 3 de Ola 1 (`auth` + `treasury/egresos` + `reporting/pdf` + `ProblemDetail`).<br>- Redactar modelo físico PostgreSQL de Ola 1 (`postgresql-target-model.md`) y definir ubicación única de migraciones Flyway.<br>- Redactar mapeo técnico de `recibo_egreso.jrxml` (`report-mapping.md`). | `migration-architect` + `database-specialist` + `reports-specialist` | `documentation/implementation/wave1-openapi-contract.md`, `documentation/architecture/postgresql-target-model.md`, `documentation/reports/report-mapping.md` | Contratos revisados por `backend-java`, `frontend-uiux` y `qa-security`. |

**Gate de Salida `E0`:** Aprobación explícita del propietario sobre `phase-2-technical-gate.md`, `ADR-010` y los contratos de `E0.5` antes de crear cualquier archivo de código.

---

### Etapa 1 (`E1`) — Entorno Local y Cimiento de Base de Datos (PostgreSQL + Flyway)
**Objetivo:** Contar con entorno PostgreSQL reproducible y migraciones Flyway idempotentes que implementen el esquema inicial de seguridad, empresa, consecutivos y `caja_menor`.  
**Agentes participantes:** `devops`, `database-specialist`, `qa-security`.

| ID | Tarea y Subtareas | Agente | Archivos / Alcance Permitido | Entregable Verificable |
|---|---|---|---|---|
| **E1.1** | **Configuración de entorno local y variables sin secretos**<br>- Crear `docker-compose.yml` (PostgreSQL 16 + `TZ=America/Bogota` + healthcheck).<br>- Crear `.env.example` documentando todas las variables requeridas (DB, `APP_BOOTSTRAP_ADMIN_*`, secretos de sesión/firma).<br>- Documentar instalación y operación local (Docker y PostgreSQL 16.3 nativo) en `documentation/operations/local-setup.md`. | `devops` | `docker-compose.yml`, `.env.example`, `documentation/operations/local-setup.md` | Entorno PostgreSQL levantado y documentado; 0 secretos en Git. |
| **E1.2** | **Migraciones Flyway iniciales (Bloque A + Bloque B)**<br>- `V1`: `perfiles` (`01 ADMINISTRADOR`, `02 CONTADOR`, `03 VENDEDOR`), `usuarios` (`id`, `codigo UNIQUE`, `nombre`, `password_hash`, `perfil_id FK`, `activo`, `must_change_password`, `failed_login_attempts`, `locked_until`, auditoría), `configuracion_empresa` (parámetros del emisor sin PII productiva), `control_consecutivos` (`tipo_documento PK`, `ultimo_numero`, `prefijo`, `updated_at`, semillas temporales para `CAJA_MENOR`, `FACTURA`, `CLIENTE`, `INGRESO`).<br>- `V2`: `caja_menor` (`id IDENTITY PK`, `numero BIGINT UNIQUE NOT NULL`, `nombre`, `valor NUMERIC(14,2) CHECK (valor >= 1000.00)`, `concepto`, `fecha TIMESTAMPTZ`, `letras`, `estado CHECK ('ACTIVO','ANULADO')`, `created_by FK`, `created_at TIMESTAMPTZ`, `anulado_por FK`, `anulado_en TIMESTAMPTZ`, `motivo_anulacion`, `CHECK` auditoría completa si `ANULADO`, FKs `ON DELETE RESTRICT`, índices por `fecha` y `estado`). | `database-specialist` | `database/migrations/` (o ruta Flyway unificada definida en `E0.5`), `documentation/architecture/postgresql-target-model.md` | Scripts DDL/semillas limpios, idempotentes y sin contraseñas hardcodeadas. |
| **E1.3** | **Validación independiente de esquema y restricciones negativas**<br>- Ejecutar migración desde cero sobre BD limpia.<br>- Probar rechazos de BD: egreso `< 1000.00`, `numero` duplicado, `estado` inválido, `ANULADO` sin `motivo_anulacion`/`anulado_por`/`anulado_en`, `DELETE` de usuario referenciado (`ON DELETE RESTRICT`). | `qa-security` | `documentation/qa/test-plan.md`, `documentation/implementation/progress.md` | Evidencia de ejecución Flyway + pruebas negativas 100% verdes. |

---

### Etapa 2 (`E2`) — Esqueleto Backend Modular y Módulo `shared`
**Objetivo:** Construir la base Maven del monolito modular Java 21 / Spring Boot `4.1.x` (`4.1.3`, `ADR-011`/`DEC-IMPL-13`) y los servicios transversales críticos (`ConsecutiveService`, `MoneyFormatter`, `NumberToWordsService`, `ProblemDetail`, `America/Bogota`).
**Agentes participantes:** `backend-java`, `qa-security`.

| ID | Tarea y Subtareas | Agente | Archivos / Alcance Permitido | Entregable Verificable |
|---|---|---|---|---|
| **E2.1** | **Bootstrap Maven y estructura modular**<br>- Configurar `backend/pom.xml` con versiones aprobadas en `E0.2`.<br>- Crear paquetes `com.jafethsoft.{shared,auth,treasury,reporting}` con capas `web/application/domain/infrastructure`.<br>- Configurar `application.yml`, `application-dev.yml`, `application-test.yml`, zona horaria `America/Bogota` (`Clock` inyectable, Jackson, JDBC/Hibernate), `GlobalExceptionHandler` con `ProblemDetail` (RFC 7807/9457), `Correlation-ID` en logs, OpenAPI 3 y Actuator health.<br>- Añadir reglas ArchUnit para validar fronteras entre módulos y capas. | `backend-java` | `backend/pom.xml`, `backend/src/main/**`, `backend/src/test/**` | `mvn test` verde, arranque limpio con Flyway y ArchUnit activo. |
| **E2.2** | **Servicios transversales en `shared`**<br>- `ConsecutiveService`: lectura provisional (`ultimo_numero + 1` sin bloqueo) y asignación definitiva (`SELECT ... FOR UPDATE` en `control_consecutivos` dentro de `@Transactional` existente).<br>- `MoneyFormatter`: formato COP sin decimales con `RoundingMode.HALF_UP` sin alterar el `BigDecimal` de 2 decimales.<br>- `NumberToWordsService`: conversión exacta a español (`>= 1.000` hasta cientos de millones, corrigiendo `DOCIENTOS`, `TRECIENTOS`, `SIECIENTOS`, `VENTI`, `TRENTA`, `ONCEMIL`, `CIEN UNO` de `simbolos()`). | `backend-java` | `backend/src/main/java/com/jafethsoft/shared/**`, `backend/src/test/java/com/jafethsoft/shared/**` | Servicios implementados y documentados en `documentation/implementation/module-shared.md`. |
| **E2.3** | **Pruebas unitarias, precisión y concurrencia (`shared`)**<br>- Suite unitaria exhaustiva para `MoneyFormatter` (`1234.49 -> 1.234`, `1234.50 -> 1.235`, `BigDecimal` intacto) y `NumberToWordsService`.<br>- Prueba de integración multi-hilo (ej. 20 hilos simultáneos) sobre `ConsecutiveService` contra PostgreSQL real: 0 duplicados, secuencia contigua, y prueba de rollback inducido sin huecos. | `backend-java` -> revisión `qa-security` | `backend/src/test/**`, `documentation/implementation/progress.md` | Evidencia de `mvn test` con pruebas de concurrencia y rollback aprobadas. |

---

### Etapa 3 (`E3`) — Módulo `auth` (Autenticación, Sesión Segura, Fuerza Bruta y RBAC)
**Objetivo:** Implementar autenticación real sobre Spring Security `7.1.3` (BOM Spring Boot `4.1.3`), gestión segura de contraseñas (`Argon2id`), protección contra fuerza bruta/rate limit por IP, guardia `must_change_password` y control de acceso por los 3 roles confirmados (`ADR-003`, `ADR-010`, `DEC-IMPL-14`).  
**Agentes participantes:** `backend-java`, `database-specialist` (verificación esquema `V1`), `qa-security`, `migration-architect`.

| ID | Tarea y Subtareas | Agente | Archivos / Alcance Permitido | Entregable Verificable |
|---|---|---|---|---|
| **E3.1** | **Dependencias Maven, persistencia de identidad (`V1`), `Argon2id` y bootstrap seguro** *(Cerrada y aprobada — commits `33dc704`, `906abe3`)*<br>- Añadir `spring-boot-starter-security`, `spring-boot-starter-security-test` y `org.bouncycastle:bcprov-jdk18on:1.87` (MIT) en `backend/pom.xml`, auditando licencias (`0` AGPL).<br>- Configurar perfiles YAML (`server.servlet.session.*`, `server.forward-headers-strategy: none`, `app.auth.*`, `secure: true` literal en `prod`, `bootstrap.enabled: false` en `test`, preservando `clean-disabled: true` literal fuera de `test`) y línea base *fail-closed* de seguridad.<br>- Modelar `auth.domain` y persistencia JPA/SQL parametrizada (`PerfilEntity`, `UsuarioEntity` con `short` para `SMALLINT` y `Instant` para `TIMESTAMPTZ`, `JOIN FETCH u.perfil`, `UPDATE` atómicos) 100 % compatible con `V1` y `ddl-auto=validate` (`0` cambios en `database/migrations/`).<br>- Configurar `DelegatingPasswordEncoder` con `Argon2id` (`m=19456 KiB, t=2, p=1, salt=16, hash=32`) y `AdminBootstrapRunner` idempotente (`pg_advisory_xact_lock` + `COUNT(*) = 0` + `ON CONFLICT DO NOTHING`) y *fail-fast* (`SEC-E1-01`). | `backend-java` -> revisión `qa-security` | `backend/pom.xml`, `backend/src/main/resources/application*.yml`, `backend/src/main/java/com/jafethsoft/auth/**`, `backend/src/test/**`, `documentation/implementation/wave1-openapi-contract.md`, `decisions-log.md` | **Aprobada (`GO` §10):** `181/181` OK, `SEC-E1-01` cerrado, `0` AGPL (`33dc704`, `906abe3`). |
| **E3.2** | **Remediación `E3.1`, Spring Security `7.1.3`, sesión (`30m`/`8h`), CSRF SPA, fuerza bruta/rate limit y endpoints REST** *(Cerrada y aprobada — commits `3c7ac2c`, `4008730`)*<br>- Remediar `SEC-E3-01` (CORS *fail-closed* sin `localhost` en base/`prod` + rechazo `*`), `QA-E3-02` (`authentication-failed`), `SEC-E3-03` (separación `api-docs`/`swagger-ui`) y `SEC-E3-04` (`AND activo = TRUE`, rechazo ISO control, guarda `maxAttempts >= 1`).<br>- Integrar `ProblemDetailFactory` en `shared.web`, relanzar `AuthenticationException`/`AccessDeniedException` en `GlobalExceptionHandler` (`TC-SEC-07`, sin violar ArchUnit `shared` ↛ `auth`) y añadir regla ArchUnit de pureza `..domain..`.<br>- Configurar `SecurityFilterChain`, `@EnableMethodSecurity`, CORS restrictivo sin `*`, headers, CSRF SPA (`CookieCsrfTokenRepository.withHttpOnlyFalse()` + `SpaCsrfTokenRequestHandler` + `CsrfCookieFilter`), sesión `30m`/absoluta `8h` (`JAFETH_SESSION_CREATED_AT`), rotación `changeSessionId()`/`XSRF-TOKEN`, `ActiveUserSessionRegistry` (`QA-E3-06`) y `RoleInfo Serializable` (`QA-E3-07`).<br>- Implementar anti-enumeración (`401` + `DUMMY_PASSWORD_HASH` Argon2id), `Argon2id` fuera de transacciones JDBC (`QA-E3-08`), bloqueo atómico (`REQUIRES_NEW`), rate limiter acotado en memoria (`20 req / 15m` `remoteAddr`, `10_000` IPs), filtros con `PathPatternRequestMatcher` (mitigación CWE-436 `SEC-E3-05`) + revalidación global de `activo`, y endpoints `GET /csrf`, `POST /login`, `POST /logout`, `GET /me`, `POST /change-password` (`204`, `12..128` chars). | `backend-java` -> revisión `qa-security` | `backend/src/main/java/com/jafethsoft/shared/web/**`, `backend/src/main/java/com/jafethsoft/shared/config/OpenApiConfig.java`, `backend/src/main/java/com/jafethsoft/auth/**`, `backend/src/test/**`, `documentation/implementation/module-auth.md` | **Aprobada (`GO` §11 Ronda 2) y Cerrada (`3c7ac2c`, `4008730`):** `224/224` OK (`206` Surefire + `18` Failsafe en PG `16.3`), `8/8` hallazgos cerrados, `module-auth.md`. |
| **E3.3** | **Endurecimiento de sesiones (`30m`/`8h` por `Clock` + `revokeAllSessions`) y pruebas de integración reales (`*IT.java` en Tomcat 11 + PostgreSQL `16.3`)** *(Cerrada y aprobada — commits `cdf0bd1`, `b21208e`)*<br>- Incorporar `app.auth.session.idle-timeout` (`30m`) controlado por `Clock` (`JAFETH_SESSION_LAST_ACCESSED_AT`) en `AbsoluteSessionExpirationFilter`/`HttpSessionManager` y `revokeAllSessions` en `ActiveUserSessionRegistry`/`MustChangePasswordGuardFilter`.<br>- Ejecutar `BruteForceAndRateLimitIT` y `AuthFlowSecurityIT` con `MutableTestClock` (`0` `Thread.sleep`) sobre servidor Tomcat 11 (`RANDOM_PORT`) y PG `16.3` cubriendo líneas A–F: concurrencia `12` hilos en bloqueo y `8` hilos en bootstrap, expiraciones `30m`/`8h`, rotación + revocación multi-sesión + preservación `8h`, expulsión inmediata `activo=false`, anti-spoofing `X-Forwarded-For`/`X-Real-IP`/`Forwarded` y matriz RBAC de los 3 roles + `must_change_password`. | `backend-java` -> revisión `qa-security` | `backend/src/main/java/com/jafethsoft/auth/**`, `backend/src/main/resources/application.yml`, `backend/src/test/java/com/jafethsoft/auth/**`, `documentation/implementation/module-auth.md` | **Aprobada (`GO` §12) y Cerrada (`cdf0bd1`, `b21208e`):** `234/234` OK (`207` Surefire + `27` Failsafe en PG `16.3`), `0` hallazgos técnicos abiertos. |
| **E3.4** | **Auditoría integral, remediaciones (`E3.4.1`), verificación (`E3.4.2`), auditoría independiente (`E3.4.3`) y cierre documental del Gate `E3` → `E4`/`E6` (`E3.4.4`)** *(Cerrada e integrada en `main` `37fedb6` — commits `96c3bde`, `4ec8443`)*<br>- Remediaciones `E3.4.1`: `AUD-E3-01` (recuperación de rutas públicas ante sesiones obsoletas preservando CSRF obligatorio), `AUD-E3-02` (atomicidad concurrente por `userId` en `ActiveUserSessionRegistry` con `invalidate()` fuera de `compute(...)`), `SEC-E3-10` (log `PASSWORD_CHANGE_FAILED`), `AUD-E3-06` (*fail-fast* `BruteForce`) y `AUD-E3-03(b)` (`@Parameter(hidden = true)` en `CsrfToken`).<br>- Verificación `E3.4.2` y auditoría independiente `E3.4.3`: `mvn clean verify` `239/239` OK (`210` Surefire + `29` Failsafe en PG `16.3`), `187` deps `0` AGPL, `0` secretos, SHA-256 `jafeth.mdb` intacto, cierre `DOC-E3-09`, `DEC-IMPL-16` y sincronización documental `E3.4.4`. | `backend-java` + `qa-security` + `migration-architect` | `backend/src/main/java/com/jafethsoft/auth/**`, `backend/src/test/java/com/jafethsoft/auth/**`, `documentation/` (`11` documentos de cierre `E3.4.4`) | **Cerrada e integrada en `main` (`37fedb6`, `GO` §13):** `239/239` OK, `5/5` hallazgos `E3.4.1` + `DOC-E3-09` cerrados, `0` hallazgos Críticos/Altos/Medios abiertos. |

---

### Etapa 4 (`E4`) — Módulo `treasury` (Backend Caja Menor / Egresos)
**Objetivo:** Implementar la lógica completa de Caja Menor / Egresos con inmutabilidad estricta, consecutivo provisional vs atómico, monto mínimo `$1.000` COP y anulación auditada exclusiva de Administrador (`DEC-IMPL-17`).  
**Agentes participantes:** `migration-architect`, `database-specialist` (revisión diseño SQL/`V2`), `backend-java`, `qa-security`.  
**Rama de trabajo:** `feat/wave1-e4-backend-treasury` (creada desde `main` `37fedb6`).

| ID | Tarea y Subtareas | Agente | Archivos / Alcance Permitido | Entregable Verificable |
|---|---|---|---|---|
| **E4.1** | **Alineación pre-`E4` (`DEC-IMPL-17`), dominio puro `treasury.domain` y persistencia/consultas `treasury.infrastructure`** *(Cerrada y aprobada — commit `9978342`)*<br>- Registrar `DEC-IMPL-17` y alinear `wave1-openapi-contract.md` §4.<br>- Validar con `database-specialist` mapeo `CajaMenorEntity` 1:1 con `V2` (`ddl-auto=validate`), índices, rangos semiabiertos `[inicio, fin)` `America/Bogota`, escape `%`/`_`/`\` en `ILIKE` y `SELECT ... FOR UPDATE` (`lock_timeout = '5s'`).<br>- Implementar `treasury.domain` (0 Spring/JPA, incluyendo modelo/puerto reutilizable en `E5`) y `treasury.infrastructure.persistence` resolviendo `creadoPor`/`anuladoPor` sin acoplar a `auth.infrastructure`.<br>- Pruebas unitarias de dominio y `CajaMenorPersistenceIT` contra PostgreSQL `16.3` (`jafethsoft_test`), con `0` cambios en `database/migrations/` ni `backend/pom.xml`. | `migration-architect` + `database-specialist` + `backend-java` -> revisión `qa-security` | `backend/src/main/java/com/jafethsoft/treasury/{domain,infrastructure}/**`, `backend/src/test/java/com/jafethsoft/treasury/**`, `backend/src/test/java/com/jafethsoft/auth/web/AuthControllerWebMvcTest.java` *(parche `QA-E4-01`)*, `documentation/implementation/{decisions-log,wave1-openapi-contract,progress,implementation-plan}.md`, `documentation/qa/security-findings.md` | **Cerrada (`GO` §14.4, `9978342`):** `295/295` OK en PG `16.3` (`6/6` hallazgos cerrados). |
| **E4.2** | **Casos de uso `treasury.application`, API REST `treasury.web`, endurecimiento ArchUnit (`AUD-E3-05`) y `module-treasury.md`** *(Cerrada y aprobada — commit `525e9ae`)*<br>- `EgresoService` + `TreasuryAuditLogger`: provisional, creación atómica (`>= 1000.00`, `scale <= 2`, `<= 999_999_999_999.00`, `NumberToWordsService`, `ConsecutiveService` `FOR UPDATE`), listado/detalle filtrables y anulación exclusiva `ADMIN` (`FOR UPDATE`, `409 Conflict` si ya `ANULADO`, `motivo` 5..500 chars sin control ISO).<br>- `EgresoController` con los 5 endpoints exactos (`GET /siguiente-numero-provisional`, `POST /`, `GET /`, `GET /{numero}`, `POST /{numero}/anular`), DTOs `record`, `@PreAuthorize`, OpenAPI 3 limpio (`AUD-E3-03`) y **cero endpoints `PUT`/`PATCH`/`DELETE`**.<br>- Endurecer `ModularArchitectureTest` (`AUD-E3-05`), crear `EgresoServiceTest`, `EgresoControllerWebMvcTest` y `documentation/implementation/module-treasury.md`. | `backend-java` -> revisión `qa-security` | `backend/src/main/java/com/jafethsoft/treasury/{application,web}/**`, `backend/src/test/java/com/jafethsoft/{treasury,architecture}/**`, `documentation/implementation/module-treasury.md`, `documentation/implementation/progress.md`, `documentation/qa/security-findings.md` | **Cerrada (`GO` §15, `525e9ae`):** `314/314` OK en PG `16.3`, `AUD-E3-05` cerrado (`10/10` ArchUnit), `module-treasury.md`. |
| **E4.3** | **Suites exhaustivas de integración real en Tomcat 11 + PostgreSQL `16.3` (`*IT.java`) y matriz de regresión QA** *(Cerrada y aprobada — commit `6023c93`)*<br>- `TC-RBAC-01..04` (4 identidades × 5 endpoints + `must_change_password` + inactivo `activo = FALSE`).<br>- `TC-IMM-01..05` (`PUT`/`PATCH`/`DELETE` `405`/`404`, conservación de 9 campos originales al anular, motivo inválido `"  1234  "` `400`, re-anulación secuencial y concurrente `8` hilos `409`, inexistente `404`).<br>- `TC-MON-01..03` (límites `$1.000`, `NUMERIC(14,2)` intacto vs `HALF_UP`, borde medianoche `America/Bogota`).<br>- `TC-CON-01/02/04` (provisional sin reserva, cambio provisional vs definitivo, concurrencia HTTP real `20` hilos).<br>- `TC-SEC-01/02/03/07` (CSRF, SQLi/wildcards `LIKE`, XSS literal, `ProblemDetail`) + `documentation/qa/regression-matrix.md`. | `backend-java` + `qa-security` | `backend/src/test/java/com/jafethsoft/treasury/integration/**`, `documentation/qa/{regression-matrix,security-findings,test-plan}.md`, `documentation/implementation/{module-treasury,progress}.md` | **Cerrada (`GO` §16, `6023c93`):** `322/322` OK en Tomcat `11` + PG `16.3`, `0` hallazgos nuevos, `regression-matrix.md`. |
| **E4.4** | **Auditoría consolidada QA/Seguridad y cierre documental del Gate `E4 → E5/E7`** *(Completada y aprobada por QA `GO` §17 — pendiente commit documental y merge a `main`)*<br>- Re-ejecución limpia `mvn clean verify` sobre `6023c93` (`322/322` OK en `55.075 s`), auditoría fresca de licencias `THIRD-PARTY.txt`/`dependency-tree.txt` (`187` deps `0` AGPL, `0` `itext`/`lowagie`), `0` secretos, SHA-256 `jafeth.mdb` intacto.<br>- Dictamen consolidado independiente `qa-security` (`GO` §17, `DOC-E4-05` cerrado) y sincronización documental integral (RTM `TRZ-W1-03`/`TRZ-W1-04` en `aprobado`). | `qa-security` + `migration-architect` | `documentation/**` (`9` documentos de cierre `E4.4`; `0` cambios de código) | **Aprobada por QA (`GO` §17):** `322/322` OK, `187` deps `0` AGPL, `0` hallazgos Críticos/Altos/Medios abiertos *(pendiente autorización de commit `E4.4` y `merge --no-ff` a `main`)*. |

---

### Etapa 5 (`E5`) — Módulo `reporting` (JasperReports `recibo_egreso.jrxml` + PDF)
**Objetivo:** Reconstruir manualmente `rpt_egreso.rpt` como `recibo_egreso.jrxml` con Font Extensions portables, presentación COP sin decimales y tratamiento visual completo para documentos anulados.  
**Agentes participantes:** `reports-specialist`, `backend-java`, `qa-security`.

| ID | Tarea y Subtareas | Agente | Archivos / Alcance Permitido | Entregable Verificable |
|---|---|---|---|---|
| **E5.1** | **Plantilla `recibo_egreso.jrxml` y Font Extensions** *(Cerrada y aprobada — commit `84f995f`)*<br>- Creada `reports/templates/recibo_egreso.jrxml` (JRXML 7.1.1, `0 <queryString>`, `markup="none"`, `StretchHeight`, `DOCUMENTO ANULADO`, `<background>` con `usingCache="true"` y bloque `INFORMACIÓN DE ANULACIÓN`) + Font Extensions oficiales (`Liberation Sans` v2.1.5 SIL OFL 1.1 + `Liberation Sans Narrow` v1.07.6 GPL-2.0 con Font Exception) mapeados vía `<resources>` en `backend/pom.xml`. | `reports-specialist` + `qa-security` | `reports/**`, `backend/pom.xml`, `ReciboEgresoTemplateTest.java`, `documentation/` | **Cerrada (`GO` §18, `84f995f`):** `15/15` OK, `100 %` fuentes embebidas, `0` AGPL. |
| **E5.2** | **Servicio Java `ReciboEgresoPdfService`, `configuracion_empresa` y endpoint REST** *(Cerrada y aprobada — commit `acd42a7`)*<br>- Implementado dominio puro `reporting.domain`, `JdbcCompanyConfigRepository`, `JasperTemplateRegistry` (compilación única), `WatermarkImageFactory` (PNG diagonal con `Liberation Sans Bold`), `JasperReciboEgresoRenderer` (anti-Path-Traversal), `ReciboEgresoPdfService`, `ReciboEgresoPdfController` (`GET /api/v1/egresos/{numero}/pdf`), `ReportingExceptionHandler`, cabeceras `DEC-IMPL-18` en `SecurityConfig` y `ModularArchitectureTest` (`13` reglas). | `backend-java` + `qa-security` | `backend/src/main/java/com/jafethsoft/reporting/**`, `SecurityConfig.java`, `backend/src/test/**`, `documentation/implementation/module-reporting.md` | **Cerrada (`GO` §19, `acd42a7`):** `340/340` OK en PG `16.3`, `13/13` ArchUnit, `0` hallazgos abiertos. |
| **E5.3** | **Suite HTTP E2E `ReciboEgresoPdfIT`, inspección visual, licencias y cierre Gate `E5 → E7/E8`** *(Completada y aprobada por QA `GO` §20 — pendiente commit y merge a `main`)*<br>- `ReciboEgresoPdfIT` (`5/5` en Tomcat `11.0.27` + PG `16.3`): RBAC 3 roles, `must_change_password`/CWE-436, `activo=false`, `SAMEORIGIN`+`CSP` vs `DENY`, `ACTIVO`/`ANULADO` con texto + render visual 150 DPI (`PDFRenderer`), `HALF_UP`, `America/Bogota` con JVM en `UTC`, concurrencia `12` hilos; `THIRD-PARTY.txt` (`187` deps `0` AGPL); SHA-256 `jafeth.mdb` intacto.<br>- *Nota:* El cierre estético definitivo `PD-03` queda trazado para `E8`. | `backend-java` + `qa-security` + `reports-specialist` | `ReciboEgresoPdfIT.java`, `documentation/**` (`8` docs de cierre) | **Aprobada por QA (`GO` §20):** `345/345` OK, `187` deps `0` AGPL, `0` hallazgos abiertos *(pendiente commit `E5.3` y `merge --no-ff` a `main`)*. |

---

### Etapa 6 (`E6`) — Frontend Plataforma Base, Sistema Visual y Autenticación
**Objetivo:** Crear la aplicación web moderna en React + Vite + TypeScript + Bootstrap 5 con sistema visual corporativo propio parametrizable, autenticación segura, layout responsivo y componentes compartidos.  
**Agentes participantes:** `frontend-uiux`, `qa-security`.

| ID | Tarea y Subtareas | Agente | Archivos / Alcance Permitido | Entregable Verificable |
|---|---|---|---|---|
| **E6.1** | **Inicialización del proyecto y Sistema Visual Corporativo**<br>- Inicializar `frontend/` con Vite + React + TypeScript + Bootstrap 5 + Vitest/Testing Library.<br>- Definir tokens CSS corporativos parametrizables (colores provisionales neutros/institucionales, tipografía, espaciado, elevación, estados semánticos) sin inventar logo definitivo (`documentation/implementation/design-system.md`). | `frontend-uiux` | `frontend/package.json`, `frontend/vite.config.ts`, `frontend/src/shared/styles/**`, `documentation/implementation/design-system.md` | `npm run build` y `npm test` verdes. |
| **E6.2** | **Capa HTTP, Autenticación y Protección de Rutas**<br>- Cliente HTTP tipado (`src/app/api/`) con soporte para el transporte de sesión aprobado en `ADR-010`, parser de `ProblemDetail` y manejo centralizado de `401`/`403`.<br>- `AuthContext`, pantalla de Login (accesible por teclado, sin enumeración, manejo de bloqueo temporal) y `ProtectedRoute` por rol. | `frontend-uiux` | `frontend/src/app/**`, `frontend/src/features/auth/**`, `documentation/implementation/module-frontend-shell.md` | Flujo completo login -> `/me` -> navegación -> logout funcional. |
| **E6.3** | **Layout Responsivo y Componentes Reutilizables**<br>- Shell empresarial responsivo (sidebar filtrado por rol, header con identidad del usuario/rol y botón de salida).<br>- Componentes reutilizables en `src/shared/components/`: `DataTable` paginada, `CurrencyDisplay` (COP sin decimales `HALF_UP`), `BogotaDateTime`, `VoidedDocumentBanner` (`DOCUMENTO ANULADO` + marca `ANULADO`/`ANULADA` + auditoría), `AnnulmentModal` (motivo obligatorio), `PdfPreviewModal` / descarga segura, estados `loading`/`empty`/`error`. | `frontend-uiux` | `frontend/src/shared/**` | Pruebas unitarias de componentes (redondeo COP, banner anulado, modal motivo) verdes. |
| **E6.4** | **Revisión QA, accesibilidad y seguridad Frontend Base**<br>- Verificar contraste, navegación por teclado, atributos ARIA, manejo seguro de sesión (sin secretos/tokens expuestos indebidamente) y renderizado por rol. | `qa-security` | `documentation/qa/security-findings.md`, `documentation/implementation/progress.md` | Aprobación QA del Shell Frontend. |

---

### Etapa 7 (`E7`) — Frontend Módulo Caja Menor / Egresos
**Objetivo:** Implementar la experiencia web completa de Caja Menor conectada a los endpoints reales de `treasury` y `reporting`.  
**Agentes participantes:** `frontend-uiux`, `qa-security`.

| ID | Tarea y Subtareas | Agente | Archivos / Alcance Permitido | Entregable Verificable |
|---|---|---|---|---|
| **E7.1** | **Listado filtrable y paginado de Egresos**<br>- Vista principal con filtros (número, rango de fechas `America/Bogota`, beneficiario, estado `ACTIVO`/`ANULADO`), paginación, badges de estado, montos COP sin decimales y acceso a detalle/PDF.<br>- Botón "Nuevo egreso" visible solo para `ADMIN` y `SELLER` (oculto para `ACCOUNTANT`). | `frontend-uiux` | `frontend/src/features/treasury/**` | Listado conectado a `GET /api/v1/egresos` con pruebas de UI. |
| **E7.2** | **Formulario de Registro de Nuevo Egreso**<br>- Al abrir, consulta `GET /api/v1/egresos/siguiente-numero-provisional` y lo muestra claramente rotulado como **Número provisional (puede cambiar al guardar)**.<br>- Campos obligatorios (`Pagado a`, `Valor >= $1.000`, `Concepto`), validación en tiempo real coherente con backend.<br>- Al guardar (`POST /api/v1/egresos`): muestra confirmación con el número definitivo; si difiere del provisional, presenta aviso destacado; permite abrir/descargar de inmediato el PDF. | `frontend-uiux` | `frontend/src/features/treasury/**` | Flujo de creación probado con escenario nominal, `< $1.000` y cambio de consecutivo. |
| **E7.3** | **Detalle Inmutable, Anulación Exclusiva Admin y Visor PDF**<br>- Pantalla de detalle sin ninguna acción de edición ni eliminación.<br>- Acción "Ver / Descargar Recibo PDF" disponible para los 3 roles.<br>- Acción "Anular egreso" disponible únicamente para `ADMIN` sobre egresos `ACTIVO`, abriendo `AnnulmentModal` con motivo obligatorio y confirmación explícita.<br>- Si el egreso está `ANULADO`, mostrar en cabecera **`DOCUMENTO ANULADO`**, marca visual **`ANULADO`** y tarjeta de auditoría (**usuario, fecha, hora y motivo**). | `frontend-uiux` | `frontend/src/features/treasury/**`, `documentation/implementation/module-frontend-treasury.md` | Flujo completo validado para los 3 roles y ambos estados (`ACTIVO`/`ANULADO`). |

---

### Etapa 8 (`E8`) — Verificación Integral QA/Seguridad, Operación y Cierre de Ola 1
**Objetivo:** Certificar de forma independiente la calidad funcional, de seguridad, de reportes y operativa de toda la Ola 1 antes de pasar a la Ola 2.  
**Agentes participantes:** `qa-security`, `devops`, `reports-specialist`, `migration-architect`.

| ID | Tarea y Subtareas | Agente | Archivos / Alcance Permitido | Entregable Verificable |
|---|---|---|---|---|
| **E8.1** | **Pruebas E2E, Paridad y Regresión completa de Ola 1**<br>- Ejecutar pruebas E2E integradas (Backend + PostgreSQL + PDF + Frontend) cubriendo los 3 roles (`Administrador`, `Contador`, `Vendedor`), creación concurrente, inmutabilidad, anulación y PDF activo/anulado.<br>- Completar matriz de regresión y equivalencia frente a `frm_controlacceso`, `frm_esc`, `frm_cajamenor` y `rpt_egreso.rpt`. | `qa-security` | `documentation/qa/regression-matrix.md`, `documentation/qa/test-plan.md` | 100% de criterios de aceptación de `pilot-proposal.md` con evidencia reproducible. |
| **E8.2** | **Auditoría de Seguridad OWASP / ASVS de Ola 1**<br>- Verificar autenticación, RBAC backend/frontend, SQLi, XSS, CSRF, headers HTTP, gestión de secretos, exposición de errores (`ProblemDetail`), logs sin credenciales y permisos de descarga PDF. | `qa-security` | `documentation/qa/security-findings.md` | 0 vulnerabilidades críticas o altas abiertas. |
| **E8.3** | **Automatización de verificación, CI y Backup/Restore**<br>- Documentar procedimiento de backup/restore PostgreSQL (`pg_dump`/`pg_restore`) y rollback forward-only.<br>- Preparar comandos/workflow reproducibles de build y pruebas (`mvn verify`, `npm run lint`, `npm test`, `npm run build`). | `devops` | `documentation/operations/backup-restore.md`, `documentation/operations/deployment.md`, `.github/workflows/` (si se aprueba) | Build y verificación reproducibles documentados. |
| **E8.4** | **Cierre visual PDF (`PD-03`) y Dictamen de Salida Ola 1**<br>- Si el propietario ya entregó muestra `rpt_egreso`, logo, papel y datos vigentes del emisor (`PD-03`), ajustar `recibo_egreso.jrxml` y validar visualmente; si no, emitir cierre técnico con excepción documentada de ajuste visual pendiente.<br>- Consolidar `release-readiness.md`, actualizar RTM en `progress.md` y presentar informe de cierre de Ola 1. | `migration-architect` + `qa-security` + `reports-specialist` | `documentation/qa/release-readiness.md`, `documentation/implementation/progress.md` | Acta de cierre de Ola 1 lista para aprobación del propietario. |

---

## 4. Propiedad de Carpetas por Agente (Prevención de Conflictos)

Para cumplir la regla de evitar ediciones simultáneas sobre los mismos archivos:

| Agente | Carpetas / Archivos en Propiedad Exclusiva | Restricciones |
|---|---|---|
| `migration-architect` | `documentation/architecture/decisions.md`, `documentation/architecture/target-architecture.md`, `documentation/implementation/implementation-plan.md`, `progress.md`, `decisions-log.md`, `phase-2-technical-gate.md`, `wave1-openapi-contract.md` | Coordina contratos y aprueba cambios transversales; no implementa módulos completos directamente. |
| `database-specialist` | `database/migrations/**`, `documentation/architecture/postgresql-target-model.md` | No ejecuta DDL/DML destructivo ni modifica `legacy-vbnet/`. |
| `backend-java` | `backend/**`, `documentation/implementation/module-{shared,auth,treasury,reporting}.md` | Respeta contrato OpenAPI y esquema revisado por `database-specialist`; no modifica `frontend/`. |
| `reports-specialist` | `reports/**`, `documentation/reports/report-mapping.md` | Entrega `.jrxml` y Font Extensions; coordina contrato DTO con `backend-java`. |
| `frontend-uiux` | `frontend/**`, `documentation/implementation/design-system.md`, `module-frontend-*.md` | Consume exclusivamente contrato OpenAPI aprobado; no modifica `backend/`. |
| `devops` | `docker-compose.yml`, `.env.example`, `.gitignore`, `.gitattributes`, `documentation/operations/**` | Sin secretos en Git; sin despliegues a producción. |
| `qa-security` | `documentation/qa/**`, `documentation/implementation/testing-strategy.md` (más suites de prueba QA designadas) | Opera de forma independiente; reporta defectos reproducibles sin modificar código productivo salvo asignación explícita. |

---

## 5. Dependencias Arquitectónicas con Olas Futuras (Olas 2, 3 y 4)

Aunque la Ola 1 se enfoca únicamente en Plataforma Base + Caja Menor, varias decisiones de diseño en Ola 1 preparan el terreno limpio para las Olas 2–4 y evitan retrabajo:

| Dependencia Inter-Olas | Qué debemos prever desde ahora | Impacto si no se prevé |
|---|---|---|
| **Ola 1 → Ola 2 (Maestros)** | `perfiles`, `usuarios`, `configuracion_empresa`, `control_consecutivos`, el esquema de auditoría (`created_by`, `created_at`) y el Shell/Design System React se reutilizarán tal cual en `auth/users` y `catalog`. | Refactorización de tablas base y componentes compartidos. |
| **Ola 1 → Ola 3 (Facturación y Abonos)** | 1) `control_consecutivos` debe crearse genérica por `tipo_documento` (`CAJA_MENOR`, `FACTURA`, `CLIENTE`, `INGRESO`).<br>2) `NumberToWordsService` debe soportar los rangos completos de facturación (cientos de millones) y sufijo configurable.<br>3) Los componentes frontend `VoidedDocumentBanner` y `AnnulmentModal` deben parametrizar el texto de marca de agua (`ANULADO` para egresos/abonos vs `ANULADA` para facturas).<br>4) `configuracion_empresa` debe contemplar los campos del emisor necesarios tanto para `recibo_egreso.jrxml` como para `cuenta_cobro.jrxml` (NIT, régimen, dirección, teléfonos, email, textos legales, rutas/referencias a logo y firma). | Duplicación de código y migraciones correctivas en Ola 3. |
| **Ola 3 ↔ Ola 4 (CRÍTICA: Anulación de Facturas y Base de Inventario)** | Por `DC-11` y `DC-12` (`ADR-009`), al implementar **Facturación en Ola 3**:<br>- Emitir una factura requiere consultar existencias (para mostrar advertencia visual no bloqueante si falta stock) y registrar el movimiento `SALIDA` en el kardex.<br>- Anular una factura (tras validar 0 abonos activos) **exige devolver el inventario automáticamente en la misma transacción** mediante movimientos compensatorios `ANULACION_VENTA` con restricción `UNIQUE` anti-duplicados.<br>**Implicación de planificación:** Antes de implementar el guardado/anulación de facturas en **Ola 3**, debe implementarse el **núcleo mínimo del módulo `inventory`** (`movimientos_inventario`, servicio de registro de `SALIDA` y `ANULACION_VENTA`, y consulta de stock actual), dejando para **Ola 4** la UI completa de Ingresos (`EDA`), consultas completas de Kardex, Cartera/Saldos y Cierre Diario. | Si `inventory` se difiere al 100% hasta Ola 4, Ola 3 no podría cumplir `DC-11` ni `DC-12` y obligaría a reescribir la transacción de facturación/anulación. |
| **Ola 1 + Ola 3 → Ola 4 (Cierre Diario `frm_diario`)** | El Cierre Diario (`treasury/daily-close`) agrega ingresos de `abonos` en estado `'ACTIVO'` menos egresos de `caja_menor` en estado `'ACTIVO'` en zona horaria `America/Bogota`. Por ello, desde Ola 1 `caja_menor` debe indexar `(fecha, estado)` y almacenar `TIMESTAMPTZ` exacto. | Consultas lentas o descuadres de día por desfase UTC vs `America/Bogota`. |
| **Ola 1..4 → Salida a Producción (`PD-07`)** | Ninguna migración de Ola 1–4 debe asumir valores fijos productivos en `control_consecutivos`; el ajuste de consecutivos iniciales productivos será un procedimiento controlado de pre-producción con respaldo previo. | Riesgo de colisión o ruptura de continuidad documental al salir a producción. |

---

## 6. Plan de Actualización Documental por Etapa

| Etapa | Documentos que se crean o actualizan obligatoriamente |
|---|---|
| **E0 (Gate Técnico)** | `phase-2-technical-gate.md`, `decisions.md` (`ADR-010`), `decisions-log.md`, `wave1-openapi-contract.md`, `postgresql-target-model.md`, `report-mapping.md`, `progress.md` |
| **E1 (Entorno + BD)** | `operations/local-setup.md`, `architecture/postgresql-target-model.md`, `qa/test-plan.md`, `progress.md` |
| **E2 (Backend `shared`)** | `implementation/module-shared.md`, `progress.md`, `decisions-log.md` (si aplica) |
| **E3 (Backend `auth`)** | `implementation/module-auth.md`, `qa/security-findings.md`, `progress.md` |
| **E4 (Backend `treasury`)** | `implementation/module-treasury.md`, `qa/regression-matrix.md`, `progress.md` |
| **E5 (Backend `reporting` + JRXML)** | `implementation/module-reporting.md`, `reports/report-mapping.md`, `qa/test-plan.md`, `progress.md` |
| **E6 (Frontend Shell)** | `implementation/design-system.md`, `implementation/module-frontend-shell.md`, `qa/security-findings.md`, `progress.md` |
| **E7 (Frontend Caja Menor)** | `implementation/module-frontend-treasury.md`, `progress.md` |
| **E8 (Cierre Ola 1)** | `qa/regression-matrix.md`, `qa/security-findings.md`, `qa/release-readiness.md`, `operations/backup-restore.md`, `operations/deployment.md`, `progress.md` |

---

## 7. Estrategia Propuesta de Primeros Commits (Ordenados)

Siguiendo `.agents/rules/04-quality-and-git.md` (commits pequeños, descriptivos, sin binarios ni secretos):

1. **`docs(phase1): consolidar actualización ronda 2 de análisis, arquitectura y ADRs`**  
   Consolida los 8 archivos actualmente modificados en `documentation/analysis/` y `documentation/architecture/` para dejar una línea base limpia de Fase 1 antes de iniciar Ola 1.
2. **`docs(wave1): incorporar plan de implementación, gate técnico, estrategia QA y seguimiento`**  
   Registra los documentos creados en `documentation/implementation/` (`implementation-plan.md`, `phase-2-technical-gate.md`, `progress.md`, `testing-strategy.md`, `decisions-log.md`).
3. **`chore(repo): endurecer .gitignore y política de finales de línea (.gitattributes)`**  
   Añade exclusiones seguras para Java/Maven, Node/Vite, `.env*`, logs, IDE y artefactos temporales, conservando `/legacy-vbnet`.
4. **`docs(gate): registrar validación de versiones, licencias, ADR-010 y contratos Ola 1`**  
   Resultado aprobado de la Etapa 0 (`phase-2-technical-gate.md` cerrado, `ADR-010`, contrato OpenAPI, modelo PostgreSQL y mapeo `recibo_egreso`).
5. **`chore(env): agregar entorno local PostgreSQL y plantilla .env.example sin secretos`** *(Inicio de Etapa 1, solo tras aprobación de Gate 0)*
6. **`feat(db): agregar migraciones Flyway iniciales V1 (seguridad/consecutivos) y V2 (caja_menor)`** *(Etapa 1)*

> **Nota:** Para las etapas de implementación de código (`E1` en adelante), cada etapa/módulo se desarrollará en ramas descriptivas (ej. `feat/wave1-e1-db-env`, `feat/wave1-e2-backend-shared`, etc.) revisadas antes de integrar en `main`.
