# Registro de Avance y Trazabilidad de Implementación — Ola 1 (Piloto)

**Coordinador:** Arquitecto Principal (`migration-architect`)  
**Última actualización:** 2026-12-10  
**Estado global de la Ola 1:** **ETAPAS `E0`–`E4` COMPLETADAS, APROBADAS E INTEGRADAS EN `main` (`1da8bdb`); ETAPA `E5` (`reporting`) COMPLETADA Y APROBADA POR AUDITORÍA INDEPENDIENTE QA (`GO` §20) EN RAMA `feat/wave1-e5-backend-reporting` (`E5.1`: `84f995f`, `E5.2`: `acd42a7`, `E5.3` / Gate `E5`: `345/345` OK EN TOMCAT `11.0.27` + PG `16.3`, `187` DEPS `0` AGPL, `0` HALLAZGOS ABIERTOS; PENDIENTE AUTORIZACIÓN EXPRESA PARA COMMIT `E5.3` Y `merge --no-ff` A `main`); ETAPAS `E6`–`E8` NO INICIADAS**

---

## 1. Tablero Resumen por Etapas (Ola 1)

| Etapa | Nombre | Agentes Responsables | Estado | Avance | Evidencia / Cierre |
|---|---|---|---|---:|---|
| **PLAN** | Planificación detallada Ola 1 | `migration-architect` | **Aprobada** | 100% | Commit `d6041cd` |
| **E0** | Higiene Git y Gate Técnico (Pre-Código) | `migration-architect`, `database-specialist`, `reports-specialist`, `qa-security` | **Completada y Aprobada** | 100% | Commits `2765de0`, `d6041cd`, `7b050e9`, `24f4e67` |
| **E1** | Entorno Local y Cimiento PostgreSQL + Flyway | `devops`, `database-specialist`, `qa-security` | **Completada y Aprobada (`GO`)** | 100% | Integrada en `main` (`8b0ea52`); `V1`, `V2` y `TC-DB-01..06` 100% verdes en `jafethsoft_test` |
| **E2** | Esqueleto Backend Modular + Módulo `shared` | `backend-java`, `qa-security`, `migration-architect` | **Completada y Aprobada (`GO`)** | 100% | Integrada en `main` (`785118f`); rama `feat/wave1-e2-backend-shared` (`bbf8e60` `E2.1`, `3efcd7d` `E2.2`, `0acbd30` `E2.3`, `dff667d` `E2.4`): `131/131` Surefire + `9/9` Failsafe = `140/140` OK en PG `16.3`, `0` AGPL, `0` secretos, legado intacto, dictamen `GO` (`security-findings.md` §9) |
| **E3** | Módulo `auth` (Login, Sesión, Fuerza Bruta, RBAC) | `backend-java`, `database-specialist`, `qa-security`, `migration-architect` | **Completada y Aprobada (`GO`)** | 100% | Integrada en `main` (`37fedb6`); rama `feat/wave1-e3-backend-auth`: `E3.1` (`33dc704`, `906abe3`), `E3.2` (`3c7ac2c`, `4008730`), `E3.3` (`cdf0bd1`, `b21208e`) y `E3.4` (`96c3bde`, `4ec8443`): `210/210` Surefire + `29/29` Failsafe = `239/239` OK en Tomcat `11.0.27` + PG `16.3`, `187` deps `0` AGPL, dictamen `GO` (`security-findings.md` §13) |
| **E4** | Módulo `treasury` (Backend Caja Menor / Egresos) | `migration-architect`, `database-specialist`, `backend-java`, `qa-security` | **Completada y Aprobada (`GO` §17)** | 100% | Integrada en `main` (`1da8bdb`); rama `feat/wave1-e4-backend-treasury` (`9978342` `E4.1`, `525e9ae` `E4.2`, `6023c93` `E4.3`, `1dca3f5` `E4.4`): `322/322` OK en Tomcat `11.0.27` + PG `16.3`, `187` deps `0` AGPL, dictamen QA `GO` (`security-findings.md` §17) |
| **E5** | Módulo `reporting` (`recibo_egreso.jrxml` + PDF) | `reports-specialist`, `backend-java`, `qa-security` | **Completada y Aprobada por QA (`GO` §20 — pendiente commit `E5.3` y merge a `main`)** | 100% | Rama `feat/wave1-e5-backend-reporting` desde `main` (`1da8bdb`): `E5.1` (`84f995f`), `E5.2` (`acd42a7`), `E5.3` / Gate `E5`: `297/297` Surefire (`13/13` ArchUnit) + `48/48` Failsafe (`ReciboEgresoPdfIT` `5/5` en Tomcat `11.0.27` + PG `16.3`) = **`345/345` OK**, `187` deps `0` AGPL, `0` hallazgos abiertos, SHA-256 `jafeth.mdb` intacto, dictamen QA **`GO`** (`security-findings.md` §20); cierre visual `PD-03` en `E8` |
| **E6** | Frontend Plataforma Base, Sistema Visual y Auth | `frontend-uiux`, `qa-security` | **Pendiente (no iniciada)** | 0% | `E3` ya integrada en `main` (`37fedb6`); pendiente autorización expresa del propietario |
| **E7** | Frontend Caja Menor / Egresos | `frontend-uiux`, `qa-security` | **Pendiente** | 0% | Bloqueada por `E4`, `E5` y `E6` |
| **E8** | Verificación Integral QA/Seguridad y Cierre Ola 1 | `qa-security`, `devops`, `reports-specialist`, `migration-architect` | **Pendiente** | 0% | Bloqueada por `E5` y `E7` |

---

## 2. Bitácora Detallada de Tareas Ejecutadas

### Tarea `PLAN-01` — Planificación Integral de la Ola 1 (Piloto)
- **Identificador:** `PLAN-01`
- **Objetivo:** Auditar estado del repositorio/entorno y elaborar el plan de Ola 1, Gate técnico, estrategia QA y registros sin escribir código.
- **Agente responsable:** `migration-architect`
- **Archivos creados:** `documentation/implementation/{implementation-plan,phase-2-technical-gate,progress,testing-strategy,decisions-log}.md`
- **Resultado:** **Completado y aprobado**
- **Commit asociado:** `d6041cd` (`docs(wave1): incorporar plan de implementación, gate técnico, estrategia QA y seguimiento`)

### Tarea `E0.1` — Higiene Git y Cierre Documental de Fase 1
- **Identificador:** `E0.1`
- **Objetivo:** Revisar diffs de los 8 archivos pendientes de Ronda 2 de Fase 1, consolidarlos en commits limpios y endurecer `.gitignore` y `.gitattributes` preservando `legacy-vbnet/`.
- **Agente responsable:** `migration-architect`
- **Archivos modificados/creados:** `.gitignore` (actualizado), `.gitattributes` (creado), consolidación de los 8 archivos de Fase 1 y los 5 de planificación Ola 1.
- **Verificaciones ejecutadas:** `git diff`, `git diff --check`, verificación SHA-256 `legacy-vbnet/jafeth.mdb` (`3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`).
- **Resultado:** **Completado**
- **Commits asociados:**
  - `2765de0` (`docs(phase1): consolidar actualización ronda 2 de análisis, arquitectura y ADRs`)
  - `d6041cd` (`docs(wave1): incorporar plan de implementación, gate técnico, estrategia QA y seguimiento`)
  - `7b050e9` (`chore(repo): endurecer .gitignore y política de finales de línea (.gitattributes)`)

### Tarea `E0.2`–`E0.5` — Gate Técnico, Evaluación de Seguridad, Entorno y Contratos Pre-Código
- **Identificador:** `E0.2` / `E0.3` / `E0.4` / `E0.5`
- **Objetivo:** Investigar versiones exactas, compatibilidad y licencias (0 AGPL), auditar alternativas de autenticación/seguridad (`ADR-010`), cerrar estrategia de entorno local con PostgreSQL `16.3` nativo y publicar contratos pre-código (OpenAPI, Modelo PostgreSQL 16, Mapeo `recibo_egreso.jrxml` y Plan QA/Seguridad).
- **Agentes responsables:** `migration-architect` (coordinación, Gate, `ADR-010`, `ADR-011`, OpenAPI), `database-specialist` (`postgresql-target-model.md`), `reports-specialist` (`report-mapping.md`), `qa-security` (`test-plan.md` y auditoría `ADR-010`).
- **Archivos creados/modificados:**
  - `documentation/implementation/phase-2-technical-gate.md` (actualizado con resultados completos)
  - `documentation/architecture/decisions.md` (añadidos `ADR-010` y `ADR-011` en estado `Propuesto`)
  - `documentation/implementation/wave1-openapi-contract.md` (creado)
  - `documentation/architecture/postgresql-target-model.md` (creado)
  - `documentation/reports/report-mapping.md` (creado)
  - `documentation/qa/test-plan.md` (creado)
  - `documentation/implementation/decisions-log.md` y `documentation/implementation/progress.md` (actualizados)
- **Decisiones y hallazgos críticos documentados:**
  1. **`JAVA_HOME` local apunta a JDK 11 (`Corretto 11.0.23`)** aunque JDK `21.0.6` esté instalado (`mvn.cmd -v` ejecutó en Java 11 con `Cp1252`) → obligatorio corregir antes de `E2`.
  2. **Spring Boot `3.5.16` finalizó soporte OSS comunitario el 30-Jun-2026**, mientras **Spring Boot `4.1.x`/`4.2.x`** tiene soporte OSS activo pero migra a Jackson 3 (`tools.jackson.*`) → presentado como `DEC-GATE-01` / `ADR-011` para decisión del propietario.
  3. **JasperReports `7.1.1` + `jasperreports-openpdf:7.1.1`** (OpenPDF 3.x, Java 21, **LGPL-3.0/MPL-2.0, cero AGPL**) + Font Extensions **Liberation Sans / Liberation Sans Narrow** (SIL OFL 1.1) + hallazgo técnico de marca de agua diagonal por imagen SVG/PNG en `<background>` (`DEC-GATE-02`).
  4. **Node.js `26.13.0`** confirmado como **Active LTS** ("Lithium", EOL Abr-2029); `npm 11.20.0` funcional vía `npm.cmd`.
  5. **Auditoría `qa-security` sobre `ADR-010`:** recomienda Sesión HTTP `HttpOnly + Secure + SameSite=Lax` + CSRF SPA, `DelegatingPasswordEncoder` (`Argon2id` o `BCrypt 12`), respuesta uniforme `401` sin enumeración (evitar `423` por cuenta; `429` solo por IP) y añadir **`POST /api/v1/auth/change-password`** + guardia `403` para que `must_change_password` sea real en Ola 1.
  6. **Entorno local confirmado:** PostgreSQL `16.3` nativo (`jafethsoft_dev` y `jafethsoft_test` aisladas con `clean-disabled: true` fuera de `test`) + `docker-compose.yml` portable/CI.
- **Pruebas / Verificaciones ejecutadas:** Verificación local `mvn.cmd -v`, `npm.cmd -v`, `$env:JAVA_HOME`, verificación upstream de ciclo de vida y licencias (Spring Boot, Flyway 11, JasperReports 7.1.1 / OpenPDF 3.x, Node 26 LTS, React 19, Vite, Vitest, ArchUnit 1.5.1, PDFBox 3.0.8), revisión cruzada de contratos por `qa-security`, `database-specialist` y `reports-specialist`, y verificación de integridad `jafeth.mdb`.
- **Resultado:** **Completado y Aprobado el 2026-11-27** (`DEC-GATE-01: B` Spring Boot `4.1.x`; `DEC-GATE-02: A` JasperReports `7.1.1` + `jasperreports-openpdf:7.1.1`; `DEC-GATE-03: A` Sesión Cookie `HttpOnly` + CSRF + `Argon2id` + `change-password`; `DEC-GATE-04: A` `database/migrations/`).
- **Commit asociado:** `24f4e67` (`docs(gate): cerrar Gate técnico E0 con ADR-010, ADR-011 y contratos aprobados de Ola 1`).

### Tarea `E1.1` / `E1.2` / `E1.3` — Entorno Local, Migraciones Flyway `V1`/`V2` y Auditoría QA (Rama `feat/wave1-e1-db-env`)
- **Identificador:** `E1.1`, `E1.2`, `E1.3`
- **Objetivo:** Preparar entorno local reproducible sin secretos (`docker-compose.yml`, `.env.example`, `local-setup.md`), implementar migraciones Flyway `V1` y `V2` en `database/migrations/` y ejecutar auditoría independiente QA/Seguridad + verificación `TC-DB-01..06` exclusivamente sobre `jafethsoft_test`.
- **Agentes responsables:** `devops` (`E1.1`), `database-specialist` (`E1.2`), `qa-security` (`E1.3`), coordinados por `migration-architect`.
- **Archivos creados:**
  - `docker-compose.yml`
  - `.env.example`
  - `documentation/operations/local-setup.md`
  - `database/migrations/V1__init_security_and_company.sql`
  - `database/migrations/V2__create_caja_menor.sql`
  - `database/tests/e1_verify_tc_db.sql`
  - `documentation/qa/security-findings.md`
- **Archivos modificados:** `documentation/implementation/progress.md`, `documentation/implementation/decisions-log.md`.
- **Decisiones tomadas:**
  - Trigger `BEFORE UPDATE` (`trg_caja_menor_proteger_inmutabilidad`) en `V2` protege los 9 campos originales y bloquea reactivación/re-anulación (`23514`), omitiendo `BEFORE DELETE` para permitir limpieza determinista en `jafethsoft_test` (`DEC-IMPL-11`).
  - Remediación inmediata de hallazgos de auditoría QA `SEC-E1-01` (secretos vacíos en `.env.example` para *fail-fast* real) y `SEC-E1-02` (uso de `\password` interactivo en `local-setup.md` §3.2).
- **Pruebas / Verificaciones ejecutadas:**
  - Verificación de servicio PostgreSQL local: `postgresql-x64-16` (`Running` en `127.0.0.1:5432`).
  - Verificación `git check-ignore -v .env` → `.gitignore:5:.env .env` (OK).
  - Verificación SHA-256 `legacy-vbnet/jafeth.mdb`: `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B` (intacto).
  - Auditoría estática línea por línea de `qa-security`: **0 Críticos, 0 Altos**, 1 Medio remediado (`SEC-E1-01`), 4 Bajos (1 remediado `SEC-E1-02`, 3 en seguimiento `E2`/`E8`).
  - **Ejecución real en PostgreSQL `16.3` (`2026-12-02`) sobre `jafethsoft_test` con `jafethsoft_test_user`:**
    - `V1__init_security_and_company.sql`: **ejecutada sin errores**.
    - `V2__create_caja_menor.sql`: **ejecutada sin errores**.
    - `database/tests/e1_verify_tc_db.sql`: **`TC-DB-01` a `TC-DB-06` superadas al 100 %**, salvaguarda confirmada sobre `jafethsoft_test` y finalización limpia con `ROLLBACK` (0 filas residuales en `usuarios` y `caja_menor`). `jafethsoft_dev` no fue modificada.
- **Resultado:** **Completada y Aprobada (`GO — Gate E1 cerrado el 2026-12-02`).**
- **Pendientes / Riesgos (seguimiento hacia `E2`/`E8`):**
  - Reapuntar `JAVA_HOME` en Windows de JDK `11.0.23` a `C:\Program Files\Java\jdk-21` antes de iniciar `E2`.
  - Verificar `spring.flyway.clean-disabled: true` en `application*.yml` y ejecución limpia de Flyway 11 en `E2` (`QA-E1-05`).
  - Mantener seguimiento de `SEC-E1-01` (rechazo de placeholders en `AdminBootstrapRunner` en `E3`) y `SEC-E1-03` (rol runtime sin `DELETE` en producción en `E8`).
- **Commits asociados:** `0d5892c` (`E1.1`), `5f165df` (`E1.2`), `6178c62` (`E1.3`), `88aae68` (evidencia QA y dictamen `GO`), merge en `main` `8b0ea52`.

### Tarea `E2.1` — Bootstrap Maven, Estructura Modular y Pruebas de Compatibilidad (Rama `feat/wave1-e2-backend-shared`)
- **Identificador:** `E2.1`
- **Objetivo:** Inicializar `backend/` con Spring Boot `4.1.3` / Java 21 / Maven Wrapper `only-script`, estructura del monolito modular (`shared`, `auth`, `treasury`, `reporting`), configuración de perfiles con `America/Bogota`, manejo de errores RFC 9457 (`ProblemDetail`) y `CorrelationIdFilter`, fuente única Flyway (`database/migrations/`), protecciones `clean-disabled: true` + `SafeTestFlywayCleanGuard`, reglas ArchUnit y prueba de compatibilidad real con JasperReports `7.1.1` / OpenPDF 3.x / Jackson 3+2 / `springdoc-openapi 3.0.3`.
- **Agentes responsables:** `backend-java` (implementación), `qa-security` (auditoría independiente), `migration-architect` (coordinación, compilación/verificación, integración documental).
- **Archivos creados (`29` en `backend/`):**
  - Build y wrapper sin binarios: `backend/pom.xml`, `backend/mvnw`, `backend/mvnw.cmd`, `backend/.mvn/wrapper/maven-wrapper.properties`.
  - Configuración YAML sin secretos: `backend/src/main/resources/application{,-dev,-prod,-test}.yml`.
  - Código productivo (`16` clases Java): `JafethSoftApplication.java`, `package-info.java` (`shared`, `auth`, `treasury`, `reporting`), `TimeConfig.java`, `OpenApiConfig.java`, `DomainException.java`, `ResourceNotFoundException.java`, `BusinessConflictException.java`, `ValidationDomainException.java`, `CorrelationIdFilter.java`, `ProblemErrorItem.java`, `GlobalExceptionHandler.java`, `SafeTestFlywayCleanGuard.java`, `TestFlywayMigrationConfig.java`.
  - Pruebas (`5` clases Java): `ModularArchitectureTest.java`, `StackCompatibilitySmokeTest.java`, `GlobalExceptionHandlerTest.java`, `FlywaySecurityConfigTest.java`, `ApplicationContextAndFlywayIT.java`.
- **Archivos modificados (documentación):** `documentation/qa/security-findings.md` (§6 auditoría independiente `E2.1`), `documentation/implementation/progress.md`, `documentation/implementation/decisions-log.md` (`DEC-IMPL-13`), `documentation/architecture/decisions.md` (`ADR-011`), `documentation/implementation/phase-2-technical-gate.md`, `documentation/architecture/target-architecture.md`, `documentation/operations/local-setup.md`.
- **Decisiones tomadas:** `DEC-IMPL-13` (aprobada formalmente por el propietario el `2026-12-02`: adopción de **Flyway `12.4.0`** gestionada por el BOM de Spring Boot `4.1.3` junto con el stack verificado bajo `ADR-011`, Maven Wrapper `3.9.9` `only-script`, y `TestFlywayMigrationConfig` `@Profile("test")`).
- **Pruebas / Verificaciones ejecutadas (`2026-12-02`):**
  - `mvn.cmd -B -ntp -f backend/pom.xml clean verify` con Java `21.0.6` y UTF-8: **`BUILD SUCCESS`**:
    - Surefire: **`38/38` OK** (`StackCompatibilitySmokeTest` `2/2`, `FlywaySecurityConfigTest` `20/20`, `GlobalExceptionHandlerTest` `11/11`, `ModularArchitectureTest` `5/5`).
    - Failsafe: **`2/2` OK** (`ApplicationContextAndFlywayIT` contra PostgreSQL `16.3` `jafethsoft_test`: Flyway `12.4.0` clean+migrate+idempotencia+validate sobre `database/migrations/`, 5 tablas, semillas exactas `3/4/1/0/0`, `GET /actuator/health` `200 UP`, `GET /v3/api-docs` `200` OpenAPI `3.x`).
  - `mvn.cmd -B -ntp -f backend/pom.xml dependency:tree` + `license-maven-plugin:add-third-party`: **`177` artefactos verificados, `0` AGPL, `0` iText/lowagie**, coexistencia limpia Jackson 3 (`3.1.8`) + Jackson 2 (`2.21.8`).
  - Auditoría independiente `qa-security`: **`0` Críticos, `0` Altos, `0` Medios, `2` Bajos no bloqueantes** (`SEC-E2-01`, `SEC-E2-02`, conservados documentados para tratamiento posterior), **`QA-E1-05` cerrado en alcance `E2`**, dictamen **`GO — SUBTAREA E2.1 APROBADA`**.
  - Integridad legado verificada: SHA-256 `legacy-vbnet/jafeth.mdb` = `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`.
- **Resultado:** **Completada y Aprobada (`GO` QA + `DEC-IMPL-13` aprobado por el propietario) — Pendiente autorización para iniciar `E2.2`.**
- **Commit asociado:** `bbf8e60` (`feat(backend): inicializar esqueleto modular Spring Boot 4.1, Flyway y ArchUnit (E2.1)`) en `feat/wave1-e2-backend-shared`.

### Tarea `E2.2` — Servicios Transversales en `shared`, Remediaciones `SEC-E2-01`/`SEC-E2-02` y `module-shared.md` (Rama `feat/wave1-e2-backend-shared`)
- **Identificador:** `E2.2`
- **Objetivo:** Implementar `ConsecutiveService` (`SELECT ... FOR UPDATE`, `SET LOCAL lock_timeout = '5s'`, `Propagation.MANDATORY`), `MoneyFormatter` (`HALF_UP` sin mutar `BigDecimal(2)`) y `NumberToWordsService` (ortografía RAE UTF-8 corregida, hasta `999.999.999.999`, sufijo configurable), remediar `SEC-E2-01` y `SEC-E2-02`, crear pruebas unitarias y documentar el módulo en `documentation/implementation/module-shared.md`.
- **Agentes responsables:** `backend-java` (implementación y pruebas unitarias), `qa-security` (auditoría independiente), `migration-architect` (coordinación, verificación Maven y consolidación documental).
- **Archivos creados (`13`):**
  - Dominio puro (`shared/domain`): `TipoDocumento.java`, `ConsecutivoEstado.java`, `ConsecutivoProvisional.java`, `ConsecutivoAsignado.java`, `ConsecutiveControlPort.java`.
  - Persistencia JDBC parametrizada (`shared/infrastructure/persistence`): `JdbcConsecutiveControlRepository.java`.
  - Servicios (`shared/application`): `ConsecutiveService.java`, `MoneyFormatter.java`, `NumberToWordsService.java`.
  - Pruebas unitarias (`shared/application`): `MoneyFormatterTest.java`, `NumberToWordsServiceTest.java`, `ConsecutiveServiceTest.java`.
  - Documentación técnica: `documentation/implementation/module-shared.md`.
- **Archivos modificados (`6`):**
  - Remediaciones `SEC-E2-01` y `SEC-E2-02` + regresión: `SafeTestFlywayCleanGuard.java`, `GlobalExceptionHandler.java`, `FlywaySecurityConfigTest.java`, `GlobalExceptionHandlerTest.java`.
  - Documentación: `documentation/qa/security-findings.md` (§7 auditoría independiente `E2.2` + cierre `SEC-E2-01`/`SEC-E2-02`), `documentation/implementation/progress.md`.
- **Pruebas / Verificaciones ejecutadas (`2026-12-02`):**
  - `mvn.cmd -B -ntp -f backend/pom.xml clean verify` (Oracle JDK `21.0.6`, UTF-8, `America/Bogota`): **`BUILD SUCCESS` (`23.460 s`)**:
    - Surefire: **`130/130` OK** (`StackCompatibilitySmokeTest` `2`, `ConsecutiveServiceTest` `9`, `MoneyFormatterTest` `24`, `NumberToWordsServiceTest` `56`, `FlywaySecurityConfigTest` `22`, `GlobalExceptionHandlerTest` `12`, `ModularArchitectureTest` `5`).
    - Failsafe: **`2/2` OK** (`ApplicationContextAndFlywayIT` contra PostgreSQL `16.3` `jafethsoft_test`).
  - Auditoría independiente `qa-security`: **`0` Críticos, `0` Altos, `0` Medios, `2` Bajos no bloqueantes** (`QA-E2-03`, `QA-E2-04`), **`SEC-E2-01` y `SEC-E2-02` cerrados**, dictamen **`GO — SUBTAREA E2.2 APROBADA`**.
  - Integridad legado verificada: `legacy-vbnet/` sin cambios; SHA-256 `legacy-vbnet/jafeth.mdb` = `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`; `0` secretos.
- **Resultado:** **Completada, Aprobada (`GO`) y Committed en `feat/wave1-e2-backend-shared`.**
- **Commit asociado:** `3efcd7d` (`feat(shared): implementar ConsecutiveService, MoneyFormatter y NumberToWordsService (E2.2)`).

### Tarea `E2.3` — Pruebas de Integración Reales en PostgreSQL `16.3` (`ConsecutiveServiceIT`, `BogotaTimeAndPrecisionIT`) y Remediación `QA-E2-03` (Rama `feat/wave1-e2-backend-shared`)
- **Identificador:** `E2.3`
- **Objetivo:** Verificar contra PostgreSQL `16.3` real (`jafethsoft_test`) la consulta provisional (`TC-CON-01`), concurrencia multi-hilo con `20` hilos simultáneos bajo `SELECT ... FOR UPDATE` (`TC-CON-02`), `rollback` inducido sin huecos fantasma (`TC-CON-03`), rechazo `Propagation.MANDATORY` fuera de transacción, serialización pesimista `FOR UPDATE`, precisión `NUMERIC(14,2)` intacta vs `HALF_UP` (`TC-MON-01`) y borde de medianoche `America/Bogota` (`TC-MON-03`); además remediar `QA-E2-03` (`Locale.ROOT` en `MoneyFormatter`) conservando `QA-E2-04` para `E5`.
- **Agentes responsables:** `backend-java` (implementación de remediación y suites `*IT.java`), `qa-security` (auditoría independiente), `migration-architect` (ejecución `mvn clean verify` con Java 21, verificación y consolidación documental).
- **Archivos creados (`2`):**
  - `backend/src/test/java/com/jafethsoft/shared/integration/ConsecutiveServiceIT.java` (`5` pruebas reales Failsafe en PostgreSQL `16.3`)
  - `backend/src/test/java/com/jafethsoft/shared/integration/BogotaTimeAndPrecisionIT.java` (`2` pruebas reales Failsafe en PostgreSQL `16.3`)
- **Archivos modificados (`5`):**
  - `backend/src/main/java/com/jafethsoft/shared/application/MoneyFormatter.java` (`QA-E2-03`: `DecimalFormatSymbols.getInstance(Locale.ROOT)`)
  - `backend/src/test/java/com/jafethsoft/shared/application/MoneyFormatterTest.java` (regresión bajo `ar-EG-u-nu-arab`)
  - `documentation/implementation/module-shared.md` (actualización de cobertura `E2.3` y cierre `QA-E2-03`)
  - `documentation/qa/security-findings.md` (§8 auditoría independiente `E2.3`, cierre `QA-E2-03`, `QA-E2-04` conservado para `E5`, dictamen `GO`)
  - `documentation/implementation/progress.md`
- **Pruebas / Verificaciones ejecutadas (`2026-12-03`):**
  - `mvn.cmd -B -ntp -f backend/pom.xml clean verify` (Oracle JDK `21.0.6`, UTF-8, `America/Bogota`): **`BUILD SUCCESS` (`45.329 s`)**:
    - Surefire: **`131/131` OK** (`MoneyFormatterTest` `25`, `NumberToWordsServiceTest` `56`, `ConsecutiveServiceTest` `9`, `FlywaySecurityConfigTest` `22`, `GlobalExceptionHandlerTest` `12`, `ModularArchitectureTest` `5`, `StackCompatibilitySmokeTest` `2`).
    - Failsafe (PostgreSQL `16.3` `jafethsoft_test`): **`9/9` OK** (`ApplicationContextAndFlywayIT` `2`, `BogotaTimeAndPrecisionIT` `2`, `ConsecutiveServiceIT` `5`).
    - **Total:** **`140/140` OK** (`0` fallos, `0` errores, `0` omitidos).
  - Auditoría independiente `qa-security`: **`0` Críticos, `0` Altos, `0` Medios, `0` Bajos nuevos**, **`QA-E2-03` cerrado**, **`QA-E2-04` conservado para `E5`**, dictamen **`GO — SUBTAREA E2.3 APROBADA`**.
  - Integridad legado verificada: `legacy-vbnet/` sin cambios; SHA-256 `legacy-vbnet/jafeth.mdb` = `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`; `0` secretos.
- **Resultado:** **Completada, Aprobada (`GO`) y Committed en `feat/wave1-e2-backend-shared`.**
- **Commit asociado:** `0acbd30` (`test(shared): agregar pruebas de concurrencia 20 hilos, rollback, precision y zona horaria (E2.3)`).

### Tarea `E2.4` — Auditoría Consolidada QA/Seguridad y Cierre Documental del Gate `E2` (Rama `feat/wave1-e2-backend-shared`)
- **Identificador:** `E2.4`
- **Objetivo:** Ejecutar las verificaciones finales consolidadas sobre el estado commiteado `0acbd30` (`mvn clean verify`, `mvn dependency:tree` 0 AGPL, auditoría de alcance/secretos e integridad de `legacy-vbnet/jafeth.mdb`), emitir el dictamen independiente consolidado del Gate `E2 → E3` y cerrar la documentación de avance de la Etapa `E2`.
- **Agentes responsables:** `qa-security` (auditoría consolidada y dictamen Gate `E2 → E3`), `migration-architect` (verificación final, integración documental y control de cierre).
- **Archivos modificados (`2`, únicamente cierre documental):**
  - `documentation/qa/security-findings.md` (§9 Dictamen Final Consolidado de Salida — Gate `E2` → `E3`)
  - `documentation/implementation/progress.md` (cierre 100 % de Etapa `E2` y trazabilidad consolidada)
- **Pruebas / Verificaciones consolidadas ejecutadas (`2026-12-03` sobre commit `0acbd30`):**
  - `mvn.cmd -B -ntp -f backend/pom.xml clean verify` (Oracle JDK `21.0.6`, UTF-8, `America/Bogota`): **`BUILD SUCCESS` (`30.588 s`)** — Surefire **`131/131` OK** + Failsafe **`9/9` OK** contra PostgreSQL `16.3` (`jafethsoft_test`) = **`140/140` OK** (`0` fallos, `0` errores, `0` omitidos).
  - `mvn.cmd -B -ntp -f backend/pom.xml dependency:tree` + `git diff bbf8e60..HEAD -- backend/pom.xml` (vacío): **`177` dependencias auditadas, `0` AGPL, `0` `itext`/`lowagie`**, OpenPDF `3.0.5.jaspersoft.1` (`MPL-2.0 OR LGPL-2.1+`), Flyway `12.4.0` (`Apache-2.0`, `DEC-IMPL-13`).
  - Higiene y alcance (`git diff --stat main..HEAD`): `51` archivos estrictamente en `backend/` y `documentation/`; `0` cambios en `legacy-vbnet/`, `database/`, `frontend/` y `reports/`; `0` `.jar` en `backend/.mvn/`; `0` `.sql` y `0` `.jrxml` en `backend/src/`; `0` secretos reales; `.env` y `backend/target` ignorados por `.gitignore`.
  - Integridad del legado: SHA-256 `legacy-vbnet/jafeth.mdb` = `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B` (intacto).
- **Balance de hallazgos Etapa `E2`:** `0` Críticos, `0` Altos, `0` Medios; `4` ítems cerrados y verificados en `E2` (`QA-E1-05` alcance `E2`, `SEC-E2-01`, `SEC-E2-02`, `QA-E2-03`); `1` Bajo diferido explícitamente (`QA-E2-04` para `E5`/`PD-05`); notas preventivas trazadas para `E3`/`E4`/`E8`.
- **Resultado:** **Etapa `E2` Completada y Aprobada (`GO` QA + Sign-off formal del propietario el `2026-12-03`) — Integración en `main` mediante `merge --no-ff` autorizada; `E3` sin iniciar hasta autorización explícita.**
- **Commit asociado:** `dff667d` (`docs(e2): registrar auditoria consolidada QA y dictamen GO de cierre Gate E2 (E2.4)`) en `feat/wave1-e2-backend-shared`, integrado en `main` mediante `merge --no-ff` en `785118f`.

### Tarea `E3.1` — Actualización Contractual Pre-`E3`, Dependencias Security `7.1.3`/`Argon2id`, Persistencia `V1`, `AdminBootstrapRunner` y Línea Base *Fail-Closed* (Rama `feat/wave1-e3-backend-auth`)
- **Identificador:** `E3.1`
- **Objetivo:** Incorporar las cinco decisiones aprobadas y precisiones de `E3` (`DEC-IMPL-14`) en la documentación contractual, abrir la rama `feat/wave1-e3-backend-auth` desde `main` (`785118f`), añadir Spring Security `7.1.3` + `bcprov-jdk18on:1.87` (MIT), modelar dominio puro y persistencia `V1` (`perfiles`/`usuarios` con `short` para `SMALLINT`, `Instant` para `TIMESTAMPTZ`, `JOIN FETCH u.perfil` y `UPDATE` atómicos), implementar `DelegatingPasswordEncoder` (`Argon2id`), `AdminBootstrapRunner` (*fail-fast* `SEC-E1-01` + `pg_advisory_xact_lock` + `ON CONFLICT DO NOTHING`) y línea base *fail-closed* `SecurityConfig`, verificando todo en PostgreSQL `16.3` (`jafethsoft_test`) con auditoría independiente de `qa-security`.
- **Agentes responsables:** `migration-architect` (actualización contractual, rama, compilación/verificación, integración documental), `backend-java` (implementación y pruebas `E3.1`), `database-specialist` (validación previa esquema `V1` y SQL atómico), `qa-security` (auditoría independiente §10).
- **Archivos creados (`23` en `backend/`):**
  - Dominio puro (`auth/domain`, `8`): `RoleCode.java`, `RoleInfo.java`, `AuthUserAccount.java`, `UserAccountStatus.java`, `UserAccountPort.java`, `RoleCatalogPort.java`, `InvalidCredentialsException.java`, `RateLimitExceededException.java`.
  - Persistencia JPA/SQL parametrizada (`auth/infrastructure/persistence`, `5`): `PerfilEntity.java`, `UsuarioEntity.java`, `JpaPerfilRepository.java`, `JpaUsuarioRepository.java`, `JpaUserAccountAdapter.java`.
  - Configuración (`auth/config`, `3`): `AuthProperties.java`, `PasswordEncoderConfig.java`, `SecurityConfig.java` (línea base *fail-closed* `E3.1`).
  - Aplicación (`auth/application`, `2`): `AdminBootstrapService.java`, `AdminBootstrapRunner.java`.
  - Pruebas (`5`): `PasswordEncoderConfigTest.java`, `AdminBootstrapServiceTest.java`, `AuthSecurityYamlConfigTest.java`, `UsuarioPersistenceIT.java`, `AdminBootstrapRunnerIT.java`.
- **Archivos modificados (`13`):**
  - Documentación contractual y de control (`6`): `documentation/implementation/wave1-openapi-contract.md`, `documentation/implementation/decisions-log.md` (`DEC-IMPL-14`), `documentation/implementation/implementation-plan.md`, `documentation/implementation/testing-strategy.md`, `documentation/qa/security-findings.md` (§3 cierre `SEC-E1-01` + §10 auditoría `E3.1`), `documentation/implementation/progress.md`.
  - Backend (`7`): `backend/pom.xml`, `backend/src/main/resources/application{,-dev,-prod,-test}.yml`, `backend/src/main/java/com/jafethsoft/auth/package-info.java`, `backend/src/test/java/com/jafethsoft/shared/web/GlobalExceptionHandlerTest.java`.
- **Pruebas / Verificaciones ejecutadas (`2026-12-04`):**
  - `mvn.cmd -B -ntp -f backend/pom.xml clean verify` (Oracle JDK `21.0.6`, UTF-8, `America/Bogota`, PG `16.3` `jafethsoft_test`): **`BUILD SUCCESS` (`31.544 s`)**:
    - Surefire: **`166/166` OK** (`ModularArchitectureTest` `5`, `AdminBootstrapServiceTest` `23`, `AuthSecurityYamlConfigTest` `7`, `PasswordEncoderConfigTest` `5`, `StackCompatibilitySmokeTest` `2`, `ConsecutiveServiceTest` `9`, `MoneyFormatterTest` `25`, `NumberToWordsServiceTest` `56`, `FlywaySecurityConfigTest` `22`, `GlobalExceptionHandlerTest` `12`).
    - Failsafe (PostgreSQL `16.3` `jafethsoft_test`): **`15/15` OK** (`AdminBootstrapRunnerIT` `2`, `UsuarioPersistenceIT` `4`, `ApplicationContextAndFlywayIT` `2`, `BogotaTimeAndPrecisionIT` `2`, `ConsecutiveServiceIT` `5`).
    - **Total:** **`181/181` OK** (`0` fallos, `0` errores, `0` omitidos).
  - Auditoría de licencias (`mvn dependency:tree` + `license-maven-plugin:2.6.0:add-third-party`): **`187` dependencias auditadas, `0` AGPL, `0` `itext`/`lowagie`**, `bcprov-jdk18on:1.87` (`Bouncy Castle Licence`, MIT-equivalente), Spring Security `7.1.3` (`Apache-2.0`).
  - Auditoría independiente `qa-security` (`security-findings.md` §10): **`0` Críticos, `0` Altos, `1` Medio (`SEC-E3-01` sin impacto explotable en `E3.1`, remediación obligatoria al inicio de `E3.2`), `3` Bajos (`QA-E3-02`, `SEC-E3-03`, `SEC-E3-04`)**, **`SEC-E1-01` CERRADO DEFINITIVAMENTE**, dictamen **`GO — SUBTAREA E3.1 APROBADA`**.
  - Integridad de alcance y legado: `0` cambios en `database/`, `frontend/`, `reports/`, `legacy-vbnet/`, `treasury`, `reporting` y `shared/src/main`; SHA-256 `legacy-vbnet/jafeth.mdb` = `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`.
- **Resultado:** **Cerrada y Aprobada (`GO` QA + aprobación del propietario `2026-12-04`; remediación de `SEC-E3-01` y los 3 hallazgos Bajos `QA-E3-02`/`SEC-E3-03`/`SEC-E3-04` aprobada al inicio de `E3.2`). Pendiente autorización explícita para iniciar `E3.2`.**
- **Commits asociados (`feat/wave1-e3-backend-auth`):**
  - `33dc704` (`docs(e3): actualizar contrato OpenAPI, plan E3 y DEC-IMPL-14`)
  - `906abe3` (`feat(auth): agregar Security 7.1, Argon2id, persistencia V1 y AdminBootstrapRunner (E3.1)`)

### Tarea `E3.2` — Remediación `E3.1`, Spring Security `7.1.3`, CSRF SPA, Sesiones `30m`/`8h`, Fuerza Bruta/Rate Limit, Endpoints REST y `module-auth.md` (Rama `feat/wave1-e3-backend-auth`)
- **Identificador:** `E3.2`
- **Objetivo:** Remediar primero los 4 hallazgos de `E3.1` (`SEC-E3-01`, `QA-E3-02`, `SEC-E3-03`, `SEC-E3-04`) e implementar la cadena completa de Spring Security `7.1.3` (`@EnableMethodSecurity`, CORS *fail-closed* sin `*`, CSRF SPA con `CookieCsrfTokenRepository` + `SpaCsrfTokenRequestHandler`, headers HTTP, sesión `30m`/absoluta `8h`, rotación `changeSessionId` + `XSRF-TOKEN` preservando `8h` y revocación de otras sesiones activas), integración RFC 9457 (`ProblemDetailFactory` + relanzamiento en `GlobalExceptionHandler` sin violar ArchUnit `shared` ↛ `auth`), anti-enumeración (`401` + `DUMMY_PASSWORD_HASH` Argon2id real), bloqueo atómico (`REQUIRES_NEW`), rate limit acotado en memoria por IP (`remoteAddr`), guardia `activo`/`must_change_password` con `PathPatternRequestMatcher` (protección CWE-436), endpoints REST `GET /csrf`, `POST /login`, `POST /logout`, `GET /me`, `POST /change-password`, pruebas y `module-auth.md`.
- **Agentes responsables:** `backend-java` (remediación, implementación, pruebas y `module-auth.md`), `qa-security` (auditoría independiente Ronda 1 `NO-GO` por `SEC-E3-05` + Ronda 2 `GO` tras remediación), `migration-architect` (coordinación, ejecución `mvn clean verify` en PostgreSQL `16.3` e integración documental).
- **Archivos creados (`31`):**
  - Transversal (`shared/web`, `1`): `ProblemDetailFactory.java`.
  - Aplicación (`auth/application`, `6`): `JafethUserPrincipal.java`, `JafethUserDetailsService.java`, `LoginAttemptTracker.java`, `LoginRateLimitService.java`, `SecurityAuditLogger.java`, `AuthService.java`.
  - Configuración (`auth/config`, `1`): `SpaCsrfTokenRequestHandler.java`.
  - Web, DTOs, Sesiones y Filtros (`auth/web/**`, `15`): `LoginRequest.java`, `ChangePasswordRequest.java`, `RoleSummaryResponse.java`, `AuthUserResponse.java`, `AuthController.java`, `ActiveUserSessionRegistry.java`, `HttpSessionManager.java`, `AuthExceptionHandler.java`, `ProblemDetailResponseWriter.java`, `ProblemAuthenticationEntryPoint.java`, `ProblemAccessDeniedHandler.java`, `LoginRateLimitFilter.java`, `CsrfCookieFilter.java`, `AbsoluteSessionExpirationFilter.java`, `MustChangePasswordGuardFilter.java`.
  - Pruebas (`7`): `AuthServiceTest.java`, `LoginRateLimitServiceTest.java`, `SecurityAuditLoggerTest.java`, `SecurityConfigCorsValidationTest.java`, `ActiveUserSessionRegistryTest.java`, `AuthControllerWebMvcTest.java`, `AuthEndpointsSmokeIT.java`.
  - Documentación (`1`): `documentation/implementation/module-auth.md`.
- **Archivos modificados (`23`):**
  - Remediación `E3.1` + integración `E3.2` en `backend/` (`15`): `application.yml`, `application-dev.yml`, `application-prod.yml`, `InvalidCredentialsException.java`, `RoleInfo.java`, `JpaUsuarioRepository.java`, `JpaUserAccountAdapter.java`, `AdminBootstrapService.java`, `SecurityConfig.java`, `GlobalExceptionHandler.java`, `OpenApiConfig.java`, `ModularArchitectureTest.java`, `AuthSecurityYamlConfigTest.java`, `AdminBootstrapServiceTest.java`, `UsuarioPersistenceIT.java`.
  - Documentación y trazabilidad en `documentation/` (`8`): `documentation/implementation/implementation-plan.md`, `documentation/implementation/decisions-log.md` (`DEC-IMPL-15`), `documentation/implementation/wave1-openapi-contract.md`, `documentation/implementation/testing-strategy.md`, `documentation/architecture/target-architecture.md`, `documentation/qa/test-plan.md` (§4.5), `documentation/qa/security-findings.md` (§10 cierres + §11 Ronda 1/2 `GO`), `documentation/implementation/progress.md`.
- **Pruebas / Verificaciones ejecutadas (`2026-12-04`):**
  - `mvn.cmd -B -ntp -f backend/pom.xml clean verify` (Oracle JDK `21.0.6`, UTF-8, `America/Bogota`, PG `16.3` `jafethsoft_test`): **`BUILD SUCCESS` (`44.667 s`)**:
    - Surefire: **`206/206` OK** (`ModularArchitectureTest` `6`, `AdminBootstrapServiceTest` `29`, `AuthServiceTest` `13`, `LoginRateLimitServiceTest` `2`, `SecurityAuditLoggerTest` `1`, `AuthSecurityYamlConfigTest` `7`, `PasswordEncoderConfigTest` `5`, `SecurityConfigCorsValidationTest` `6`, `ActiveUserSessionRegistryTest` `2`, `AuthControllerWebMvcTest` `9`, `StackCompatibilitySmokeTest` `2`, `ConsecutiveServiceTest` `9`, `MoneyFormatterTest` `25`, `NumberToWordsServiceTest` `56`, `FlywaySecurityConfigTest` `22`, `GlobalExceptionHandlerTest` `12`).
    - Failsafe (PostgreSQL `16.3` `jafethsoft_test`): **`18/18` OK** (`AdminBootstrapRunnerIT` `2`, `UsuarioPersistenceIT` `5`, `AuthEndpointsSmokeIT` `2`, `ApplicationContextAndFlywayIT` `2`, `BogotaTimeAndPrecisionIT` `2`, `ConsecutiveServiceIT` `5`).
    - **Total:** **`224/224` OK** (`0` fallos, `0` errores, `0` omitidos).
  - Auditoría independiente `qa-security` (`security-findings.md` §11):
    - **Ronda 1 (`NO-GO`):** `4/4` hallazgos de `E3.1` cerrados; detectó `SEC-E3-05` (Alta — bypass CWE-436 por `%XX` sobre `getRequestURI()`), `QA-E3-06` (Media — `ActiveUserSessionRegistry`), `QA-E3-07` (Baja — `RoleInfo` serializable) y `QA-E3-08` (Baja — `Argon2id` en `@Transactional` de `changePassword`).
    - **Ronda 2 (`GO`):** remediados y verificados con pruebas de regresión sobre `@WebMvcTest` y Tomcat 11 + PG `16.3` (`0` Críticos, `0` Altos, `0` Medios, `0` Bajos abiertos) → dictamen **`GO — SUBTAREA E3.2 APROBADA`**.
  - Integridad de alcance y legado: `0` cambios en `backend/pom.xml`, `database/`, `frontend/`, `reports/`, `legacy-vbnet/`, `treasury` y `reporting`; SHA-256 `legacy-vbnet/jafeth.mdb` = `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`.
- **Resultado:** **Validada por QA (`GO` Ronda 2) y Cerrada formalmente con aprobación del propietario (`2026-12-04`). Subtarea `E3.3` pendiente de autorización expresa (sin merge a `main` ni push).**
- **Commits asociados (`feat/wave1-e3-backend-auth`):**
  - `3c7ac2c` (`feat(auth): remediar hallazgos E3.1 e implementar Security 7.1, CSRF SPA, sesiones y endpoints REST (E3.2)` — `45` archivos en `backend/`)
  - `4008730` (`docs(e3): sincronizar module-auth, contratos, trazabilidad y auditoria QA GO de E3.2` — `9` archivos en `documentation/`)

### Tarea `E3.3` — Endurecimiento de Sesiones (`30m`/`8h` por `Clock` + `revokeAllSessions`) y Suites Exhaustivas de Integración Real en PostgreSQL `16.3` (Líneas A–F) (Rama `feat/wave1-e3-backend-auth`)
- **Identificador:** `E3.3`
- **Objetivo:** Validar integralmente el comportamiento real del backend `auth` sobre Tomcat 11 + PostgreSQL `16.3` (`jafethsoft_test`) en las seis líneas de trabajo A–F (concurrencia/bloqueo, tiempo/expiraciones `30m`/`8h` sin esperas reales, sesiones/rotación/revocación multi-sesión, usuarios inactivos `activo=false`, rate limiting/anti-spoofing `X-Forwarded-For` y matriz RBAC completa de los 3 roles), incorporando el control determinista por `Clock` de inactividad `30m` y revocación total de sesiones ante desactivación.
- **Agentes responsables:** `backend-java` (endurecimiento puntual y suites `*IT.java`), `qa-security` (auditoría independiente §12), `migration-architect` (verificación inicial Git, ejecución `mvn clean verify` sobre PG `16.3` y consolidación documental).
- **Archivos creados (`3` en `backend/src/test/`):**
  - `backend/src/test/java/com/jafethsoft/auth/integration/MutableTestClock.java`
  - `backend/src/test/java/com/jafethsoft/auth/integration/BruteForceAndRateLimitIT.java` (Líneas A, E y `TC-AUTH-01/03/04`)
  - `backend/src/test/java/com/jafethsoft/auth/integration/AuthFlowSecurityIT.java` (Líneas B, C, D, F y `TC-AUTH-02/05`, `TC-SEC-02/06/07`)
- **Archivos modificados (`15`):**
  - Backend (`9`): `AuthProperties.java`, `application.yml`, `HttpSessionManager.java`, `AbsoluteSessionExpirationFilter.java`, `ActiveUserSessionRegistry.java`, `MustChangePasswordGuardFilter.java`, `SecurityConfig.java`, `AuthSecurityYamlConfigTest.java`, `ActiveUserSessionRegistryTest.java`.
  - Documentación (`6`): `documentation/implementation/module-auth.md`, `documentation/implementation/progress.md`, `documentation/implementation/implementation-plan.md`, `documentation/implementation/testing-strategy.md`, `documentation/qa/test-plan.md`, `documentation/qa/security-findings.md` (§12).
- **Pruebas / Verificaciones ejecutadas (`2026-12-04`):**
  - `mvn.cmd -B -ntp -f backend/pom.xml clean verify` (Oracle JDK `21.0.6`, UTF-8, `America/Bogota`, PG `16.3` `jafethsoft_test`): **`BUILD SUCCESS` (`50.424 s`)**:
    - Surefire: **`207/207` OK** (`ActiveUserSessionRegistryTest` `3`, `AuthSecurityYamlConfigTest` `7`, `ModularArchitectureTest` `6`, resto intacto).
    - Failsafe (Tomcat 11 + PostgreSQL `16.3` `jafethsoft_test`): **`27/27` OK** (`BruteForceAndRateLimitIT` `4`, `AuthFlowSecurityIT` `5`, `AuthEndpointsSmokeIT` `2`, `UsuarioPersistenceIT` `5`, `AdminBootstrapRunnerIT` `2`, `ApplicationContextAndFlywayIT` `2`, `BogotaTimeAndPrecisionIT` `2`, `ConsecutiveServiceIT` `5`).
    - **Total:** **`234/234` OK** (`0` fallos, `0` errores, `0` omitidos; `0` `Thread.sleep`).
  - Auditoría independiente `qa-security` (`security-findings.md` §12): **`0` Críticos, `0` Altos, `0` Medios, `1` Bajo documental (`DOC-E3-09`, remediado en `module-auth.md`, verificación formal en `E3.4`)**, dictamen **`GO — SUBETAPA E3.3 APROBADA`**.
  - Integridad de alcance y legado: `0` cambios en `backend/pom.xml`, `database/`, `frontend/`, `reports/`, `legacy-vbnet/`, `treasury` y `reporting`; SHA-256 `legacy-vbnet/jafeth.mdb` = `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`.
- **Resultado:** **Cerrada y Aprobada (`GO` §12 + aprobación del propietario `2026-12-04`).**
- **Commits asociados (`feat/wave1-e3-backend-auth`):**
  - `cdf0bd1` (`test(auth): endurecer expiracion 30m/8h por Clock y agregar suites IT de concurrencia, sesiones y RBAC (E3.3)` — `12` archivos en `backend/`)
  - `b21208e` (`docs(e3): registrar resultados E3.3, auditoria QA GO y trazabilidad actualizada` — `6` archivos en `documentation/`)

### Tarea `E3.4` — Auditoría Previa Integral, Remediaciones (`E3.4.1`), Verificación (`E3.4.2`), Auditoría Independiente (`E3.4.3`) y Cierre Documental del Gate `E3 → E4/E6` (`E3.4.4`) (Rama `feat/wave1-e3-backend-auth`)
- **Identificador:** `E3.4` (`E3.4.1`, `E3.4.2`, `E3.4.3`, `E3.4.4`)
- **Objetivo:** Auditar conjuntamente `E3.1`–`E3.3`, remediar los hallazgos Medios reales detectados (`AUD-E3-01` recuperación ante sesiones obsoletas en rutas públicas y `AUD-E3-02` atomicidad concurrente de `ActiveUserSessionRegistry`) junto con los 3 *quick wins* autorizados (`SEC-E3-10` log `PASSWORD_CHANGE_FAILED`, `AUD-E3-06` *fail-fast* `BruteForce`, `AUD-E3-03(b)` `@Parameter(hidden = true)`), reconfirmar `mvn clean verify` y licencias (`0` AGPL), obtener dictamen independiente `GO` de `qa-security` (`E3.4.3`) y ejecutar el cierre documental integral (`E3.4.4`, `DEC-IMPL-16`, `DOC-E3-09`, `G-01`–`G-05`, `§13` de `security-findings.md`).
- **Agentes responsables:** `backend-java` (`E3.4.1`), `qa-security` (revisión previa y auditoría independiente `E3.4.3` `GO` §13), `migration-architect` (coordinación, `E3.4.2` y cierre documental `E3.4.4`).
- **Archivos modificados en `E3.4.1` (`12` en `backend/` + `1` en `documentation/`):**
  - Backend producción (`7`): `AbsoluteSessionExpirationFilter.java`, `MustChangePasswordGuardFilter.java`, `ActiveUserSessionRegistry.java`, `SecurityAuditLogger.java`, `AuthService.java`, `AuthProperties.java`, `AuthController.java`.
  - Backend pruebas (`5`): `ActiveUserSessionRegistryTest.java`, `SecurityAuditLoggerTest.java`, `AuthServiceTest.java`, `AuthSecurityYamlConfigTest.java`, `AuthFlowSecurityIT.java`.
- **Archivos modificados en `E3.4.4` (`11` en `documentation/`, incluyendo `module-auth.md`):**
  - `documentation/implementation/module-auth.md`, `documentation/qa/security-findings.md` (§13 + cierre `DOC-E3-09` y `QA-E1-05`), `documentation/implementation/progress.md`, `documentation/implementation/decisions-log.md` (`DEC-IMPL-16`), `documentation/architecture/target-architecture.md`, `documentation/qa/test-plan.md`, `documentation/implementation/implementation-plan.md`, `documentation/implementation/testing-strategy.md`, `documentation/implementation/wave1-openapi-contract.md`, `documentation/implementation/module-shared.md`, `documentation/operations/local-setup.md`.
- **Pruebas y verificaciones ejecutadas (`2026-12-04`):**
  - Pruebas específicas `E3.4.1`: `27/27` unitarias (`5.820 s`) + `AuthFlowSecurityIT` `7/7` (`16.300 s`, Tomcat `11.0.27` + PG `16.3`).
  - `mvn clean verify` completo (Oracle JDK `21.0.6`, UTF-8, `America/Bogota`, PG `16.3` `jafethsoft_test`): **`BUILD SUCCESS` (`51.607 s`)** — **Surefire `210/210` OK** + **Failsafe `29/29` OK** = **`239/239` OK** (`0` fallos, `0` errores, `0` omitidas; `0` `Thread.sleep`).
  - Licencias y dependencias (`E3.4.2`): `187` artefactos en `THIRD-PARTY.txt` y `dependency-tree.txt`, **`0` AGPL**, **`0` `itext`/`lowagie`**, `backend/pom.xml` intacto desde `E3.1`.
  - Auditoría independiente `qa-security` (`E3.4.3`, `security-findings.md` §13): **`5/5` hallazgos técnicos de `E3.4.1` cerrados y verificados + `DOC-E3-09` cerrado**, **`0` hallazgos Críticos/Altos/Medios abiertos**, **`0` defectos nuevos**, dictamen **`GO — ETAPA E3 APROBADA PARA CIERRE FORMAL`**.
  - Integridad de alcance y legado: `0` secretos; `0` cambios en `backend/pom.xml`, `database/`, `frontend/`, `reports/`, `legacy-vbnet/`, `treasury` y `reporting`; SHA-256 `legacy-vbnet/jafeth.mdb` = `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`; `main` intacta en `785118f`.
- **Resultado:** **Etapa `E3` Completada, Aprobada (`GO` §13) e Integrada en `main` (`37fedb6`).**
- **Commits asociados (`E3.4`):** `96c3bde` (`fix(auth)` `E3.4.1`), `4ec8443` (`docs(e3)` `E3.4.4`), merge en `main` `37fedb6`.

### Tarea `E4.1` — Alineación Pre-`E4` (`DEC-IMPL-17`), Dominio Puro `treasury.domain` y Persistencia/Consultas `caja_menor` (Rama `feat/wave1-e4-backend-treasury`)
- **Identificador:** `E4.1`
- **Objetivo:** Crear la rama `feat/wave1-e4-backend-treasury` desde `main` (`37fedb6`), registrar `DEC-IMPL-17` y alinear `wave1-openapi-contract.md` §4, validar con `database-specialist` el mapeo 1:1 de `CajaMenorEntity` contra `V2` (`ddl-auto=validate`) y las consultas parametrizadas sobre PostgreSQL `16.3`, implementar `treasury.domain` (100 % puro) + `treasury.infrastructure.persistence` (`JdbcClient` parametrizado sin acoplamiento a `auth.infrastructure`), ejecutar verificación completa y obtener auditoría independiente de `qa-security`.
- **Agentes responsables:** `migration-architect` (rama, `DEC-IMPL-17`, coordinación, verificación Maven), `database-specialist` (especificación técnica SQL/`V2` en modo solo lectura), `backend-java-impl` (implementación y suites de prueba `E4.1`), `qa-security` (auditoría independiente §14).
- **Archivos creados (`15` en `backend/`):**
  - Dominio puro (`treasury/domain`, `10`): `EstadoEgreso.java`, `UsuarioResumen.java`, `AnulacionInfo.java`, `NuevoEgresoData.java`, `Egreso.java`, `EgresoSort.java`, `EgresoFiltro.java`, `EgresoPageResult.java`, `LockedEgresoState.java`, `EgresoRepositoryPort.java`.
  - Persistencia (`treasury/infrastructure/persistence`, `2`): `CajaMenorEntity.java`, `JdbcEgresoRepositoryAdapter.java`.
  - Pruebas (`treasury`, `3`): `EgresoDomainTest.java`, `JdbcEgresoRepositoryAdapterTest.java`, `CajaMenorPersistenceIT.java`.
- **Archivos modificados (`7`):**
  - Backend (`2`): `backend/src/main/java/com/jafethsoft/treasury/package-info.java` y `backend/src/test/java/com/jafethsoft/auth/web/AuthControllerWebMvcTest.java` *(parche autorizado exclusivamente para `QA-E4-01` con `Clock.fixed(...)`; `0` cambios en `auth/src/main/**`)*.
  - Documentación (`5`): `documentation/implementation/decisions-log.md` (`DEC-IMPL-17`), `documentation/implementation/wave1-openapi-contract.md` (§4), `documentation/implementation/implementation-plan.md` (plan `E4.1`–`E4.4`), `documentation/qa/security-findings.md` (§14 Ronda 1 y §14.4 Ronda 2 `GO`), `documentation/implementation/progress.md`.
- **Pruebas y verificaciones ejecutadas (`2026-12-07`, Oracle JDK `21.0.6`, UTF-8, `America/Bogota`, PostgreSQL `16.3` `jafethsoft_test`):**
  - **Ronda 1 (`GO CONDICIONADO` §14):** `47/47` unitarias/ArchUnit `E4.1` + `34/34` Failsafe PG `16.3` (`5/5` `CajaMenorPersistenceIT`) OK; `1` fallo preexistente de `E3` en `AuthControllerWebMvcTest.java:255` (`QA-E4-01`) + `3` Medios (`SEC-E4-01`, `QA-E4-02`, `SEC-E4-02`) y `2` Bajos (`QA-E4-03`, `QA-E4-04`) propios de `E4.1`.
  - **Ronda 2 tras parche de cierre autorizado (`mvn.cmd -B -ntp -f backend/pom.xml clean verify` — `BUILD SUCCESS` en `53.678 s`):**
    - **Surefire (`261/261` OK en `18` suites):** `EgresoDomainTest` **`47/47`**, `JdbcEgresoRepositoryAdapterTest` **`4/4`**, `AuthControllerWebMvcTest` **`9/9`**, `ModularArchitectureTest` **`6/6`**, más todas las suites de `auth` y `shared` al `100 %`.
    - **Failsafe (`34/34` OK en Tomcat `11.0.27` + PG `16.3`):** `CajaMenorPersistenceIT` **`5/5`** (`1.109 s`) + `29/29` ITs de `auth`/`shared` OK.
    - **Total:** **`295/295` OK** (`0` fallos, `0` errores, `0` omitidos).
  - Integridad de alcance y legado: `0` cambios en `backend/pom.xml`, `database/migrations/`, `legacy-vbnet/`, `frontend/`, `reports/`, `shared/` y `auth/src/main/**`; `git diff --check -- backend/` limpio; SHA-256 `legacy-vbnet/jafeth.mdb` = `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`.
- **Auditoría independiente `qa-security` (`security-findings.md` §14.4 Ronda 2):**
  - **Dictamen Final:** **`GO — SUBTAREA E4.1 APROBADA`** (`6/6` hallazgos cerrados y verificados: `QA-E4-01`, `SEC-E4-01`, `QA-E4-02`, `SEC-E4-02`, `QA-E4-03`, `QA-E4-04`; **`0` Críticos, `0` Altos, `0` Medios, `0` Bajos abiertos**; `0` defectos nuevos).
- **Resultado:** **Subtarea `E4.1` completada, aprobada por QA (`GO` §14.4) y consolidada en commit `9978342`.**
- **Commit asociado (`E4.1`):** `9978342` (`feat(treasury): implementar dominio y persistencia de egresos - E4.1`).

### Tarea `E4.2` — Capa de Aplicación (`EgresoService`), Adaptador REST (`EgresoController`), RBAC/CSRF/OpenAPI 3, Cierre `AUD-E3-05` y `module-treasury.md` (Rama `feat/wave1-e4-backend-treasury`)
- **Identificador:** `E4.2`
- **Objetivo:** Implementar `treasury.application` (`EgresoService`, comandos/resultados, `TreasuryAuditLogger` sanitizado anti-CRLF), `treasury.web` (`EgresoController` con los `5` endpoints exactos de `wave1-openapi-contract.md` §4/§6, `0` `PUT`/`PATCH`/`DELETE`, `8` DTOs `record`, `@PreAuthorize` 3 roles, CSRF obligatorio, `Cache-Control: no-store`, OpenAPI 3 con `@Content ProblemDetail` y `TreasuryExceptionHandler` para `PessimisticLockingFailureException` → `409`), cerrar **`AUD-E3-05`** en `ModularArchitectureTest` (`10/10` reglas sin `.allowEmptyShould(true)`), añadir suites unitarias y `@WebMvcTest`, crear `documentation/implementation/module-treasury.md` y obtener auditoría independiente de `qa-security`.
- **Agentes responsables:** `backend-java-impl` (implementación, ArchUnit, pruebas y `module-treasury.md`), `qa-security` (auditoría independiente §15), `migration-architect` (verificación `mvn clean verify` sobre PG `16.3` y sincronización documental).
- **Archivos creados (`19`):**
  - Aplicación (`treasury/application`, `5`): `CrearEgresoCommand.java`, `AnularEgresoCommand.java`, `EgresoCreadoResult.java`, `TreasuryAuditLogger.java`, `EgresoService.java`.
  - Web y DTOs (`treasury/web/**`, `10`): `EgresoController.java`, `TreasuryExceptionHandler.java`, `ProvisionalConsecutivoResponse.java`, `CrearEgresoRequest.java`, `AnularEgresoRequest.java`, `UsuarioResumenResponse.java`, `AnulacionResponse.java`, `EgresoResponse.java`, `EgresoCreadoResponse.java`, `EgresoPageResponse.java`.
  - Pruebas (`test/treasury`, `3`): `TreasuryAuditLoggerTest.java`, `EgresoServiceTest.java`, `EgresoControllerWebMvcTest.java`.
  - Documentación (`1`): `documentation/implementation/module-treasury.md`.
- **Archivos modificados (`6`):**
  - Backend (`2`): `backend/src/main/java/com/jafethsoft/treasury/package-info.java`, `backend/src/test/java/com/jafethsoft/architecture/ModularArchitectureTest.java` (`AUD-E3-05` cerrado).
  - Documentación (`4`): `documentation/qa/security-findings.md` (§15 + cierre `AUD-E3-05`), `documentation/implementation/progress.md`, `documentation/implementation/implementation-plan.md`, `documentation/implementation/wave1-openapi-contract.md`.
- **Pruebas y verificaciones ejecutadas (`2026-12-07`, Oracle JDK `21.0.6`, UTF-8, `America/Bogota`, PostgreSQL `16.3` `jafethsoft_test`):**
  - `mvn.cmd -B -ntp -f backend/pom.xml clean verify`: **`BUILD SUCCESS` (`01:17 min`)**:
    - **Surefire (`280/280` OK en `21` suites):** `ModularArchitectureTest` **`10/10`** (`AUD-E3-05` cerrado), `EgresoServiceTest` **`7/7`**, `TreasuryAuditLoggerTest` **`2/2`**, `EgresoControllerWebMvcTest` **`6/6`**, `EgresoDomainTest` **`47/47`**, `JdbcEgresoRepositoryAdapterTest` **`4/4`**, `AuthControllerWebMvcTest` **`9/9`**, resto `auth`/`shared` `195/195`.
    - **Failsafe (`34/34` OK en Tomcat `11.0.27` + PG `16.3`):** `CajaMenorPersistenceIT` **`5/5`** (`1.446 s`) + `29/29` ITs `auth`/`shared`.
    - **Total:** **`314/314` OK** (`0` fallos, `0` errores, `0` omitidos).
  - Integridad de alcance y legado: `0` cambios en `E4.1` (`treasury/domain/**`, `treasury/infrastructure/**`, tests `E4.1`), `backend/pom.xml`, `database/migrations/`, `legacy-vbnet/`, `auth/`, `shared/`, `frontend/` y `reports/`; `git diff --check -- backend/` limpio; SHA-256 `legacy-vbnet/jafeth.mdb` = `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`.
- **Auditoría independiente `qa-security` (`security-findings.md` §15):**
  - **Dictamen:** **`GO — SUBTAREA E4.2 APROBADA`** (`0` Críticos, `0` Altos, `0` Medios; `2` Bajos no bloqueantes: `DOC-E4-05` sincronizado en `module-treasury.md` y `QA-E4-06` en seguimiento `E4.3`/`E4.4`; **`AUD-E3-05` CERRADO Y VERIFICADO**).
- **Resultado:** **Subtarea `E4.2` completada, aprobada por QA (`GO` §15) y consolidada en commit `525e9ae`.**
- **Commit asociado (`E4.2`):** `525e9ae` (`feat(treasury): implementar servicio, API REST, RBAC y cierre AUD-E3-05 - E4.2`).

### Tarea `E4.3` — Suites HTTP de Integración Real en Tomcat `11` + PostgreSQL `16.3` (`*IT.java`) y Matriz de Regresión QA (Rama `feat/wave1-e4-backend-treasury`)
- **Identificador:** `E4.3`
- **Objetivo:** Verificar integralmente el módulo `treasury` de extremo a extremo mediante pruebas HTTP reales sobre Tomcat `11` (`RANDOM_PORT`) y PostgreSQL `16.3` (`jafethsoft_test`, sin mocks ni `Thread.sleep`), cubriendo matriz RBAC completa + `must_change_password` + expulsión `activo = FALSE` (`QA-E4-06`), inmutabilidad estructural y anulación concurrente (`8` hilos), creación concurrente (`20` solicitudes HTTP simultáneas), precisión `NUMERIC(14,2)` / `HALF_UP` / letras RAE, bordes de medianoche `America/Bogota`, CSRF/SQLi/LIKE/XSS/ProblemDetail, crear `documentation/qa/regression-matrix.md` y obtener auditoría independiente de `qa-security`.
- **Agentes responsables:** `backend-java-impl` (suites `*IT.java`), `qa-security` (auditoría independiente §16 y diseño de `regression-matrix.md`), `migration-architect` (ejecución `mvn clean verify` y sincronización documental).
- **Archivos creados (`3`):**
  - Integración `treasury` (`2`): `backend/src/test/java/com/jafethsoft/treasury/integration/EgresoSecurityAndFlowIT.java` (`5` tests), `backend/src/test/java/com/jafethsoft/treasury/integration/EgresoConcurrencyIT.java` (`3` tests).
  - Documentación QA (`1`): `documentation/qa/regression-matrix.md`.
- **Archivos modificados (`5`, únicamente documentación):**
  - `documentation/qa/security-findings.md` (§16), `documentation/qa/test-plan.md` (§4.6), `documentation/implementation/module-treasury.md` (§5–§6), `documentation/implementation/progress.md`, `documentation/implementation/implementation-plan.md`.
- **Pruebas y verificaciones ejecutadas (`2026-12-09`, Oracle JDK `21.0.6`, UTF-8, `America/Bogota`, Tomcat `11.0.27` + PostgreSQL `16.3` `jafethsoft_test`):**
  - `mvn.cmd -B -ntp -f backend/pom.xml clean verify`: **`BUILD SUCCESS` (`01:29 min`)**:
    - **Surefire (`280/280` OK en `21` suites):** `ModularArchitectureTest` `10/10`, `EgresoDomainTest` `47/47`, `JdbcEgresoRepositoryAdapterTest` `4/4`, `EgresoServiceTest` `7/7`, `TreasuryAuditLoggerTest` `2/2`, `EgresoControllerWebMvcTest` `6/6`, `auth`/`shared` `204/204`.
    - **Failsafe (`42/42` OK en `11` suites):** **`EgresoSecurityAndFlowIT` `5/5`** (`4.520 s`), **`EgresoConcurrencyIT` `3/3`** (`3.409 s`), `CajaMenorPersistenceIT` `5/5` (`1.473 s`), más `29/29` ITs `auth`/`shared`.
    - **Total:** **`322/322` OK** (`0` fallos, `0` errores, `0` omitidos; `0` mocks en ITs; `0` `Thread.sleep`).
  - Integridad de alcance y legado: **`0` cambios en `backend/src/main/**`**, `E4.1`, `E4.2`, `backend/pom.xml`, `database/migrations/`, `legacy-vbnet/`, `frontend/` y `reports/`; `git diff --check -- backend/` limpio; SHA-256 `legacy-vbnet/jafeth.mdb` = `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`.
- **Auditoría independiente `qa-security` (`security-findings.md` §16):**
  - **Dictamen:** **`GO — SUBTAREA E4.3 APROBADA`** (`0` Críticos, `0` Altos, `0` Medios, `0` Bajos nuevos; cobertura IT pendiente de `QA-E4-06` cerrada y verificada).
- **Resultado:** **Subtarea `E4.3` completada, aprobada por QA (`GO` §16) y consolidada en commit `6023c93`.**
- **Commit asociado (`E4.3`):** `6023c93` (`test(treasury): agregar suites IT reales HTTP, concurrencia y matriz de regresion - E4.3`).

### Tarea `E4.4` — Auditoría Consolidada QA/Seguridad, Verificación de Licencias y Cierre Documental del Gate `E4 → E5/E7` (Rama `feat/wave1-e4-backend-treasury`)
- **Identificador:** `E4.4`
- **Objetivo:** Auditar integralmente el alcance consolidado `E4.1`–`E4.3` sobre el commit `6023c93`, re-ejecutar `mvn clean verify` completo contra PostgreSQL `16.3` (`jafethsoft_test`), verificar el árbol completo de dependencias y licencias (`0` AGPL, `0` `itext`/`lowagie`), obtener el dictamen independiente consolidado `GO/NO-GO` de `qa-security` para el Gate `E4 → E5/E7` y sincronizar toda la documentación de cierre sin modificar código fuente, migraciones, `pom.xml` ni `legacy-vbnet/`.
- **Agentes responsables:** `qa-security` (auditoría consolidada independiente en modo solo lectura — §17 `GO`), `migration-architect` (verificación Git/secretos/SHA-256, re-ejecución Maven y licencias, y sincronización documental de cierre).
- **Archivos modificados (`9`, únicamente documentación en `documentation/`):**
  - `documentation/qa/security-findings.md` (§17 + cierre formal `DOC-E4-05`), `documentation/qa/regression-matrix.md`, `documentation/qa/test-plan.md`, `documentation/implementation/module-treasury.md`, `documentation/implementation/progress.md`, `documentation/implementation/implementation-plan.md`, `documentation/implementation/testing-strategy.md`, `documentation/implementation/wave1-openapi-contract.md`, `documentation/architecture/target-architecture.md`.
- **Pruebas y verificaciones ejecutadas (`2026-12-09`, sobre commit `6023c93`, Oracle JDK `21.0.6`, UTF-8, `America/Bogota`, Tomcat `11.0.27` + PostgreSQL `16.3` `jafethsoft_test`):**
  - `mvn.cmd -B -ntp -f backend/pom.xml clean verify`: **`BUILD SUCCESS` (`55.075 s`)**:
    - **Surefire (`280/280` OK en `21` suites):** `ModularArchitectureTest` **`10/10`** (`1.962 s`), `EgresoDomainTest` **`47/47`**, `JdbcEgresoRepositoryAdapterTest` **`4/4`**, `EgresoServiceTest` **`7/7`**, `TreasuryAuditLoggerTest` **`2/2`**, `EgresoControllerWebMvcTest` **`6/6`**, `AuthControllerWebMvcTest` **`9/9`**, resto `auth`/`shared` `195/195`.
    - **Failsafe (`42/42` OK en `11` suites):** `EgresoSecurityAndFlowIT` **`5/5`** (`3.155 s`), `EgresoConcurrencyIT` **`3/3`** (`2.129 s`), `CajaMenorPersistenceIT` **`5/5`** (`1.169 s`), más `29/29` ITs `auth`/`shared`.
    - **Total:** **`322/322` OK** (`0` fallos, `0` errores, `0` omitidos; `0` mocks en ITs; `0` `Thread.sleep`).
  - Auditoría fresca de árbol de dependencias y licencias (`mvn -B -ntp -o -f backend/pom.xml dependency:tree` + `org.codehaus.mojo:license-maven-plugin:2.6.0:add-third-party`): **`187` artefactos verificados en `THIRD-PARTY.txt` y `dependency-tree.txt`**, **`0` AGPL**, **`0` `itext`/`lowagie`** (`Spring Boot 4.1.3`, `Spring Security 7.1.3`, `Hibernate 7.4.15.Final`, `Flyway 12.4.0`, `PostgreSQL JDBC 42.7.14`, `JasperReports 7.1.1` + `OpenPDF 3.0.5.jaspersoft.1` [`MPL-2.0 OR LGPL-2.1+`], `bcprov-jdk18on:1.87` MIT-equivalente, `ArchUnit 1.5.1`, `PDFBox 3.0.8`).
  - Integridad de alcance, secretos y legado: `0` cambios en `backend/`, `database/`, `legacy-vbnet/`, `frontend/` y `reports/`; `0` secretos en `backend/src/main/**`; `main` intacta en `37fedb6`; SHA-256 `legacy-vbnet/jafeth.mdb` = `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`.
- **Auditoría consolidada independiente `qa-security` (`security-findings.md` §17):**
  - **Dictamen Final Consolidado:** **`GO — ETAPA E4 APROBADA PARA CIERRE FORMAL`** (`0` Críticos, `0` Altos, `0` Medios abiertos; `8` ítems + cobertura IT `QA-E4-06` cerrados y verificados en `E4`, incluido cierre formal de `DOC-E4-05`; elementos diferidos/riesgos aceptados conservados con trazabilidad hacia `E5`/`E6`/`E8`/Ola 2).
- **Resultado:** **Etapa `E4` Completada y Aprobada por QA (`GO` §17) — Pendiente revisión y autorización expresa del propietario para commit documental `E4.4`, `merge --no-ff` a `main` y habilitación posterior de `E5`/`E6`/`E7` (sin commits, merge ni push en `E4.4`).**
- **Commits asociados (`E4.4`):** `1dca3f5` (`docs(treasury): cerrar auditoria y documentacion de Etapa E4 - E4.4`), integrado en `main` mediante `merge --no-ff` en `1da8bdb`.

### Tarea `E5.1` — Plantilla `recibo_egreso.jrxml` (JRXML 7.1.1), Font Extensions Oficiales y Verificación PDFBox (Rama `feat/wave1-e5-backend-reporting`)
- **Identificador:** `E5.1`
- **Objetivo:** Crear la plantilla técnica parametrizable `reports/templates/recibo_egreso.jrxml` en formato nativo JasperReports 7.1.1, empaquetar las fuentes oficiales `Liberation Sans` (`2.1.5`, SIL OFL 1.1) y `Liberation Sans Narrow` (`1.07.6`, GPL-2.0 con Font Exception) con `fonts.xml` y `jasperreports_extension.properties` como fuente única vía `<resources>` en `backend/pom.xml`, verificar compilación y render PDFBox (`ACTIVO`/`ANULADO`), y completar auditoría independiente QA.
- **Agentes responsables:** `reports-specialist` (diseño JRXML 7.1.1 y Font Extensions), `migration-architect` (rama, recursos Maven, test PDFBox y documentación), `qa-security` (auditoría independiente §18 `GO`).
- **Archivos creados (`15`):**
  - Plantilla JRXML (`1`): `reports/templates/recibo_egreso.jrxml`.
  - Font Extensions y licencias (`13`): `reports/fonts/jasperreports_extension.properties`, `reports/fonts/fonts.xml`, `reports/fonts/liberation/LiberationSans-{Regular,Bold,Italic,BoldItalic}.ttf`, `reports/fonts/liberation/LiberationSansNarrow-{Regular,Bold,Italic,BoldItalic}.ttf`, `reports/fonts/LICENSE-LiberationSans-OFL-1.1.txt`, `reports/fonts/LICENSE-LiberationSansNarrow-GPL2-FontException.txt`, `reports/fonts/COPYING-GPL2.txt`.
  - Prueba técnica PDFBox (`1`): `backend/src/test/java/com/jafethsoft/reporting/ReciboEgresoTemplateTest.java`.
- **Archivos modificados (`5`):**
  - `backend/pom.xml` (únicamente `<resources>` de fuente única para `reports/templates` y `reports/fonts`; `0` nuevas dependencias).
  - Documentación (`4`): `documentation/implementation/decisions-log.md` (`DEC-IMPL-18`), `documentation/reports/report-mapping.md`, `documentation/qa/security-findings.md` (§18), `documentation/implementation/progress.md`.
- **Pruebas y verificaciones ejecutadas (`2026-12-09`, Oracle JDK `21.0.6`, UTF-8):**
  - `mvn.cmd -B -ntp -f backend/pom.xml test "-Dtest=ReciboEgresoTemplateTest,ModularArchitectureTest,StackCompatibilitySmokeTest"`: **`15/15` OK** (`8.485 s`) — `ReciboEgresoTemplateTest` `3/3` (`ACTIVO`, `ANULADO` con textos largos 255/500 chars + marca de agua en `<background>`, emisor opcional; 100 % fuentes `LiberationSans*` embebidas, `0` `Helvetica`), `ModularArchitectureTest` `10/10`, `StackCompatibilitySmokeTest` `2/2`.
  - Integridad legado: SHA-256 `legacy-vbnet/jafeth.mdb` = `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B` (intacto).
- **Auditoría independiente `qa-security` (`security-findings.md` §18):**
  - **Dictamen:** **`GO — SUBTAREA E5.1 APROBADA`** (`0` Críticos, `0` Altos, `0` Medios; `3/3` hallazgos Bajos `QA-E5.1-01..03` remediados y revalidados).
- **Resultado:** **Subtarea `E5.1` Completada, Aprobada por QA (`GO` §18) y consolidada en `feat/wave1-e5-backend-reporting` — Pendiente autorización expresa del propietario para iniciar `E5.2`.**
- **Commit asociado (`E5.1`):** `84f995f` (`feat(reporting): agregar plantilla recibo_egreso.jrxml y Font Extensions Liberation - E5.1`).

### Tarea `E5.2` — Servicio `ReciboEgresoPdfService`, Lectura `configuracion_empresa`, Caché JRXML, Marca de Agua `ANULADO` y Endpoint `GET /api/v1/egresos/{numero}/pdf` (Rama `feat/wave1-e5-backend-reporting`)
- **Identificador:** `E5.2`
- **Objetivo:** Implementar el módulo `com.jafethsoft.reporting` completo (dominio puro, lectura de `configuracion_empresa`, compilación/caché única de `recibo_egreso.jrxml`, generador de marca de agua diagonal `ANULADO`, servicio `ReciboEgresoPdfService`, controlador REST `GET /api/v1/egresos/{numero}/pdf`, cabeceras `DEC-IMPL-18` en `SecurityConfig`, ampliación de ArchUnit y pruebas unitarias/WebMvc/integración).
- **Agentes responsables:** `backend-java` / `migration-architect` (implementación, pruebas y `module-reporting.md`), `qa-security` (auditoría independiente §19 `GO`).
- **Archivos creados (`18`):**
  - Dominio puro (`6`): `reporting/domain/{CompanyEmisorConfig,CompanyConfigPort,ReciboEgresoReportData,PdfDocumentResult,ReciboEgresoRendererPort,ReportGenerationException}.java`.
  - Infraestructura (`4`): `reporting/infrastructure/persistence/JdbcCompanyConfigRepository.java`, `reporting/infrastructure/jasper/{JasperTemplateRegistry,WatermarkImageFactory,JasperReciboEgresoRenderer}.java`.
  - Aplicación (`1`): `reporting/application/ReciboEgresoPdfService.java`.
  - Web (`2`): `reporting/web/{ReciboEgresoPdfController,ReportingExceptionHandler}.java`.
  - Pruebas (`4`): `ReciboEgresoPdfServiceTest.java`, `JasperReciboEgresoRendererTest.java`, `ReciboEgresoPdfControllerWebMvcTest.java`, `CompanyConfigPersistenceIT.java`.
  - Documentación (`1`): `documentation/implementation/module-reporting.md`.
- **Archivos modificados (`5`):**
  - `backend/src/main/java/com/jafethsoft/auth/config/SecurityConfig.java` (cabeceras `DEC-IMPL-18` exclusivas para `GET /api/v1/egresos/{numero}/pdf`), `backend/src/main/java/com/jafethsoft/reporting/package-info.java`, `backend/src/test/java/com/jafethsoft/architecture/ModularArchitectureTest.java` (`13` reglas).
  - Documentación (`2`): `documentation/qa/security-findings.md` (§19), `documentation/implementation/progress.md`.
- **Pruebas y verificaciones ejecutadas (`2026-12-09`, Oracle JDK `21.0.6`, UTF-8, PostgreSQL `16.3` `jafethsoft_test`):**
  - `mvn clean verify` completo: **`BUILD SUCCESS` (`57.552 s`)** — **`297/297` Surefire** + **`43/43` Failsafe** = **`340/340` OK** (`0` fallos, `0` errores, `0` omitidos).
  - Revalidación post-remediación `QA-E5.2-01`/`QA-E5.2-02`: `JasperReciboEgresoRendererTest` (`3/3`) + `ModularArchitectureTest` (`13/13`) = **`16/16` OK**.
  - Integridad de alcance y legado: `0` nuevas deps Maven, `0` migraciones BD, `0` cambios en `legacy-vbnet/`, `treasury`, `shared`, `frontend/`; SHA-256 `legacy-vbnet/jafeth.mdb` intacto.
- **Auditoría independiente `qa-security` (`security-findings.md` §19):**
  - **Dictamen:** **`GO — SUBTAREA E5.2 APROBADA`** (`0` Críticos, `0` Altos, `0` Medios; `2/2` Bajos `QA-E5.2-01..02` remediados y verificados).
- **Resultado:** **Subtarea `E5.2` Completada, Aprobada por QA (`GO` §19) y consolidada en `feat/wave1-e5-backend-reporting` — Pendiente autorización expresa del propietario para iniciar `E5.3`.**
- **Commit asociado (`E5.2`):** `acd42a7` (`feat(reporting): implementar ReciboEgresoPdfService, configuracion_empresa y endpoint PDF - E5.2`).

### Tarea `E5.3` — Suite HTTP E2E `ReciboEgresoPdfIT`, Inspección Visual, Licencias y Cierre del Gate `E5 → E7/E8` (Rama `feat/wave1-e5-backend-reporting`)
- **Identificador:** `E5.3`
- **Objetivo:** Implementar la suite HTTP E2E `ReciboEgresoPdfIT` sobre Tomcat `11.0.27` y PostgreSQL `16.3` (`jafethsoft_test`), verificar extracción textual y renderizado visual (`PDFRenderer` 150 DPI), concurrencia `12` hilos, auditoría fresca de licencias (`THIRD-PARTY.txt`), `mvn clean verify` completo, integridad SHA-256 de `legacy-vbnet/jafeth.mdb`, dictamen consolidado independiente de `qa-security` y cierre documental del Gate `E5 → E7/E8`.
- **Agentes responsables:** `backend-java` / `migration-architect` (`ReciboEgresoPdfIT`, verificación Maven/licencias y sincronización documental), `qa-security` (auditoría independiente consolidada §20 `GO`).
- **Archivos creados (`1` en `backend/src/test/`):**
  - `backend/src/test/java/com/jafethsoft/reporting/integration/ReciboEgresoPdfIT.java` (`5` pruebas E2E reales, `0` mocks, `0` `Thread.sleep`).
- **Archivos modificados (`8`, únicamente documentación de cierre en `documentation/`):**
  - `documentation/qa/security-findings.md` (§20), `documentation/qa/test-plan.md` (§4.7), `documentation/qa/regression-matrix.md` (§2.5), `documentation/implementation/module-reporting.md`, `documentation/implementation/progress.md`, `documentation/implementation/implementation-plan.md`, `documentation/implementation/wave1-openapi-contract.md`, `documentation/reports/report-mapping.md`.
- **Pruebas y verificaciones ejecutadas (`2026-12-10`, Oracle JDK `21.0.6`, UTF-8, `America/Bogota`, Tomcat `11.0.27` + PostgreSQL `16.3` `jafethsoft_test`):**
  - `mvn clean verify`: **`BUILD SUCCESS` (`01:03 min`)** — **`297/297` Surefire** (`13/13` ArchUnit) + **`48/48` Failsafe** (`ReciboEgresoPdfIT` `5/5` en `4.313 s`) = **`345/345` OK** (`0` fallos, `0` errores, `0` omitidos).
  - Auditoría de licencias (`THIRD-PARTY.txt` + `dependency-tree.txt`): **`187` artefactos, `0` AGPL, `0` `itext`/`lowagie`**.
  - Integridad legado: SHA-256 `legacy-vbnet/jafeth.mdb` = `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B` (intacto).
- **Auditoría consolidada independiente `qa-security` (`security-findings.md` §20):**
  - **Dictamen Final Consolidado:** **`GO — ETAPA E5 APROBADA PARA CIERRE FORMAL E INTEGRACIÓN`** (`0` Críticos, `0` Altos, `0` Medios, `0` Bajos abiertos; cierre estético final `PD-03` trazado para `E8`).
- **Resultado:** **Etapa `E5` Completada, Aprobada por QA (`GO` §20) y consolidada en `feat/wave1-e5-backend-reporting` — Pendiente autorización expresa del propietario para `merge --no-ff` hacia `main`.**
- **Commit asociado (`E5.3`):** `test(reporting): agregar ReciboEgresoPdfIT E2E y cerrar Gate E5 - E5.3`.

---

## 3. Matriz de Trazabilidad de la Ola 1 (RTM Viva)

| ID | Módulo | Funcionalidad Original | Implementación Nueva (Ola 1) | Prueba / Validación | Estado | Evidencia |
|---|---|---|---|---|---|---|
| **TRZ-W1-01** | `auth` | `frm_controlacceso`, `tbl_usuarios`, `tbl_perfiles`, `encrip` | Login/Logout/Me/Change-Password/CSRF, `Argon2id`, fuerza bruta sin enumeración, sesiones `30m`/`8h` por `Clock`, recuperación en rutas públicas, registro atómico de sesiones, RBAC 3 roles | `TC-AUTH-01..05`, `TC-SEC-02/03/05/06/07/08` | `aprobado` | Integrada en `main` (`37fedb6`); `ADR-010`, `DEC-IMPL-14/15/16`, `wave1-openapi-contract.md`, `module-auth.md`, `239/239` OK, dictamen QA `GO` (`security-findings.md` §13) |
| **TRZ-W1-02** | `shared` | `consecutivo` (`MAX(VAL)+1`), `simbolos()`, formato Windows | `ConsecutiveService` (`SELECT FOR UPDATE`), `MoneyFormatter` (`HALF_UP`), `NumberToWordsService`, `America/Bogota`, `ProblemDetail` | `TC-CON-01..03`, `TC-MON-01/03`, `TC-NTW-01..04` | `aprobado` | `bbf8e60` (`E2.1`), `3efcd7d` (`E2.2`), `0acbd30` (`E2.3`) + cierre `E2.4`: `140/140` OK en PG `16.3`, `0` AGPL, `module-shared.md`, dictamen `GO` (`security-findings.md` §9) + sign-off formal propietario (`2026-12-03`) |
| **TRZ-W1-03** | `treasury` | `frm_cajamenor.btn_grabar_Click`, `cajamenor` | Provisional, `POST /egresos` (`>= $1.000`, atómico, `ADMIN`/`SELLER`), listado filtrable y detalle (3 roles) | `TC-DB-01..06`, `TC-RBAC-01..04`, `TC-MON-02`, `TC-CON-04`, `TC-SEC-02/03/07/08` | `aprobado` | `DEC-IMPL-17`, `module-treasury.md`, `regression-matrix.md`, `E4.1` (`9978342`) + `E4.2` (`525e9ae`) + `E4.3` (`6023c93`) + Gate `E4.4`: `322/322` OK en Tomcat `11.0.27` + PG `16.3`, `187` deps `0` AGPL, dictamen QA **`GO`** (`security-findings.md` §17; pendiente commit `E4.4` y merge a `main`) |
| **TRZ-W1-04** | `treasury` | `frm_cajamenor.btn_anular_Click` | `POST /egresos/{numero}/anular` (solo `ADMIN`, motivo obligatorio, conserva registro, sin `PUT`/`PATCH`/`DELETE`) | `TC-IMM-01..05`, `TC-SEC-01` | `aprobado` | `ADR-003`, `DEC-IMPL-17`, `module-treasury.md`, `regression-matrix.md`, `E4.1` (`9978342`) + `E4.2` (`525e9ae`) + `E4.3` (`6023c93`) + Gate `E4.4`: `8` hilos concurrentes `1` `200`/`7` `409`, `9/9` columnas intactas, dictamen QA **`GO`** (`security-findings.md` §17; pendiente commit `E4.4` y merge a `main`) |
| **TRZ-W1-05** | `reporting` | `rpt_egreso.rpt`, `frm_rpt_egreso` | `reports/templates/recibo_egreso.jrxml` (JR 7.1.1 + OpenPDF 3.x + Liberation Sans/Narrow) + `ReciboEgresoPdfService` + `GET /egresos/{numero}/pdf` | `TC-PDF-01..04` *(técnico)* / `TC-PDF-05` *(`PD-03` en `E8`)* | `aprobado (técnico; PD-03 en E8)` | `DEC-IMPL-18`, `report-mapping.md`, `module-reporting.md`, `regression-matrix.md`, `E5.1` (`84f995f`) + `E5.2` (`acd42a7`) + `E5.3`: `345/345` OK en Tomcat `11.0.27` + PG `16.3`, `187` deps `0` AGPL, dictamen QA **`GO`** (`security-findings.md` §20; pendiente commit `E5.3` y merge a `main`) |
| **TRZ-W1-06** | `frontend` | `frm_esc`, `frm_controlacceso`, `frm_cajamenor` | React 19 + Vite + TS + Bootstrap 5, Login/Change-Password, menú por rol, listado, registro, detalle inmutable, anulación Admin, visor PDF | `TC-UI-01..05`, `TC-SEC-04/05` | `analizado` | `implementation-plan.md`, `test-plan.md` |
