# Registro Independiente de Hallazgos de Seguridad y QA — JafethSoft Web

**Responsable independiente:** Especialista de QA y Seguridad (`qa-security`)  
**Última actualización:** 2026-12-09  
**Etapa actual:** Ola 1 (Piloto) — **Etapa `E4` / Gate `E4 → E5/E7` (`E4.4`) — Dictamen Independiente `GO — ETAPA E4 APROBADA PARA CIERRE FORMAL`** (`feat/wave1-e4-backend-treasury`, `E4.1` `9978342`, `E4.2` `525e9ae`, `E4.3` `6023c93` + auditoría consolidada `E4.4` verificada `GO` en **§17** con `322/322` OK en Tomcat `11.0.27` + PostgreSQL `16.3` y `187` deps `0` AGPL; `main` intacta en `37fedb6`, pendiente commit documental `E4.4` y `merge --no-ff` a `main`) *(secciones históricas de `E1`, `E2.1`–`E2.4`, `E3.1`–`E3.4` y `E4.1`–`E4.3` preservadas intactas en §1–§16)*
**Ramas auditadas:** `feat/wave1-e1-db-env` (`E1`), `feat/wave1-e2-backend-shared` (`E2.1`–`E2.4`), `feat/wave1-e3-backend-auth` (`E3.1`–`E3.4`), `feat/wave1-e4-backend-treasury` (`E4.1`, `E4.2`, `E4.3`, `E4.4`)
**Referencias vinculantes:**
- [test-plan.md](test-plan.md) (`TC-DB-01..06`, `TC-CON-01..04`, `TC-MON-01..03`, `TC-NTW-01..04`, `TC-AUTH-01..05`, `TC-RBAC-01..04`, `TC-IMM-01..05`, `TC-SEC-01..08`, §5 Criterios de Bloqueo) y [regression-matrix.md](regression-matrix.md)
- [postgresql-target-model.md](../architecture/postgresql-target-model.md)
- [decisions.md](../architecture/decisions.md) (`ADR-001` a `ADR-011`) y [decisions-log.md](../implementation/decisions-log.md) (`DEC-IMPL-01` a `DEC-IMPL-17`)
- [module-auth.md](../implementation/module-auth.md), [module-treasury.md](../implementation/module-treasury.md) y [wave1-openapi-contract.md](../implementation/wave1-openapi-contract.md)
- [local-setup.md](../operations/local-setup.md)

---

## 1. Resumen Ejecutivo y Dictamen de Cierre — Etapa `E1`

| Indicador | Resultado Verificado (`2026-12-02`) |
|---|---|
| **Auditoría estática de artefactos `E1.1` y `E1.2`** | **APROBADA (5/5 artefactos inspeccionados línea por línea)** |
| **Ejecución real de `V1` y `V2` en PostgreSQL `16.3` (`jafethsoft_test`)** | **EXITOSA (0 errores)** con usuario `jafethsoft_test_user` |
| **Ejecución real de `database/tests/e1_verify_tc_db.sql` (`TC-DB-01..06`)** | **APROBADA AL 100 % (6/6 casos en verde)** sobre `jafethsoft_test`, con salvaguarda de BD confirmada y `ROLLBACK` limpio verificado |
| **Hallazgos Críticos (Bloqueantes absolutos)** | **0** |
| **Hallazgos Altos (Bloqueantes)** | **0** |
| **Hallazgos Medios** | **1 detectado → 1 remediado en `E1.3`** (`SEC-E1-01`; refuerzo adicional en `AdminBootstrapRunner` rastreado para `E3`) |
| **Hallazgos Bajos / Seguimiento** | **4 detectados → 1 remediado en `E1.3`** (`SEC-E1-02`); **3 en seguimiento documentado** (`SEC-E1-03` en `E8`, `QA-E1-04` mitigado documentalmente, `QA-E1-05` seguimiento en `E2`) |
| **Estado de `jafethsoft_dev` y `legacy-vbnet/`** | **`jafethsoft_dev` sin modificar**; `legacy-vbnet/` y `jafeth.mdb` intactos (SHA-256 verificado) |
| **Dictamen Formal de Gate `E1` → `E2`** | **`GO — ETAPA E1 APROBADA Y CERRADA`** *(con seguimiento trazado de la mitad YAML de `TC-DB-06` y corrida Flyway 11 en `E2`, ítem `QA-E1-05`)* |

> **Nota de trazabilidad QA:** El cierre de `E1` certifica al 100 % el entorno local, el esquema PostgreSQL `16.3` (`V1` y `V2`), todas las restricciones `PK`/`FK`/`UNIQUE`/`CHECK`, los 5 índices operativos de `caja_menor`, el trigger de inmutabilidad y la ausencia de secretos y DDL destructivo. La validación de la propiedad `spring.flyway.clean-disabled: true` en `application*.yml` y la corrida de idempotencia mediante el motor Flyway 11 se verificarán automáticamente al inicializar `backend/` en `E2` (`QA-E1-05`).

---

## 2. Alcance Auditado en `E1.3`

| Artefacto | Revisión Estática | Secretos / PII | DDL Destructivo | Alineación Modelo / ADRs |
|---|---|---|---|---|
| [docker-compose.yml](../../docker-compose.yml) | Completada | 0 secretos | Ninguno | Conforme (`127.0.0.1`, `America/Bogota`, `UTF8`, `:?`) |
| [.env.example](../../.env.example) | Completada | 0 secretos reales | N/A | Endurecido tras `SEC-E1-01` (secretos vacíos para *fail-fast*) + nota `QA-E1-04` |
| [local-setup.md](../operations/local-setup.md) | Completada | 0 secretos reales | Ninguno | Endurecido tras `SEC-E1-02` (`\password` interactivo) + nota CI `QA-E1-05` |
| [V1__init_security_and_company.sql](../../database/migrations/V1__init_security_and_company.sql) | Completada + **Ejecutada en PG 16.3** | 0 usuarios/claves/PII | Ninguno | 100 % alineado y probado en `jafethsoft_test` |
| [V2__create_caja_menor.sql](../../database/migrations/V2__create_caja_menor.sql) | Completada + **Ejecutada en PG 16.3** | 0 secretos/PII | Ninguno | 100 % alineado y probado en `jafethsoft_test` (seguimiento `SEC-E1-03` en `E8`) |

---

## 3. Bitácora de Hallazgos de Seguridad y Calidad (`E1`)

### `SEC-E1-01` — Placeholders `CHANGE_ME_*` no vacíos neutralizaban guardas *fail-fast* de secretos
- **Severidad:** **Media**
- **Categoría OWASP / ASVS:** Gestión de Secretos / Configuración Segura (ASVS §14.1, §2.1)
- **Artefactos afectados:** `.env.example`, `docker-compose.yml` y futuro `AdminBootstrapRunner` (`E3`).
- **Remediación aplicada en `E1.3`:** Se vaciaron las 3 variables de secreto en `.env.example` (`DB_PASSWORD=`, `TEST_DB_PASSWORD=`, `APP_BOOTSTRAP_ADMIN_PASSWORD=`), activando *fail-fast* real si no se configuran localmente. En `E3` (`AdminBootstrapRunner`) se reforzará además el rechazo de valores vacíos o que contengan `CHANGE_ME`.
- **Estado:** **Cerrado definitivamente en `E3.1`** *(plantilla endurecida en `E1.3` + validación fail-fast verificada en `AdminBootstrapService`, ver §10.2)*.

### `SEC-E1-02` — Creación de roles PostgreSQL con `PASSWORD '...'` en sesión interactiva `psql`
- **Severidad:** **Baja**
- **Categoría OWASP / ASVS:** Protección de Secretos en Logs e Historial Local (ASVS §7.1)
- **Artefacto afectado:** `documentation/operations/local-setup.md` (§3.2).
- **Remediación aplicada en `E1.3`:** Actualizada la sección §3.2 de `local-setup.md` para crear roles sin contraseña en DDL y asignar credenciales mediante `\password jafethsoft_dev_user` y `\password jafethsoft_test_user`.
- **Estado:** **Remediado en `E1.3`**.

### `SEC-E1-03` — Formalizar segregación de rol runtime sin `DELETE` en producción sobre `caja_menor`
- **Severidad:** **Baja** *(Seguimiento diferido a producción / `E8`)*
- **Artefacto afectado:** `database/migrations/V2__create_caja_menor.sql`.
- **Descripción:** `V2` omite justificadamente trigger `BEFORE DELETE` para permitir limpieza determinista en `jafethsoft_test`. Antes de producción (`E8`), documentar separación entre rol propietario de Flyway y rol runtime de la aplicación (`SELECT, INSERT, UPDATE` únicamente, sin `DELETE`/`TRUNCATE` sobre tablas contables inmutables).
- **Estado:** **Abierto — Seguimiento en `E8`**.

### `QA-E1-04` — Colisión potencial de `TEST_DB_PORT=5432` al usar Docker Compose con `--profile test`
- **Severidad:** **Baja**
- **Artefactos afectados:** `.env.example` y `docker-compose.yml`.
- **Descripción:** `.env.example` fija `TEST_DB_PORT=5432` para PostgreSQL `16.3` nativo; al usar Docker Compose `--profile test`, debe cambiarse a `5433` (advertencia explícita ya incluida en `.env.example` y `local-setup.md` §5).
- **Estado:** **Mitigado documentalmente en `E1`** *(sin impacto en entorno local nativo)*.

### `QA-E1-05` — Mitad YAML de `TC-DB-06` (`clean-disabled`) y fijación de tag Docker en CI
- **Severidad:** **Baja** *(Seguimiento en `E2` y `E8`)*
- **Descripción:**
  1. La verificación de `spring.flyway.clean-disabled: true` en `application.yml`, `application-dev.yml` y `application-prod.yml`, así como la corrida e idempotencia de Flyway 11 (`flyway_schema_history`), corresponden a `E2` cuando se inicialice `backend/`.
  2. `docker-compose.yml` utiliza `postgres:16-alpine` para portabilidad local; en `local-setup.md` §5 se documenta la recomendación de fijar `postgres:16.3-alpine` o digest en pipelines CI.
- **Estado:** **Cerrado en alcance `E2`** *(ver §6.2 y §9.2: `clean-disabled: true` literal + Flyway `12.4.0` verificados; sub-ítem CI Docker tag/digest conservado en seguimiento para `E8`)*.

---

## 4. Evidencia de Ejecución Real — Casos `TC-DB-01` a `TC-DB-06` (`E1`)

- **Fecha de ejecución:** `2026-12-02`
- **Motor y entorno:** PostgreSQL `16.3` local (`localhost:5432`)
- **Base de datos y usuario:** `jafethsoft_test` / `jafethsoft_test_user` *(salvaguarda `current_database() = 'jafethsoft_test'` verificada; `jafethsoft_dev` no fue tocada)*
- **Scripts ejecutados:** `V1__init_security_and_company.sql` (0 errores), `V2__create_caja_menor.sql` (0 errores) y `database/tests/e1_verify_tc_db.sql` (100 % superado, finalizado con `ROLLBACK` y verificación post-rollback de 0 filas residuales en `usuarios` y `caja_menor`).

| Caso | Trazabilidad | Alcance Verificado en `jafethsoft_test` | Estado | Evidencia |
|---|---|---|---|---|
| `TC-DB-01` | `ADR-002`, `TRZ-W1-01..03` | 5 tablas, `UTF8`, `America/Bogota`, `convalidated = TRUE`, 3 perfiles (`01`/`02`/`03`), 1 empresa sin PII, 4 consecutivos temporales, 0 usuarios, 0 egresos | **APROBADO** | Ejecución real `V1` + `V2` + `e1_verify_tc_db.sql` en `jafethsoft_test` (`2026-12-02`) |
| `TC-DB-02` | `ADR-008`, `CMP-16` | Rechazo `23514` (`valor = 999.99`, `0`, `-500`, `numero = 0`, `password_hash` espacios); aceptación exacta `1000.00` y `1500.50` | **APROBADO** | `e1_verify_tc_db.sql` (`BEGIN ... ROLLBACK`) |
| `TC-DB-03` | `ADR-007` | Rechazo `23505` en `caja_menor.numero`, `usuarios.codigo` y singleton `configuracion_empresa` (`TRUE` → `23505`, `FALSE` → `23514`) | **APROBADO** | `e1_verify_tc_db.sql` (`BEGIN ... ROLLBACK`) |
| `TC-DB-04` | `ADR-003`, `CMP-07` | Estado inválido, `ANULADO` sin auditoría/motivo vacío, `ACTIVO` con motivo, `anulado_en < created_at`, trigger inmutabilidad 9 campos originales, transición `ACTIVO → ANULADO` y bloqueo `ANULADO → ACTIVO` / re-anulación (`23514`) | **APROBADO** | `e1_verify_tc_db.sql` (`BEGIN ... ROLLBACK`) |
| `TC-DB-05` | `ADR-002`, `ADR-003` | `DELETE` bloqueado (`23503`) en `usuarios` (`created_by`, `anulado_por`) y `perfiles`; `pg_constraint` confirma `0` `CASCADE` y `6/6` `RESTRICT` | **APROBADO** | `e1_verify_tc_db.sql` (`BEGIN ... ROLLBACK`) |
| `TC-DB-06` | `ADR-008`, `CMP-11` | `NUMERIC(14,2)`, 11 `TIMESTAMPTZ`, 4 `BIGINT IDENTITY`, 5 índices operativos de `caja_menor` (incl. parcial + `INCLUDE (valor)`), trigger activo | **APROBADO (alcance PostgreSQL)** *(parte YAML `clean-disabled` en `E2` — `QA-E1-05`)* | `e1_verify_tc_db.sql` |

---

## 5. Dictamen Final de Salida — Gate `E1`

- **Dictamen:** **`GO — ETAPA E1 APROBADA Y CERRADA`**.
- **Condiciones previas operativas para iniciar `E2` (cuando el propietario lo autorice):**
  1. Confirmar `JAVA_HOME` apuntando a `C:\Program Files\Java\jdk-21` (`mvn.cmd -v` ejecutando sobre Java 21 con UTF-8, según `local-setup.md` §2.1).
  2. Verificar en `E2` la ejecución limpia e idempotente de Flyway 11 sobre `jafethsoft_test` y la configuración `spring.flyway.clean-disabled: true` en `application.yml`, `application-dev.yml` y `application-prod.yml` (`QA-E1-05`).

---

## 6. Auditoría Independiente — Subtarea `E2.1` (Bootstrap Maven, Estructura Modular y Compatibilidad de Stack)

**Fecha de auditoría independiente:** `2026-12-02`  
**Rama auditada:** `feat/wave1-e2-backend-shared`  
**Alcance:** Bootstrap de `backend/` (Maven Wrapper sin binarios, `pom.xml`, fuente única Flyway, perfiles YAML, guarda `SafeTestFlywayCleanGuard`, manejo de errores RFC 9457, `CorrelationIdFilter`, límites modulares ArchUnit, auditoría de licencias `TC-SEC-08` y pruebas de compatibilidad/integración en `jafethsoft_test`).

### 6.1 Resumen Ejecutivo y Tabla de Alcance Auditado (`E2.1`)

| Dimensión / Artefacto Auditado | Criterio Verificado (`ADR-001`, `ADR-008`, `ADR-011`, `test-plan.md`) | Resultado Independiente | Evidencia Verificada |
|---|---|---|---|
| **Build y Maven Wrapper** ([pom.xml](../../backend/pom.xml), [maven-wrapper.properties](../../backend/.mvn/wrapper/maven-wrapper.properties)) | Java `21`, UTF-8, `Spring Boot 4.1.3`, `springdoc-openapi 3.0.3`, `jasperreports 7.1.1` + `jasperreports-openpdf 7.1.1` + `jasperreports-jdt 7.1.1`, `archunit-junit5 1.5.1`, `pdfbox 3.0.8`; `distributionType=only-script` (Maven `3.9.9`), **0 `.jar`** en `backend/.mvn/` | **APROBADO** | Inspección directa de `pom.xml`, `maven-wrapper.properties` y escaneo de `backend/.mvn/` (`0` `.jar`) |
| **Fuente única Flyway (`DEC-GATE-04: Opción A`)** | Mapeo `<resources>` desde `../database/migrations` hacia `classpath:db/migration`; **0 `.sql`** en `backend/src/main/resources/` | **APROBADO** | `0` `.sql` en `backend/src/main/resources/`; `backend/target/classes/db/migration/` contiene exactamente `V1` (11.302 B) y `V2` (5.991 B) |
| **Licencias y Árbol de Dependencias (`TC-SEC-08`)** | **0 AGPL**, **0 iText / lowagie**; coexistencia Jackson 3 (`tools.jackson.* 3.1.8`) + Jackson 2 (`com.fasterxml.jackson.* 2.21.8`); Flyway `12.4.0` + PostgreSQL JDBC `42.7.14`; OpenPDF `3.0.5.jaspersoft.1` | **APROBADO** | `backend/target/license-audit/THIRD-PARTY.txt` (176 deps) + `mvn dependency:tree` (177 deps totales) + verificación directa en `~/.m2` del POM padre y `META-INF/LICENSES.md` de `com.github.librepdf:openpdf:3.0.5.jaspersoft.1` (**SPDX `MPL-2.0 OR LGPL-2.1+`**) |
| **Configuración YAML y Secretos (`QA-E1-05` / `TC-DB-06`)** | `spring.flyway.clean-disabled: true` literal (NO parametrizado) en `application.yml`, `application-dev.yml`, `application-prod.yml`; `0` secretos/contraseñas hardcodeadas; Actuator `health` con `show-details: never`; `springdoc` literal `false` en `prod`; `open-in-view: false`, `ddl-auto: validate`, `America/Bogota` | **APROBADO** | Inspección línea por línea de los 4 YAMLs + escaneo regex en `backend/src/` + 20 tests en `FlywaySecurityConfigTest` |
| **Guarda de Seguridad Flyway (`SafeTestFlywayCleanGuard`, `TestFlywayMigrationConfig`)** | `clean()` solo habilitable/ejecutable con `@Profile("test")` + `spring.flyway.clean-disabled=false` + `SELECT current_database() = 'jafethsoft_test'` (terminado en `_test`), validación *fail-fast* en `afterPropertiesSet()` | **APROBADO** *(1 mejora Baja `SEC-E2-01`)* | Revisión de código + `FlywaySecurityConfigTest` (`20/20`) + ejecución real en `ApplicationContextAndFlywayIT` |
| **Errores RFC 9457 y Anti-Log-Injection (`TS-SHR-06`, `TC-SEC-07`)** | `GlobalExceptionHandler`, `CorrelationIdFilter`, `ProblemErrorItem`, excepciones de dominio; `500` sin stack trace/clases/SQL; `X-Correlation-Id` con allowlist `[^a-zA-Z0-9._-]` (max 64, neutraliza CRLF/control, limpia MDC en `finally`); `timestamp` `-05:00` (`America/Bogota`) | **APROBADO** *(1 mejora Baja `SEC-E2-02`)* | Revisión de código + `GlobalExceptionHandlerTest` (`11/11` `@WebMvcTest`) |
| **Fronteras Modulares y Control de Alcance (`TC-NTW-04`)** | `ModularArchitectureTest` (`5/5` reglas ArchUnit); `auth/`, `treasury/`, `reporting/` solo con `package-info.java`; sin Spring Security, sin `ConsecutiveService`/`MoneyFormatter`/`NumberToWordsService`, sin `.jrxml` | **APROBADO** | Inventario completo `backend/src/` + `ModularArchitectureTest` (`5/5`) + `git status` acotado a `backend/` |
| **Evidencia Real `mvn clean verify` e Integridad del Legado** | Surefire `38/38` + Failsafe `2/2` contra PostgreSQL `16.3` (`jafethsoft_test`), `0` errores; `legacy-vbnet/jafeth.mdb` intacto | **APROBADO** | Log real `mvn clean verify` (`BUILD SUCCESS`, `26.973 s`, Java `21.0.6`); SHA-256 `legacy-vbnet/jafeth.mdb` = `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B` y `git status -- legacy-vbnet` limpio |

### 6.2 Cierre Verificado de `QA-E1-05` (Alcance `E2.1`)

- **Estado actualizado de `QA-E1-05`:** **CERRADO en su alcance de `E2` (mitad YAML de `TC-DB-06` + corrida e idempotencia Flyway)** *(el sub-ítem documental de fijar el tag/digest Docker `postgres:16.3-alpine` en pipelines CI permanece trazado para `E8`, sin impacto en backend local)*.
- **Evidencia verificada de cierre:**
  1. `spring.flyway.clean-disabled: true` está fijado **literalmente** (sin `${...}`) en `application.yml` (línea 17), `application-dev.yml` (línea 7) y `application-prod.yml` (línea 7), y validado automáticamente en cada build por `FlywaySecurityConfigTest.nonTestYamlConfigsMustHardcodeCleanDisabledTrueWithoutEnvParam`.
  2. El motor **Flyway `12.4.0`** (gestionado por el BOM de Spring Boot `4.1.3`, evolución del requisito original "Flyway 11" de `E1`) ejecutó en `ApplicationContextAndFlywayIT` contra PostgreSQL `16.3` (`jafethsoft_test`): `clean` protegido por `SafeTestFlywayCleanGuard` → `migrate` inicial (`V1` + `V2`, `2` migraciones) → segundo `migrate` idempotente (`0` migraciones ejecutadas, `Schema "public" is up to date`) → `flyway.validate()` sin errores, verificando `flyway_schema_history` (`1`, `2`), las 5 tablas y las semillas exactas (`perfiles=3`, `control_consecutivos=4`, `configuracion_empresa=1`, `usuarios=0`, `caja_menor=0`).

### 6.3 Auditoría de Licencias y Compatibilidad de Stack (`TC-SEC-08`)

- **Total de dependencias auditadas:** `177` artefactos únicos en `mvn dependency:tree` (`176` reportados en `backend/target/license-audit/THIRD-PARTY.txt` + `com.github.librepdf:openpdf:3.0.5.jaspersoft.1`, verificado independientemente en el repositorio Maven local mediante `openpdf-parent-3.0.5.jaspersoft.1.pom` y `META-INF/LICENSES.md` dentro del JAR).
- **Verificación anti-AGPL / anti-iText:** **0 dependencias AGPL**, **0 dependencias `itext` / `lowagie`**.
  - `com.github.librepdf:openpdf:3.0.5.jaspersoft.1`: licencia dual **`MPL-2.0 OR LGPL-2.1+`** (SPDX).
  - `net.sf.jasperreports:jasperreports*` (`7.1.1`): LGPL.
  - `jakarta.annotation-api:3.0.0` y `jakarta.transaction-api:2.0.1`: dual `EPL-2.0 / GPL2 w/ CPE` (estándar Jakarta EE).
  - Resto del grafo: Apache-2.0, MIT, BSD-2/3-Clause, EPL-2.0, EDL-1.0, LGPL-2.1.
- **Verificación de coexistencia Jackson 3 + Jackson 2 (`ADR-011`):**
  - Jackson 3 (`tools.jackson.core:jackson-core:3.1.8`, `jackson-databind:3.1.8`) activo en Spring Boot `4.1.3` y Flyway `12.4.0`.
  - Jackson 2 (`com.fasterxml.jackson.core:jackson-core:2.21.8`, `jackson-databind:2.21.8`, `jackson-annotations:2.21`, `jackson-dataformat-xml:2.21.8`, `jackson-dataformat-yaml:2.21.8`, `jackson-datatype-jsr310:2.21.8`) activo en JasperReports `7.1.1` y `swagger-core-jakarta:2.2.47`.
  - `StackCompatibilitySmokeTest` (`2/2`) confirmó serialización/deserialización `OffsetDateTime` `-05:00` + `BigDecimal` con Jackson 3 y compilación/llenado/exportación PDF (`%PDF-`) con JasperReports `7.1.1` + OpenPDF 3.x + extracción de texto con PDFBox `3.0.8` en la misma JVM sin conflictos.

### 6.4 Bitácora de Hallazgos de Seguridad y Calidad (`E2.1`)

- **Hallazgos Críticos (Bloqueantes absolutos):** **0**
- **Hallazgos Altos (Bloqueantes):** **0**
- **Hallazgos Medios:** **0**
- **Hallazgos Bajos (Defensa en profundidad / No bloqueantes):** **2** (`SEC-E2-01`, `SEC-E2-02`)

#### `SEC-E2-01` — Validar también el `DataSource` efectivo de `Flyway` en `SafeTestFlywayCleanGuard.cleanAndMigrateTestDatabase`
- **Severidad:** **Baja** *(Defensa en profundidad — no bloqueante)*
- **Categoría OWASP / ASVS:** Configuración Segura / Integridad de Datos (ASVS §14.1)
- **Artefacto afectado:** [SafeTestFlywayCleanGuard.java](../../backend/src/main/java/com/jafethsoft/shared/infrastructure/flyway/SafeTestFlywayCleanGuard.java#L102-L107)
- **Descripción reproducible:**
  1. `cleanAndMigrateTestDatabase(Flyway flyway)` invoca `assertCleanAllowed(this.dataSource, environment)` validando el `DataSource` principal de Spring antes de ejecutar `flyway.clean()`.
  2. Actualmente ningún YAML declara `spring.flyway.url`, por lo que `flyway` reutiliza `this.dataSource` y la guarda es efectiva. Sin embargo, si en el futuro se configurara `spring.flyway.url` apuntando a una base distinta bajo el perfil `test`, `this.dataSource` devolvería `jafethsoft_test` mientras `flyway.getConfiguration().getDataSource()` apuntaría a la URL secundaria.
- **Recomendación:** En `E2.2` o `E3`, resolver `DataSource flywayDataSource = (flyway.getConfiguration() != null && flyway.getConfiguration().getDataSource() != null) ? flyway.getConfiguration().getDataSource() : this.dataSource;` y validar `assertCleanAllowed(flywayDataSource, environment)`.
- **Estado:** **Remediado y verificado en `E2.2`** *(ver §7.2)*.

#### `SEC-E2-02` — Posible divergencia de `correlationId` entre log `ERROR` y respuesta `500` si `CorrelationIdFilter` no ejecutó
- **Severidad:** **Baja** *(Observabilidad / Trazabilidad — no bloqueante)*
- **Categoría OWASP / ASVS:** Registro y Trazabilidad de Errores (ASVS §7.2)
- **Artefacto afectado:** [GlobalExceptionHandler.java](../../backend/src/main/java/com/jafethsoft/shared/web/GlobalExceptionHandler.java#L240-L275)
- **Descripción reproducible:**
  1. En `handleGenericException`, la línea 244 llama `resolveCorrelationId(request)` para el log `ERROR` y la línea 247 invoca `buildProblem(...)`, que vuelve a llamar `resolveCorrelationId(request)` en la línea 274.
  2. En el flujo HTTP normal con `CorrelationIdFilter` activo (`@Order(HIGHEST_PRECEDENCE)`), `MDC` y el atributo de `request` ya contienen el ID y ambos valores coinciden (verificado en `GlobalExceptionHandlerTest`). Únicamente si el manejador se invocara sin el filtro (sin MDC ni atributo en `request`), cada llamada generaría un `UUID` distinto, rompiendo la correlación entre el log del servidor y el `ProblemDetail` retornado.
- **Recomendación:** Reutilizar el `correlationId` ya resuelto (pasándolo como parámetro a `buildProblem` o almacenándolo en `request` si estuvo ausente).
- **Estado:** **Remediado y verificado en `E2.2`** *(ver §7.2)*.

#### Notas Preventivas Trazadas para Etapas Posteriores (Informativas)
1. **Para `E3` (Spring Security + `GlobalExceptionHandler`):** Al añadir Spring Security y `@PreAuthorize`, garantizar que `AccessDeniedException` y `AuthenticationException` no sean capturadas por `@ExceptionHandler(Exception.class)` (que las convertiría en `500`) sino delegadas a `AccessDeniedHandler` / `AuthenticationEntryPoint` (`403` / `401` RFC 9457).
2. **Para `E4` (`ModularArchitectureTest`):** Una vez poblados `auth`, `treasury` y `reporting` con controladores reales, retirar `.allowEmptyShould(true)` de las reglas ya aplicables para evitar falsos positivos silenciosos ante refactorizaciones de paquetes.
3. **Para `E8` (Empaquetado Docker/Linux):** `com.github.librepdf:openpdf:3.0.5.jaspersoft.1` trae `com.aayushatharva.brotli4j:native-windows-x86_64:1.23.0` cuando se compila en Windows; en despliegues sobre contenedores Linux asegurar que el build del JAR final se ejecute en el SO destino (o en etapa Docker `maven:3.9-eclipse-temurin-21`) para empaquetar el binario nativo correspondiente.

### 6.5 Dictamen Formal — Subtarea `E2.1`

- **Suite verificada (`mvn clean verify`, `2026-12-02`):**
  - **Surefire:** `38/38` OK (`0` fallos, `0` errores, `0` omitidos) — `StackCompatibilitySmokeTest` (`2`), `FlywaySecurityConfigTest` (`20`), `GlobalExceptionHandlerTest` (`11`), `ModularArchitectureTest` (`5`).
  - **Failsafe:** `2/2` OK (`0` fallos, `0` errores, `0` omitidos) — `ApplicationContextAndFlywayIT` contra PostgreSQL `16.3` (`jafethsoft_test`).
- **Hallazgos bloqueantes (`Crítica` / `Alta`):** **0** (`0` Críticos, `0` Altos, `0` Medios, `2` Bajos no bloqueantes).
- **Dictamen Formal de Subtarea `E2.1`:** **`GO — SUBTAREA E2.1 APROBADA`**.
- **Siguiente paso habilitado:** Continuar con la Subtarea **`E2.2`** (`MoneyFormatter`, `NumberToWordsService`, `ConsecutiveService` con concurrencia `>= 20` hilos y pruebas de rollback sin huecos en `jafethsoft_test`) antes del cierre completo del Gate `E2` → `E3`.

---

## 7. Auditoría Independiente — Subtarea `E2.2` (Servicios Transversales `shared`, Remediaciones `SEC-E2-01`/`SEC-E2-02` y Documentación `module-shared.md`)

**Fecha de auditoría independiente:** `2026-12-02`  
**Rama auditada:** `feat/wave1-e2-backend-shared`  
**Alcance:** Servicios transversales de `com.jafethsoft.shared` (`ConsecutiveService` + dominio + adaptador `JdbcConsecutiveControlRepository`, `MoneyFormatter`, `NumberToWordsService`), cierre de hallazgos `SEC-E2-01` y `SEC-E2-02`, suites unitarias asociadas, documentación técnica `documentation/implementation/module-shared.md` y verificación real de `mvn clean verify` e integridad de alcance.

### 7.1 Resumen Ejecutivo y Tabla de Alcance Auditado (`E2.2`)

| Dimensión / Artefacto Auditado | Criterio Verificado (`ADR-001`, `ADR-007`, `ADR-008`, `CMP-04`, `CMP-11`, `CMP-18`, `test-plan.md`) | Resultado Independiente | Evidencia Verificada |
|---|---|---|---|
| **Consecutivos Atómicos (`TC-CON-01`, `ADR-007`, `CMP-04`)** — [TipoDocumento.java](../../backend/src/main/java/com/jafethsoft/shared/domain/TipoDocumento.java), [ConsecutivoEstado.java](../../backend/src/main/java/com/jafethsoft/shared/domain/ConsecutivoEstado.java), [ConsecutivoProvisional.java](../../backend/src/main/java/com/jafethsoft/shared/domain/ConsecutivoProvisional.java), [ConsecutivoAsignado.java](../../backend/src/main/java/com/jafethsoft/shared/domain/ConsecutivoAsignado.java), [ConsecutiveControlPort.java](../../backend/src/main/java/com/jafethsoft/shared/domain/ConsecutiveControlPort.java), [ConsecutiveService.java](../../backend/src/main/java/com/jafethsoft/shared/application/ConsecutiveService.java), [JdbcConsecutiveControlRepository.java](../../backend/src/main/java/com/jafethsoft/shared/infrastructure/persistence/JdbcConsecutiveControlRepository.java) | 4 tipos exactos de `V1` (`CAJA_MENOR`, `FACTURA`, `CLIENTE`, `INGRESO`); `shared.domain` 100 % puro (0 imports Spring/JDBC/JPA); 100 % SQL parametrizado con `JdbcClient` (0 concatenación); `SET LOCAL lock_timeout = '5s'`; `SELECT ... FOR UPDATE`; `Math.addExact` contra *overflow*; `@Transactional(readOnly = true)` en provisional y `@Transactional(propagation = Propagation.MANDATORY)` en definitivo; `Clock` en `America/Bogota` (`TimeConfig`); manejo controlado de `null` (`ValidationDomainException`) y no encontrado (`ResourceNotFoundException`) | **APROBADO** | Inspección línea por línea + escaneo de imports en `shared.domain` + `ConsecutiveServiceTest` (`9/9`) + `ModularArchitectureTest` (`5/5`) |
| **Moneda y Redondeo (`TC-MON-01`, `ADR-008`, `CMP-11`)** — [MoneyFormatter.java](../../backend/src/main/java/com/jafethsoft/shared/application/MoneyFormatter.java) | `RoundingMode.HALF_UP` (descartando `HALF_EVEN`: `1002.50 -> 1003`, `1500.50 -> 1501`, `1501.50 -> 1502`); inmutabilidad estricta de `BigDecimal` original; *stateless* y *thread-safe* (sin `DecimalFormat` compartido); manejo correcto de `-0.49 -> $ 0` (sin `"-0"`), negativos (`-$ 1.501`), `null`, montos grandes (`999.999.999.999`) y control de *overflow* de `longValueExact()` | **APROBADO** *(1 mejora Baja `QA-E2-03`)* | Inspección línea por línea + `MoneyFormatterTest` (`24/24`) |
| **Número a Letras (`TC-NTW-01..03`, `CMP-18`, `ADR-008`)** — [NumberToWordsService.java](../../backend/src/main/java/com/jafethsoft/shared/application/NumberToWordsService.java) | Coherencia 1:1 con `MoneyFormatter` (`HALF_UP`); 100 % errores legados de `simbolos()` corregidos (`DOSCIENTOS`, `TRESCIENTOS`, `SEISCIENTOS`, `VEINTIÚN`/`VEINTIDÓS`/`VEINTITRÉS`/`VEINTISÉIS`, `DIECISÉIS`, `TREINTA`, `ONCE MIL`, `CIENTO UN`, `MIL`); gramática RAE en millones/miles de millones/apócopes (`UN PESO M/L`, `VEINTIÚN MIL`, `UN MILLÓN DE PESOS M/L`, `MIL MILLONES DE PESOS M/L`); casos borde (`0`, `1`, `1500.50`, `1500.49`, `-0.01`, `-10`, `null`, `999_999_999_999`, *overflow* `1_000_000_000_000` y `999_999_999_999.50`); sufijo configurable (`PD-05`); 0 espacios dobles | **APROBADO** *(1 mejora Baja `QA-E2-04`)* | Inspección línea por línea + `NumberToWordsServiceTest` (`56/56`) |
| **Remediación `SEC-E2-01` (Guarda Flyway)** — [SafeTestFlywayCleanGuard.java](../../backend/src/main/java/com/jafethsoft/shared/infrastructure/flyway/SafeTestFlywayCleanGuard.java), [FlywaySecurityConfigTest.java](../../backend/src/test/java/com/jafethsoft/shared/infrastructure/flyway/FlywaySecurityConfigTest.java) | Valida tanto `this.dataSource` como `flyway.getConfiguration().getDataSource()` antes de invocar `flyway.clean()`, bloqueando con `IllegalStateException` y sin llamar a `clean()`/`migrate()` si el `DataSource` efectivo de Flyway apunta fuera de `jafethsoft_test` | **APROBADO (CERRADO)** | `git diff` + revisión directa + `FlywaySecurityConfigTest` (`22/22`, +2 tests dedicados) |
| **Remediación `SEC-E2-02` (Trazabilidad `correlationId`)** — [GlobalExceptionHandler.java](../../backend/src/main/java/com/jafethsoft/shared/web/GlobalExceptionHandler.java), [GlobalExceptionHandlerTest.java](../../backend/src/test/java/com/jafethsoft/shared/web/GlobalExceptionHandlerTest.java) | Un único `correlationId` resuelto en `handleGenericException`, reutilizado entre `log.error(...)`, atributo de `request` y `ProblemDetail` aun cuando `CorrelationIdFilter` no haya ejecutado | **APROBADO (CERRADO)** | `git diff` + revisión directa + `GlobalExceptionHandlerTest` (`12/12`, +1 test con Logback `ListAppender`) |
| **Documentación Técnica** — [module-shared.md](../implementation/module-shared.md) | Contratos, fronteras ArchUnit, equivalencias VB.NET, remediaciones `SEC-E2-01`/`SEC-E2-02` y frontera explícita entre `E2.2` y `E2.3` fieles al código implementado | **APROBADO** | Inspección integral línea por línea |
| **Evidencia `mvn clean verify`, Alcance y Secretos** | `130/130` Surefire + `2/2` Failsafe (`132/132` OK, `BUILD SUCCESS` en `23.460 s`); `backend/pom.xml`, `database/` y `legacy-vbnet/` intactos; SHA-256 `jafeth.mdb` intacto; `0` secretos | **APROBADO** | Log real de `mvn clean verify` (`2026-12-02T11:06:54-05:00`) + `git status --short` + `Get-FileHash` (`3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`) + escaneo regex en `backend/src/` y `module-shared.md` |

### 7.2 Evidencia de Cierre Verificado de `SEC-E2-01` y `SEC-E2-02`

1. **`SEC-E2-01` — CERRADO Y VERIFICADO EN `E2.2`:**
   - **Código auditado:** [SafeTestFlywayCleanGuard.java](../../backend/src/main/java/com/jafethsoft/shared/infrastructure/flyway/SafeTestFlywayCleanGuard.java#L105-L119). Tras validar `assertCleanAllowed(dataSource, environment)`, extrae `Configuration flywayConfiguration = flyway.getConfiguration()` y, si `flywayConfiguration.getDataSource()` es no nulo y distinto (`!= dataSource`), exige `assertCleanAllowed(flywayDataSource, environment)` antes de ejecutar `flyway.clean()`.
   - **Pruebas de regresión verificadas:** [FlywaySecurityConfigTest.java](../../backend/src/test/java/com/jafethsoft/shared/infrastructure/flyway/FlywaySecurityConfigTest.java#L182-L230) (`cleanAndMigrateTestDatabaseShouldBlockWhenFlywayConfiguredDataSourceIsNotTest` y `cleanAndMigrateTestDatabaseShouldAllowWhenDistinctFlywayDataSourceAlsoTargetsTestDatabase`), confirmando rechazo con `IllegalStateException` (`jafethsoft_dev`) y `verify(flyway, never()).clean()` / `never().migrate()`.
2. **`SEC-E2-02` — CERRADO Y VERIFICADO EN `E2.2`:**
   - **Código auditado:** [GlobalExceptionHandler.java](../../backend/src/main/java/com/jafethsoft/shared/web/GlobalExceptionHandler.java#L240-L277). `handleGenericException` resuelve `String correlationId = resolveCorrelationId(request)` una única vez, lo persiste en el atributo de `request` si estaba ausente, lo registra en `log.error(...)` y lo pasa a la sobrecarga privada `buildProblem(..., correlationId)`.
   - **Prueba de regresión verificada:** [GlobalExceptionHandlerTest.java](../../backend/src/test/java/com/jafethsoft/shared/web/GlobalExceptionHandlerTest.java#L264-L310) (`shouldReuseSingleResolvedCorrelationIdBetweenErrorLogAndProblemDetailWhenFilterDidNotRun`), limpiando `MDC`, invocando el manejador sin filtro y comprobando con `ListAppender<ILoggingEvent>` que el `correlationId` del log `ERROR`, el atributo de `request` y `ProblemDetail` son idénticos.

### 7.3 Bitácora de Hallazgos de Seguridad y Calidad (`E2.2`)

- **Hallazgos Críticos (Bloqueantes absolutos):** **0**
- **Hallazgos Altos (Bloqueantes):** **0**
- **Hallazgos Medios:** **0**
- **Hallazgos Bajos (Mejoras no bloqueantes):** **2** (`QA-E2-03`, `QA-E2-04`)

#### `QA-E2-03` — `new DecimalFormatSymbols()` en `MoneyFormatter` hereda el sistema numérico del `Locale` por defecto de la JVM
- **Severidad:** **Baja** *(Robustez / Portabilidad de formato — no bloqueante)*
- **Categoría:** Calidad / Consistencia de Formato Monetario (`ADR-008`, `TC-MON-01`)
- **Artefacto afectado:** [MoneyFormatter.java](../../backend/src/main/java/com/jafethsoft/shared/application/MoneyFormatter.java#L89-L98)
- **Descripción reproducible:**
  1. En la línea 90, `formatearMagnitudEntera` construye `DecimalFormatSymbols symbols = new DecimalFormatSymbols();` sin pasar un `Locale` explícito, y luego fija `groupingSeparator = '.'` y `decimalSeparator = ','`.
  2. Aunque esto garantiza separadores consistentes bajo locales latinos (`es-CO`, `en-US`, `fr-FR`, probados en `MoneyFormatterTest`), el constructor sin argumentos hereda `zeroDigit` de `Locale.getDefault(Locale.Category.FORMAT)`. Si la JVM arrancara con un locale de numeración no latina (p. ej. `Locale.forLanguageTag("ar-EG-u-nu-arab")`), `formatter.format(...)` emitiría dígitos arábigo-índicos (`٤٥.٠٠٠`) en lugar de dígitos ASCII (`45.000`).
- **Recomendación:** Instanciar `DecimalFormatSymbols.getInstance(Locale.ROOT)` (o `new DecimalFormatSymbols(Locale.ROOT)`) para garantizar dígitos latinos `'0'-'9'` y total independencia real del `Locale` del SO/JVM.
- **Estado:** **Remediado y verificado en `E2.3`** *(ver §8.2)*.

#### `QA-E2-04` — Reglas gramaticales de singular (`1`) y preposición `"DE"` en múltiplos de millón solo aplican al sufijo por defecto `"PESOS M/L"`
- **Severidad:** **Baja** *(Caso borde de extensibilidad `PD-05` — no bloqueante)*
- **Categoría:** Calidad / Reglas Lingüísticas RAE (`CMP-18`, `PD-05`)
- **Artefacto afectado:** [NumberToWordsService.java](../../backend/src/main/java/com/jafethsoft/shared/application/NumberToWordsService.java#L126-L136)
- **Descripción reproducible:**
  1. En las líneas 126–136, el ajuste singular (`montoRedondeado == 1L` → `"PESO M/L"`) y la preposición `"DE"` (`montoRedondeado % 1_000_000L == 0L` → `"DE PESOS M/L"`) solo se ejecutan cuando `DEFAULT_CURRENCY_SUFFIX.equals(sufijoNormalizado)` (`"PESOS M/L"`).
  2. Si el propietario confirmara en `PD-05` un sufijo alternativo como `"PESOS M/CTE"` o `"PESOS COLOMBIANOS"`, invocar `convertir(new BigDecimal("1000000"), "PESOS M/CTE")` retornaría `"UN MILLÓN PESOS M/CTE"` (omitiendo `"DE"`) y `convertir(new BigDecimal("1"), "PESOS M/CTE")` retornaría `"UN PESOS M/CTE"` (en plural).
- **Recomendación:** Sin impacto mientras el sufijo vigente sea `"PESOS M/L"`. Al cerrar `PD-05` (antes de `E5` / `recibo_egreso.jrxml`), si se adopta un sufijo alterno, extender la preposición `"DE"` a múltiplos exactos de millón y parametrizar forma singular/plural del sufijo.
- **Estado:** **Abierto — Seguimiento vinculado a `PD-05` (previo a `E5`)**.

### 7.4 Dictamen Formal — Subtarea `E2.2` y Pendientes Obligatorios para `E2.3`

- **Suite real verificada (`mvn clean verify`, `2026-12-02T11:06:54-05:00`, `BUILD SUCCESS` en `23.460 s`, Java `21.0.6`):**
  - **Surefire (`130/130` OK; `0` fallos, `0` errores, `0` omitidos):**
    - `StackCompatibilitySmokeTest`: `2/2`
    - `ConsecutiveServiceTest`: `9/9`
    - `MoneyFormatterTest`: `24/24`
    - `NumberToWordsServiceTest`: `56/56`
    - `FlywaySecurityConfigTest`: `22/22`
    - `GlobalExceptionHandlerTest`: `12/12`
    - `ModularArchitectureTest`: `5/5`
  - **Failsafe (`2/2` OK; `0` fallos, `0` errores, `0` omitidos):**
    - `ApplicationContextAndFlywayIT`: `2/2` contra PostgreSQL `16.3` (`jafethsoft_test`).
  - **Total verificado:** **`132/132` OK**.
- **Hallazgos bloqueantes (`Crítica` / `Alta`):** **0** (`0` Críticos, `0` Altos, `0` Medios, `2` Bajos no bloqueantes; `SEC-E2-01` y `SEC-E2-02` cerrados y verificados).
- **Integridad de alcance y legado:** `backend/pom.xml`, `database/` y `legacy-vbnet/` sin modificaciones; SHA-256 de `legacy-vbnet/jafeth.mdb` confirmado (`3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`); `0` secretos reales.
- **Dictamen Formal de Subtarea `E2.2`:** **`GO — SUBTAREA E2.2 APROBADA`**.
- **Pendiente obligatorio en Subtarea `E2.3` antes de cerrar el Gate `E2` → `E3`:**
  1. **`TC-CON-02` (Concurrencia real `>= 20` hilos en PostgreSQL `16.3` `jafethsoft_test`):** Validar con `ExecutorService` + `CountDownLatch` sobre `ConsecutiveService.obtenerSiguienteDefinitivo` que 20 transacciones simultáneas obtienen exactamente 20 consecutivos contiguos sin duplicados ni huecos bajo `SELECT ... FOR UPDATE` y `SET LOCAL lock_timeout = '5s'`, verificando además rechazo (`IllegalTransactionStateException`) al invocar `obtenerSiguienteDefinitivo` sin transacción activa (`Propagation.MANDATORY`).
  2. **`TC-CON-03` (`Rollback` sin huecos en PostgreSQL `16.3` `jafethsoft_test`):** Inducir excepción controlada después de `obtenerSiguienteDefinitivo` dentro de `@Transactional` y verificar que `control_consecutivos.ultimo_numero` no avanza y que la siguiente transacción válida recibe el número exacto sin huecos fantasma.
  3. **`TC-MON-03` (Borde de medianoche `America/Bogota` en PostgreSQL `16.3`):** Verificar con `Clock` fijado en `2026-11-27T23:30:00-05:00` (`2026-11-28T04:30:00Z` UTC) que la persistencia `TIMESTAMPTZ` y el filtrado por fecha de negocio en `America/Bogota` asignan correctamente el día `2026-11-27` (y no `2026-11-28`), junto con verificación en BD de almacenamiento `NUMERIC(14,2)` sin mutación al aplicar `MoneyFormatter` (`HALF_UP`).

---

## 8. Auditoría Independiente — Subtarea `E2.3` (Pruebas de Integración Reales en PostgreSQL `16.3` `jafethsoft_test` y Remediación `QA-E2-03`)

**Fecha de auditoría independiente:** `2026-12-03`  
**Rama auditada:** `feat/wave1-e2-backend-shared`  
**Alcance:** Remediación `QA-E2-03` en `MoneyFormatter` + prueba de regresión bajo sistema numérico no latino, conservación intacta de `NumberToWordsService` (`QA-E2-04` abierto para `E5`), suites de integración Failsafe reales contra PostgreSQL `16.3` (`jafethsoft_test`) `ConsecutiveServiceIT` y `BogotaTimeAndPrecisionIT`, actualización de `documentation/implementation/module-shared.md` y verificación de evidencia real `mvn clean verify` (`140/140`), secretos e integridad del legado.

### 8.1 Resumen Ejecutivo y Tabla de Alcance Auditado (`E2.3`)

| Dimensión / Artefacto Auditado | Criterio Verificado (`ADR-007`, `ADR-008`, `CMP-04`, `CMP-11`, `test-plan.md`) | Resultado Independiente | Evidencia Verificada |
|---|---|---|---|
| **Remediación `QA-E2-03`** — [MoneyFormatter.java](../../backend/src/main/java/com/jafethsoft/shared/application/MoneyFormatter.java#L90-L99), [MoneyFormatterTest.java](../../backend/src/test/java/com/jafethsoft/shared/application/MoneyFormatterTest.java#L124-L142) | Reemplazo de `new DecimalFormatSymbols()` por `DecimalFormatSymbols.getInstance(Locale.ROOT)` manteniendo separadores `'.'` / `','` (dígitos ASCII `'0'..'9'`, *stateless* y *thread-safe*); prueba de regresión fijando `ar-EG-u-nu-arab` con validación exacta (`"1.501"`, `"$ 1.501"`, regex ASCII) y restauración de `Locale` default y `Locale.Category.FORMAT` en `finally` | **APROBADO (CERRADO)** | `git diff` + inspección línea por línea + `MoneyFormatterTest` (`25/25`, +1 test dedicado) |
| **Conservación de `QA-E2-04` (Alcance `E5`)** — [NumberToWordsService.java](../../backend/src/main/java/com/jafethsoft/shared/application/NumberToWordsService.java) | Confirmar que `NumberToWordsService.java` no fue modificado en `E2.3`, preservando `QA-E2-04` abierto en backlog vinculado a `PD-05` para `E5` según instrucción explícita del propietario | **APROBADO** | `git status --short` y `git diff --stat` (0 cambios en `NumberToWordsService.java`); `NumberToWordsServiceTest` (`56/56`) |
| **Integración Consecutivos (`TC-CON-01`, `TC-CON-02`, `TC-CON-03`, `Propagation.MANDATORY`, bloqueo `FOR UPDATE`)** — [ConsecutiveServiceIT.java](../../backend/src/test/java/com/jafethsoft/shared/integration/ConsecutiveServiceIT.java) | Sin `@Transactional` en clase ni métodos; Hikari `maximum-pool-size=25` (`>= 20`); verificación `current_database() = 'jafethsoft_test'` + limpieza determinista `@BeforeEach`/`@AfterAll` vía `SafeTestFlywayCleanGuard`; `TC-CON-01` (3 lecturas provisionales `101` sin alterar `100` + `INGRESO` `EDA1`); `TC-CON-02` (`20` hilos simultáneos con `readyLatch`/`startLatch` + `PROPAGATION_REQUIRES_NEW`, conjunto exacto `{101..120}`, `0` duplicados/huecos, `ultimo_numero=120`, `updated_at` avanzado); `TC-CON-03` (`rollback` tras `101` deja `ultimo_numero=100` y siguiente TX recibe `101`); rechazo real `IllegalTransactionStateException` fuera de transacción (`Propagation.MANDATORY`); serialización pesimista determinista `FOR UPDATE` entre TX A (mantiene bloqueo `250 ms < 5s`) y TX B (bloqueada hasta `commit` de A, recibe `102`) | **APROBADO** | Inspección línea por línea + ejecución real Failsafe en PostgreSQL `16.3` `jafethsoft_test` (`ConsecutiveServiceIT` `5/5`, `2.890 s`) |
| **Integración Zona Horaria `America/Bogota` y Precisión `NUMERIC(14,2)` (`TC-MON-03`, `TC-MON-01`)** — [BogotaTimeAndPrecisionIT.java](../../backend/src/test/java/com/jafethsoft/shared/integration/BogotaTimeAndPrecisionIT.java) | Sin `@Transactional` en clase ni métodos; validación `current_database() = 'jafethsoft_test'` + limpieza `@BeforeEach`/`@AfterAll`; usuario sintético sin secretos reales (`{noop}` + 60×`'x'`); SQL 100 % parametrizado; `TC-MON-03`: `SHOW TIMEZONE = America/Bogota`, `Clock`/`ZoneId` en `America/Bogota`, `2026-11-27T23:30:00-05:00` == `2026-11-28T04:30:00Z`, rangos semiabiertos `[inicio, fin)` retornan `1` fila en `2026-11-27` (`23:30-05:00`) y `0` en `2026-11-28`; `TC-MON-01`: `1500.49`, `1500.50`, `1002.50`, `1501.50` persistidos y leídos con `scale == 2` exacto sin mutación tras formateo `HALF_UP` (`$ 1.500`, `$ 1.501`, `$ 1.003`, `$ 1.502`) y `letras` RAE coherentes | **APROBADO** | Inspección línea por línea + ejecución real Failsafe en PostgreSQL `16.3` `jafethsoft_test` (`BogotaTimeAndPrecisionIT` `2/2`, `2.449 s`) |
| **Documentación Técnica** — [module-shared.md](../implementation/module-shared.md) | Actualizada a `E2.1 + E2.2 + E2.3`: remediación `QA-E2-03` documentada en §2.2 y §4, y trazabilidad completa `TC-CON-01..03`, `TC-MON-01`, `TC-MON-03` en §5 coherente con el código y suites ejecutadas | **APROBADO** | Inspección línea por línea + `git diff` |
| **Evidencia Real `mvn clean verify`, Alcance, Secretos y Legado** | Surefire `131/131` + Failsafe `9/9` = **`140/140` OK** (`BUILD SUCCESS`, `45.329 s`, Java `21.0.6`, PG `16.3` `jafethsoft_test`); `0` secretos reales; `0` cambios fuera de alcance (`backend/pom.xml`, `database/`, `legacy-vbnet/` intactos); SHA-256 `legacy-vbnet/jafeth.mdb` intacto | **APROBADO** | Log real `mvn clean verify` (`2026-12-03T12:24:03-05:00`) + `git status --short` + escaneo regex de secretos + `Get-FileHash` (`3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`) |

### 8.2 Evidencia de Cierre Verificado de `QA-E2-03` y Estado de `QA-E2-04`

1. **`QA-E2-03` — CERRADO Y VERIFICADO EN `E2.3`:**
   - **Código auditado:** [MoneyFormatter.java](../../backend/src/main/java/com/jafethsoft/shared/application/MoneyFormatter.java#L90-L99) sustituye `new DecimalFormatSymbols()` por `DecimalFormatSymbols.getInstance(Locale.ROOT)` manteniendo `groupingSeparator = '.'` y `decimalSeparator = ','`, garantizando `zeroDigit = '0'` (dígitos ASCII `'0'..'9'`) independientemente del `Locale` del SO/JVM y preservando ejecución 100 % *stateless* y *thread-safe*.
   - **Prueba de regresión verificada:** [MoneyFormatterTest.java](../../backend/src/test/java/com/jafethsoft/shared/application/MoneyFormatterTest.java#L124-L142) (`shouldEmitAsciiDigitsEvenUnderNonLatinNumberingSystemLocale`) aplica temporalmente `Locale.forLanguageTag("ar-EG-u-nu-arab")`, verifica `"1.501"` / `"$ 1.501"` y patrones `[0-9.]+` / `\$ [0-9.]+`, y restaura tanto `Locale.getDefault()` como `Locale.getDefault(Locale.Category.FORMAT)` en bloque `finally`.
2. **`QA-E2-04` — CONSERVADO ABIERTO EN BACKLOG PARA `E5` (`PD-05`):**
   - Confirmado que [NumberToWordsService.java](../../backend/src/main/java/com/jafethsoft/shared/application/NumberToWordsService.java) permaneció sin cambios en `E2.3`; el hallazgo Bajo `QA-E2-04` permanece abierto en §7.3 para su eventual atención junto a `PD-05` antes de `E5`.

### 8.3 Bitácora de Hallazgos de Seguridad y Calidad (`E2.3`)

- **Hallazgos Críticos (Bloqueantes absolutos):** **0**
- **Hallazgos Altos (Bloqueantes):** **0**
- **Hallazgos Medios:** **0**
- **Hallazgos Bajos nuevos en `E2.3`:** **0** *(remediado y cerrado `QA-E2-03`; se mantiene abierto únicamente `QA-E2-04` de `E2.2` en backlog para `E5`)*

#### Nota Informativa de Trazabilidad para `E4` (Sin Hallazgo)
- Conforme a [test-plan.md](test-plan.md) §4.2–§4.3, `E2.3` cierra completamente el alcance del módulo `shared` en `TC-CON-01`, `TC-CON-02`, `TC-CON-03`, `TC-MON-01` y `TC-MON-03` contra PostgreSQL `16.3` (`jafethsoft_test`). La verificación a nivel HTTP/servicio de negocio (`EgresoService` con `Clock.fixed(...)` para `TC-MON-03`, concurrencia HTTP 20 hilos de `TC-CON-02` y flujo provisional vs. definitivo `TC-CON-04`) corresponde por diseño a la Etapa **`E4`** (`treasury`), sin impacto ni pendiente alguno para `E2`.

### 8.4 Dictamen Formal — Subtarea `E2.3`

- **Suite real verificada (`mvn clean verify`, `2026-12-03T12:24:03-05:00`, `BUILD SUCCESS` en `45.329 s`, Java `21.0.6`, Spring Boot `4.1.3`, PostgreSQL `16.3` `jafethsoft_test`):**
  - **Surefire (`131/131` OK; `0` fallos, `0` errores, `0` omitidos):**
    - `StackCompatibilitySmokeTest`: `2/2`
    - `ConsecutiveServiceTest`: `9/9`
    - `MoneyFormatterTest`: `25/25`
    - `NumberToWordsServiceTest`: `56/56`
    - `FlywaySecurityConfigTest`: `22/22`
    - `GlobalExceptionHandlerTest`: `12/12`
    - `ModularArchitectureTest`: `5/5`
  - **Failsafe (`9/9` OK; `0` fallos, `0` errores, `0` omitidos):**
    - `ApplicationContextAndFlywayIT`: `2/2`
    - `BogotaTimeAndPrecisionIT`: `2/2`
    - `ConsecutiveServiceIT`: `5/5`
  - **Total verificado:** **`140/140` OK**.
- **Hallazgos bloqueantes (`Crítica` / `Alta`):** **0** (`0` Críticos, `0` Altos, `0` Medios, `0` Bajos nuevos; `QA-E2-03` cerrado y verificado; `QA-E2-04` trazado en backlog para `E5`).
- **Integridad de alcance, secretos y legado:** Cambios estrictamente acotados a `MoneyFormatter.java`, `MoneyFormatterTest.java`, `ConsecutiveServiceIT.java`, `BogotaTimeAndPrecisionIT.java`, `documentation/implementation/module-shared.md` y `documentation/qa/security-findings.md`; `0` secretos reales; `backend/pom.xml`, `database/` y `legacy-vbnet/` intactos; SHA-256 de `legacy-vbnet/jafeth.mdb` verificado (`3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`).
- **Dictamen Formal de Subtarea `E2.3`:** **`GO — SUBTAREA E2.3 APROBADA`**.
- **Siguiente paso habilitado:** Únicamente resta el cierre formal del **Gate `E2.4`** (consolidación de evidencia de etapa `E2` y verificación final de salida) antes de someter **`E2`** a integración.

---

## 9. Dictamen Final Consolidado de Salida — Gate `E2` → `E3` (`Subtarea E2.4`)

**Fecha de dictamen consolidado:** `2026-12-03`  
**Rama auditada:** `feat/wave1-e2-backend-shared` (commits consolidados: `bbf8e60` `E2.1`, `3efcd7d` `E2.2`, `0acbd30` `E2.3`)  
**Rama base verificada:** `main` intacta en `8b0ea52` (`merge(e1)`)  
**Evidencia consolidada final:** Ejecución real `mvn clean verify` sobre el estado commiteado `0acbd30` (`2026-12-03T13:20:26-05:00`, `BUILD SUCCESS` en `30.588 s`, Oracle JDK `21.0.6`, `UTF-8`, `America/Bogota`, Spring Boot `4.1.3`, Flyway `12.4.0`, PostgreSQL `16.3` `jafethsoft_test`).

### 9.1 Matriz Consolidada de Verificación — Criterios del Gate `E2` → `E3` (`test-plan.md` §5.2)

| # | Criterio de Salida (`test-plan.md` §5.2 / `ADR-001`, `ADR-007`, `ADR-008`, `ADR-011`, `DEC-IMPL-13`) | Alcance Verificado | Resultado Independiente | Evidencia Consolidada Verificada |
|---|---|---|---|---|
| 1 | **`mvn clean verify` verde en `shared` (Surefire + Failsafe)** | Ejecución completa sobre estado commiteado `0acbd30` en JDK `21.0.6` (`UTF-8`, `America/Bogota`) contra PostgreSQL `16.3` (`jafethsoft_test`) | **APROBADO (`140/140`)** | `BUILD SUCCESS` (`30.588 s`, `2026-12-03T13:20:26-05:00`). **Surefire `131/131`:** `StackCompatibilitySmokeTest` (`2`), `ConsecutiveServiceTest` (`9`), `MoneyFormatterTest` (`25`), `NumberToWordsServiceTest` (`56`), `FlywaySecurityConfigTest` (`22`), `GlobalExceptionHandlerTest` (`12`), `ModularArchitectureTest` (`5`). **Failsafe `9/9`:** `ApplicationContextAndFlywayIT` (`2`), `BogotaTimeAndPrecisionIT` (`2`), `ConsecutiveServiceIT` (`5`). `0` fallos, `0` errores, `0` omitidos. |
| 2 | **ArchUnit sin violaciones (`TC-NTW-04`, `ADR-001`)** | Aislamiento de `shared`, ausencia de ciclos entre módulos, `shared.domain` 100 % puro sin frameworks, reglas de frontera en controladores | **APROBADO (`5/5`)** | `ModularArchitectureTest`: `5/5` OK (`1.485 s`); `auth/`, `treasury/` y `reporting/` contienen únicamente `package-info.java`. |
| 3 | **Precisión COP, `HALF_UP`, Letras RAE y `America/Bogota` (`TC-MON-01`, `TC-MON-03`, `TC-NTW-01..03`, `ADR-008`)** | Redondeo `HALF_UP` sin mutar `NUMERIC(14,2)` en BD, dígitos ASCII independientes del `Locale` (`QA-E2-03` cerrado), ortografía RAE sin defectos de `simbolos()`, borde de medianoche `23:30-05:00` en `TIMESTAMPTZ` | **APROBADO** | `MoneyFormatterTest` (`25/25`), `NumberToWordsServiceTest` (`56/56`), `BogotaTimeAndPrecisionIT` (`2/2` en PostgreSQL `16.3`). |
| 4 | **Consecutivos atómicos, concurrencia `>= 20` hilos y rollback sin huecos (`TC-CON-01..03`, `ADR-007`)** | Lectura provisional sin bloqueo, 20 hilos simultáneos bajo `SELECT ... FOR UPDATE` + `lock_timeout = '5s'`, rollback transaccional sin huecos fantasma y `Propagation.MANDATORY` | **APROBADO** | `ConsecutiveServiceTest` (`9/9`) + `ConsecutiveServiceIT` (`5/5` en PostgreSQL `16.3`, conjunto exacto `{101..120}`, `0` duplicados/huecos). |
| 5 | **Invariancia de licencias y stack (`ADR-011`, `DEC-IMPL-13`, `TC-SEC-08`)** | Sin cambios en `backend/pom.xml` desde `E2.1`; `0` dependencias AGPL / iText / lowagie; coexistencia Jackson 3 (`3.1.8`) + Jackson 2 (`2.21.8`); Flyway `12.4.0` (Apache 2.0); `0` `.jar` en `.mvn/`, `0` `.sql` y `0` `.jrxml` en `backend/src/` | **APROBADO** | `git diff bbf8e60..HEAD -- backend/pom.xml` **vacío**; auditoría de `177` artefactos (`0` AGPL / `0` `itext` / `0` `lowagie`, OpenPDF `3.0.5.jaspersoft.1` `MPL-2.0 OR LGPL-2.1+`); `0` `.jar` en `backend/.mvn/`; `0` `.sql` y `0` `.jrxml` en `backend/src/`; `backend/target/classes/db/migration/` contiene exactamente `V1` (`11.302 B`) y `V2` (`5.991 B`). |
| 6 | **Protección Flyway, RFC 9457 y Anti-Log-Injection (`QA-E1-05`, `TC-DB-06`, `TC-SEC-07`)** | `clean-disabled: true` literal en `application.yml`, `dev` y `prod`; guarda `SafeTestFlywayCleanGuard` validando `DataSource` principal y efectivo de Flyway (`SEC-E2-01` cerrado); `ProblemDetail` `500` sin stack trace/SQL y `correlationId` único/sanitizado (`SEC-E2-02` cerrado) | **APROBADO** | `FlywaySecurityConfigTest` (`22/22`), `GlobalExceptionHandlerTest` (`12/12`), `ApplicationContextAndFlywayIT` (`2/2` con `clean`/`migrate`/idempotencia/`validate`). |
| 7 | **Auditoría transversal de secretos, alcance e integridad del legado (`main..HEAD`)** | `0` secretos reales en `backend/` y `documentation/`; `0` cambios en `legacy-vbnet/`, `database/`, `frontend/` y `reports/`; sin adelantar lógica de `E3`/`E4`/`E5`; SHA-256 de `jafeth.mdb` intacto | **APROBADO** | `git diff --stat main..HEAD` (`51` archivos estrictamente en `backend/` y `documentation/`); `git diff --name-only main..HEAD -- legacy-vbnet/ database/ frontend/ reports/` vacío; escaneo regex de secretos con `0` hallazgos; SHA-256 `legacy-vbnet/jafeth.mdb` = `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`. |

### 9.2 Balance Consolidado de Hallazgos de la Etapa `E2` y Seguimiento Trazado

| Indicador de Hallazgos (Etapa `E2`: `E2.1`–`E2.4`) | Cantidad | Detalle y Trazabilidad |
|---|---|---|
| **Hallazgos Críticos (Bloqueantes absolutos)** | **0** | Ninguno detectado en toda la Etapa `E2`. |
| **Hallazgos Altos (Bloqueantes)** | **0** | Ninguno detectado en toda la Etapa `E2`. |
| **Hallazgos Medios** | **0** | Ninguno detectado en toda la Etapa `E2`. |
| **Hallazgos Bajos cerrados en `E2`** | **4** | `QA-E1-05` (alcance `E2`: YAML `clean-disabled: true` + corrida e idempotencia Flyway `12.4.0`, cerrado en `E2.1`), `SEC-E2-01` (guarda `DataSource` efectivo Flyway, cerrado en `E2.2`), `SEC-E2-02` (unicidad `correlationId` sin filtro, cerrado en `E2.2`), `QA-E2-03` (`Locale.ROOT` en `MoneyFormatter`, cerrado en `E2.3`). |
| **Hallazgos Bajos abiertos propios de `E2`** | **1** *(diferido explícitamente, no bloqueante)* | **`QA-E2-04`** (Baja — reglas gramaticales de singular y `"DE"` para sufijos alternos a `"PESOS M/L"` en `NumberToWordsService`, diferido explícitamente a **`E5` / cierre de `PD-05`**). |
| **Ítems de seguimiento heredados de `E1` y notas preventivas (no bloqueantes para `E2`)** | **Trazados** | **`SEC-E1-01`** (refuerzo en `AdminBootstrapRunner` para rechazar vacío/`CHANGE_ME` en **`E3`**), **`SEC-E1-03`** (Baja — rol runtime BD sin `DELETE`/`TRUNCATE` en **`E8`**), sub-ítem documental Docker tag/digest CI de **`QA-E1-05`** (**`E8`**) y notas preventivas de **`E3`** (`GlobalExceptionHandler` + Spring Security `401`/`403`), **`E4`** (retirar `.allowEmptyShould(true)` en `ModularArchitectureTest` + pruebas HTTP de `TC-CON-02/04`, `TC-MON-02/03`) y **`E8`** (build final del JAR en SO destino Linux por `brotli4j`). |

### 9.3 Dictamen Formal de Salida — Gate `E2` → `E3`

- **Dictamen Formal:** **`GO — ETAPA E2 APROBADA Y CERRADA`**.
- **Justificación objetiva:** El 100 % de los criterios del Gate `E2` → `E3` (`test-plan.md` §5.2) cuentan con evidencia independiente y reproducible sobre el estado commiteado `0acbd30` (`140/140` pruebas en verde contra Java `21.0.6` y PostgreSQL `16.3` `jafethsoft_test`), `0` hallazgos Críticos/Altos/Medios abiertos, `0` dependencias AGPL/iText, `0` secretos en el repositorio y preservación íntegra de `database/` y `legacy-vbnet/`.
- **Condiciones operativas previas recomendadas para iniciar `E3` (una vez que el propietario autorice `E3`):**
  1. **Integración limpia de `E2`:** Integrar la rama `feat/wave1-e2-backend-shared` en `main` tras la aprobación del propietario y abrir una rama dedicada para `E3` (`auth` + Spring Security).
  2. **Controles de seguridad obligatorios desde el primer commit de `E3` (`ADR-010`, `test-plan.md` §1 y §4.4):**
     - Configurar Spring Security con sesión HTTP stateful (`HttpOnly`, `SameSite=Lax`, `Secure=true` en `prod`), `sessionFixation().changeSessionId()`, CSRF SPA activo (`CookieCsrfTokenRepository.withHttpOnlyFalse()` + `XorCsrfTokenRequestAttributeHandler`, **prohibido `.csrf().disable()`**) y `DelegatingPasswordEncoder` con `Argon2id` (`org.bouncycastle:bcprov-jdk18on`, licencia MIT — auditar `dependency:tree` tras añadir dependencias en `E3`).
     - Asegurar que `GlobalExceptionHandler` no intercepte `AccessDeniedException` ni `AuthenticationException` en `@ExceptionHandler(Exception.class)` (delegar a `AccessDeniedHandler` / `AuthenticationEntryPoint` devolviendo `403`/`401` en RFC 9457).
     - Aplicar en `AdminBootstrapRunner` la validación *fail-fast* completa (`SEC-E1-01`: rechazar valores vacíos, `< 12` caracteres o placeholders `CHANGE_ME`, sin imprimir secretos en logs) e implementar `must_change_password = true` con guardia `403` (`PASSWORD_CHANGE_REQUIRED`) y `POST /api/v1/auth/change-password`.
     - Garantizar anti-enumeración estricta (`401` uniforme + `DUMMY_PASSWORD_HASH`), bloqueo temporal (`5` fallos / `15 min` en PostgreSQL) y *rate limiting* por IP (`20 req / 15 min` → `429` + `Retry-After`) verificados en `TC-AUTH-01..05`.

---

## 10. Auditoría Independiente — Subtarea `E3.1` (Dependencias Security/Argon2id, Persistencia `V1`, Bootstrap Seguro y Línea Base *Fail-Closed*)

**Fecha de auditoría independiente:** `2026-12-04`  
**Rama auditada:** `feat/wave1-e3-backend-auth` *(cierre técnico `E3.1`)*  
**Alcance:** Documentación contractual pre-`E3` (`wave1-openapi-contract.md`, `decisions-log.md` `DEC-IMPL-14`, `implementation-plan.md` `E3`, `testing-strategy.md` `TS-AUTH-03`), `backend/pom.xml`, los 4 perfiles `application*.yml`, módulo `com.jafethsoft.auth` (`domain`, `infrastructure.persistence`, `config`, `application`), adaptación de `GlobalExceptionHandlerTest`, nuevas suites unitarias e integración (`*IT.java` en PostgreSQL `16.3` `jafethsoft_test`), y auditoría de dependencias/licencias (`TC-SEC-08`).

### 10.1 Resumen Ejecutivo y Tabla de Alcance Auditado (`E3.1`)

| Dimensión / Artefacto Auditado | Criterio Verificado (`ADR-001`, `ADR-003`, `ADR-010`, `DEC-IMPL-14`, `SEC-E1-01`, `test-plan.md`) | Resultado Independiente | Evidencia Verificada |
|---|---|---|---|
| **Documentación Contractual Pre-`E3`** — [wave1-openapi-contract.md](../implementation/wave1-openapi-contract.md), [decisions-log.md](../implementation/decisions-log.md) (`DEC-IMPL-14`), [implementation-plan.md](../implementation/implementation-plan.md) (`E3`), [testing-strategy.md](../implementation/testing-strategy.md) (`TS-AUTH-03`) | Coherencia de `GET /api/v1/auth/csrf` (`204`), `POST /api/v1/auth/change-password` (`204`, `12..128` chars, rotación `JSESSIONID`/`XSRF-TOKEN` conservando `8h`), errata `423` → `429` corregida, tipo RFC 9457 `password-change-required`, rate limit acotado en memoria sobre `remoteAddr` y OpenAPI deshabilitado en `prod` | **APROBADO** | Inspección línea por línea de los 4 documentos contractuales |
| **Bootstrap Seguro y Cierre `SEC-E1-01` / `TC-AUTH-01`** — [AdminBootstrapService.java](../../backend/src/main/java/com/jafethsoft/auth/application/AdminBootstrapService.java), [AdminBootstrapRunner.java](../../backend/src/main/java/com/jafethsoft/auth/application/AdminBootstrapRunner.java), [AuthProperties.java](../../backend/src/main/java/com/jafethsoft/auth/config/AuthProperties.java) | `@Transactional` con `pg_advisory_xact_lock(7461666574680001L)` → `COUNT(*) > 0` → validación *fail-fast* (`null`/vacío/espacios, `< 12`, `> 128`, `change_me`/`changeme`/`change-me` case-insensitive) → `ON CONFLICT (codigo) DO NOTHING`; idempotencia sin env vars si `COUNT(*) > 0`; 0 fugas de secreto/hash en logs, excepciones y `toString()` (`adminPassword=****`, `passwordHash=****`); `AdminBootstrapRunner` deshabilitado en `test` y activo por defecto en `dev`/`prod` | **APROBADO (`SEC-E1-01` CERRADO)** *(1 mejora Baja `SEC-E3-04`)* | Inspección línea por línea + `AdminBootstrapServiceTest` (`23/23` con `ListAppender`) + `AdminBootstrapRunnerIT` (`2/2` en PostgreSQL `16.3`) |
| **Hashing Criptográfico (`ADR-010`)** — [PasswordEncoderConfig.java](../../backend/src/main/java/com/jafethsoft/auth/config/PasswordEncoderConfig.java) | `DelegatingPasswordEncoder` con `{argon2}` primario (`Argon2id`: `salt=16`, `hash=32`, `p=1`, `m=19456 KiB`, `t=2` vía BouncyCastle `1.87`) + `{bcrypt}` coste `12` para verificación/`upgradeEncoding`; **0 `{noop}`**; rechazo estricto de hashes sin prefijo; compatibilidad verificada con `ck_usuarios_password_hash_min_len >= 60` y `VARCHAR(255)` | **APROBADO** | Inspección línea por línea + `PasswordEncoderConfigTest` (`5/5`) + persistencia real en `UsuarioPersistenceIT` y `AdminBootstrapRunnerIT` |
| **Línea Base `SecurityConfig` (`E3.1`)** — [SecurityConfig.java](../../backend/src/main/java/com/jafethsoft/auth/config/SecurityConfig.java) | Estrictamente *fail-closed* (`anyRequest().authenticated()`); `formLogin` y `httpBasic` deshabilitados; protección CSRF activa por defecto (0 `.csrf().disable()`); `failClosedBaselineUserDetailsService` evita contraseña autogenerada en logs; `GET /actuator/health` público; OpenAPI/Swagger denegados en `prod`; sin adelantar endpoints/filtros de `E3.2` | **APROBADO** *(1 mejora Baja `SEC-E3-03`)* | Inspección línea por línea + `AdminBootstrapRunnerIT.shouldEnforceFailClosedSecurityBaselineWithoutFormLoginOrBasicAuth` (`200` health, `200` api-docs en `test`, `401/403` sin `WWW-Authenticate` ni `Location` en ruta protegida) |
| **Endurecimiento YAML y Secretos** — [application.yml](../../backend/src/main/resources/application.yml), [application-dev.yml](../../backend/src/main/resources/application-dev.yml), [application-prod.yml](../../backend/src/main/resources/application-prod.yml), [application-test.yml](../../backend/src/main/resources/application-test.yml) | `clean-disabled: true` literal en base/dev/prod; `forward-headers-strategy: none` y `http-only: true` literales en base; `secure: true` (×2), `bootstrap.enabled: true`, `show-details: never` y `springdoc.*.enabled: false` literales en `prod`; `0` secretos, hashes ni `change_me*` en los 4 perfiles | **APROBADO CON HALLAZGO MEDIO TRAZADO PARA `E3.2`** (`SEC-E3-01`: `prod` hereda `app.auth.cors.allowed-origins=http://localhost:5173`) | Inspección línea por línea de los 4 YAMLs + `AuthSecurityYamlConfigTest` (`7/7`) + `FlywaySecurityConfigTest` (`22/22`) |
| **Seguridad SQL y Mapeo `V1`** — [PerfilEntity.java](../../backend/src/main/java/com/jafethsoft/auth/infrastructure/persistence/PerfilEntity.java), [UsuarioEntity.java](../../backend/src/main/java/com/jafethsoft/auth/infrastructure/persistence/UsuarioEntity.java), [JpaPerfilRepository.java](../../backend/src/main/java/com/jafethsoft/auth/infrastructure/persistence/JpaPerfilRepository.java), [JpaUsuarioRepository.java](../../backend/src/main/java/com/jafethsoft/auth/infrastructure/persistence/JpaUsuarioRepository.java), [JpaUserAccountAdapter.java](../../backend/src/main/java/com/jafethsoft/auth/infrastructure/persistence/JpaUserAccountAdapter.java) | Correspondencia 1:1 con `V1__init_security_and_company.sql` (`short` para `SMALLINT`, `Instant` para `TIMESTAMPTZ`, `ddl-auto: validate`); **100 % SQL/JPQL parametrizado** (0 concatenación); `JOIN FETCH u.perfil` en relaciones `LAZY` con `open-in-view: false`; proyección liviana `UserAccountStatus`; `UPDATE` atómicos en `recordFailedLoginAttempt` (anti-*lost update* y anti-overflow `SMALLINT`) y `recordSuccessfulLogin` (`activo = TRUE` + lock expirado, anti-TOCTOU) | **APROBADO** *(1 mejora Baja `SEC-E3-04`)* | Comparación columna a columna contra `V1` + `UsuarioPersistenceIT` (`4/4` en PG `16.3`) + `ApplicationContextAndFlywayIT` (`2/2`) |
| **Fronteras ArchUnit, Pureza de Dominio y `GlobalExceptionHandlerTest`** — `com.jafethsoft.auth.domain.*` (8 clases), [ModularArchitectureTest.java](../../backend/src/test/java/com/jafethsoft/architecture/ModularArchitectureTest.java), [GlobalExceptionHandler.java](../../backend/src/main/java/com/jafethsoft/shared/web/GlobalExceptionHandler.java), [GlobalExceptionHandlerTest.java](../../backend/src/test/java/com/jafethsoft/shared/web/GlobalExceptionHandlerTest.java) | `auth.domain` 100 % puro (8/8 clases con **0 imports** de Spring/JPA/Jackson); `shared/src/main` intacto (0 cambios); `GlobalExceptionHandlerTest` excluye selectivamente las 5 auto-configuraciones de Spring Security y **mantiene `CorrelationIdFilter` activo sin `addFilters = false`**; `ModularArchitectureTest` sin violaciones | **APROBADO** *(1 hallazgo Bajo `QA-E3-02` en slug `InvalidCredentialsException`)* | Revisión de imports de las 8 clases de `auth.domain` + `ModularArchitectureTest` (`5/5`) + `GlobalExceptionHandlerTest` (`12/12`) |
| **Licencias (`TC-SEC-08`), Evidencia `mvn clean verify` y Alcance** — [pom.xml](../../backend/pom.xml), `backend/target/dependency-tree.txt`, `backend/target/license-audit/THIRD-PARTY.txt`, `backend/target/{surefire,failsafe}-reports/` | **0 AGPL**, **0 iText/lowagie**; `org.bouncycastle:bcprov-jdk18on:1.87` (`Bouncy Castle Licence`, equivalente MIT); Spring Security `7.1.3` (`Apache License, Version 2.0`); `openpdf:3.0.5.jaspersoft.1` (`MPL-2.0 OR LGPL-2.1+`); `181/181` pruebas en verde; `database/migrations/`, `treasury`, `reporting`, `frontend`, `reports` y `legacy-vbnet/jafeth.mdb` intactos | **APROBADO** | Auditoría completa de `187` artefactos en `THIRD-PARTY.txt` y `dependency-tree.txt` + verificación directa en disco de los `10` reportes Surefire (`166/166`) y `5` Failsafe + `failsafe-summary.xml` (`15/15`) + SHA-256 `jafeth.mdb` (`3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`) |

### 10.2 Evidencia de Cierre Definitivo de `SEC-E1-01` (y Cobertura de `TC-AUTH-01`)

- **Estado actualizado de `SEC-E1-01`:** **CERRADO DEFINITIVAMENTE EN `E3.1`** *(remediación en plantilla `.env.example` cerrada en `E1.3` + refuerzo programático fail-fast verificado en `E3.1`)*.
- **Evidencia verificada en código y pruebas:**
  1. **Serialización concurrente e idempotencia sin env vars:** [AdminBootstrapService.java](../../backend/src/main/java/com/jafethsoft/auth/application/AdminBootstrapService.java#L55-L62) ejecuta `@Transactional` adquiriendo `pg_advisory_xact_lock(7461666574680001L)` ([JpaUserAccountAdapter.java](../../backend/src/main/java/com/jafethsoft/auth/infrastructure/persistence/JpaUserAccountAdapter.java#L24-L27)) y retornando `false` inmediatamente cuando `countUsers() > 0` sin leer ni validar `APP_BOOTSTRAP_ADMIN_*` (verificado por `AdminBootstrapServiceTest.shouldSkipBootstrapWithoutRequiringEnvVarsWhenUsersAlreadyExist` y `AdminBootstrapRunnerIT.shouldBootstrapInitialAdminOnStartupIdempotentlyWithArgon2Hash`).
  2. **Rechazo *fail-fast* de credenciales débiles y placeholders:** [AdminBootstrapService.java](../../backend/src/main/java/com/jafethsoft/auth/application/AdminBootstrapService.java#L126-L144) rechaza con `IllegalStateException` valores `null`, vacíos, compuestos solo por espacios (`isBlank()`), longitud `< 12` o `> 128`, y cualquier cadena que contenga `change_me`, `changeme` o `change-me` (normalizado con `Locale.ROOT`), complementado con `ON CONFLICT (codigo) DO NOTHING` ([JpaUserAccountAdapter.java](../../backend/src/main/java/com/jafethsoft/auth/infrastructure/persistence/JpaUserAccountAdapter.java#L61)).
  3. **Cero fugas de secretos:** Ni las excepciones ni los logs de `AdminBootstrapService` imprimen `adminPassword` ni `passwordHash`; [AuthProperties.java](../../backend/src/main/java/com/jafethsoft/auth/config/AuthProperties.java#L37-L43) enmascara `adminPassword=****` y [AuthUserAccount.java](../../backend/src/main/java/com/jafethsoft/auth/domain/AuthUserAccount.java#L44-L57) enmascara `passwordHash=****` (verificado con `ListAppender<ILoggingEvent>` en `AdminBootstrapServiceTest` y `PasswordEncoderConfigTest`).
  4. **Nota de trazabilidad para `E3.3` (`TC-AUTH-01`):** En `E3.3`, complementar las pruebas de integración reales (`AdminBootstrapRunnerIT`) con ejecución concurrente multi-hilo de `bootstrapIfEmpty()` sobre PostgreSQL `16.3` y prueba de fallo de arranque *fail-fast* con clave inválida, cerrando el 100 % de `TC-AUTH-01` a nivel integración.

### 10.3 Auditoría de Licencias y Árbol de Dependencias (`TC-SEC-08` — Incremento `E3.1`)

- **Total de dependencias auditadas:** `187` artefactos de terceros en `backend/target/license-audit/THIRD-PARTY.txt` y `backend/target/dependency-tree.txt` (`+10` artefactos exactos respecto a `E2.1`: `spring-boot-starter-security`, `spring-boot-security`, `spring-security-{config,core,crypto,web}` `7.1.3`, `spring-boot-starter-security-test`, `spring-boot-security-test`, `spring-security-test:7.1.3` y `org.bouncycastle:bcprov-jdk18on:1.87`).
- **Resultado anti-AGPL / anti-iText:** **0 dependencias AGPL**, **0 dependencias `itext` / `lowagie`**.
  - `org.bouncycastle:bcprov-jdk18on:1.87`: `Bouncy Castle Licence` (licencia permisiva equivalente a MIT, compatible comercialmente).
  - `org.springframework.security:spring-security-*:7.1.3` y `org.springframework.boot:spring-boot-*security*:4.1.3`: `Apache License, Version 2.0`.
  - `com.github.librepdf:openpdf:3.0.5.jaspersoft.1`: ya auditada en `E2.1` con licencia dual SPDX `MPL-2.0 OR LGPL-2.1+`.

### 10.4 Bitácora de Hallazgos de Seguridad y Calidad (`E3.1`)

- **Hallazgos Críticos (Bloqueantes absolutos):** **0**
- **Hallazgos Altos (Bloqueantes):** **0**
- **Hallazgos Medios:** **1** (`SEC-E3-01` — sin impacto explotable en `E3.1`; remediación obligatoria al inicio de `E3.2` antes de habilitar CORS)
- **Hallazgos Bajos (Defensa en profundidad / Alineación contractual — no bloqueantes):** **3** (`QA-E3-02`, `SEC-E3-03`, `SEC-E3-04`)

#### `SEC-E3-01` — `application-prod.yml` no sobrescribe `app.auth.cors.allowed-origins` y hereda `http://localhost:5173` de `application.yml`
- **Severidad:** **Media** *(sin impacto explotable en `E3.1` dado que CORS no está cableado aún en `SecurityConfig`; remediación obligatoria en `E3.2` antes de activar `CorsConfigurationSource`)*
- **Categoría OWASP / ASVS:** Configuración Segura / CORS Restrictivo (ASVS §14.5, `ADR-010`, `test-plan.md` §1.1)
- **Artefactos afectados:**
  - [application.yml](../../backend/src/main/resources/application.yml#L41-L42) (`allowed-origins: ${APP_CORS_ALLOWED_ORIGINS:http://localhost:5173}`)
  - [application-prod.yml](../../backend/src/main/resources/application-prod.yml#L15-L21) *(omite `app.auth.cors.allowed-origins`)*
- **Descripción reproducible:**
  1. `application.yml` define como valor por defecto `http://localhost:5173` para `app.auth.cors.allowed-origins`.
  2. `application-prod.yml` endurece `datasource` (sin defaults `localhost`), `cookie.secure: true`, `bootstrap.enabled: true` y `springdoc.*.enabled: false`, pero no sobrescribe `app.auth.cors.allowed-origins`.
  3. En consecuencia, cuando `E3.2` active CORS con `allowCredentials(true)`, un despliegue con perfil `prod` sin la variable `APP_CORS_ALLOWED_ORIGINS` heredaría silenciosamente el origen de desarrollo `http://localhost:5173` en lugar de operar *fail-closed* (lista vacía).
- **Recomendación:** Al iniciar `E3.2` (antes de habilitar CORS), configurar `app.auth.cors.allowed-origins: ${APP_CORS_ALLOWED_ORIGINS:}` (lista vacía por defecto, *fail-closed*) en `application.yml` y `application-prod.yml`, mover el default `http://localhost:5173` exclusivamente a `application-dev.yml`, y añadir la verificación correspondiente en `AuthSecurityYamlConfigTest`.
- **Estado:** **Cerrado y verificado en `E3.2`** *(ver §11.2)*.

#### `QA-E3-02` — Divergencia de slug RFC 9457 en `InvalidCredentialsException.ERROR_TYPE` frente al contrato OpenAPI
- **Severidad:** **Baja** *(constante de dominio aún no expuesta por HTTP en `E3.1` — alinear en `E3.2`)*
- **Categoría:** Conformidad de Contrato API (`wave1-openapi-contract.md` §2)
- **Artefactos afectados:**
  - [InvalidCredentialsException.java](../../backend/src/main/java/com/jafethsoft/auth/domain/exception/InvalidCredentialsException.java#L10) (`public static final String ERROR_TYPE = "invalid-credentials";`)
  - [wave1-openapi-contract.md](../implementation/wave1-openapi-contract.md#L51) (`401 Unauthorized` → `type`: `authentication-failed`)
- **Descripción reproducible:**
  1. El contrato OpenAPI §2 fija el slug `authentication-failed` (`https://jafethsoft.local/problems/authentication-failed`) para errores `401 Unauthorized`, mientras `InvalidCredentialsException.ERROR_TYPE` declara `"invalid-credentials"`.
  2. Si `E3.2` reutiliza `ex.getErrorType()` al construir el `ProblemDetail` de `401`, el campo `type` divergiría del contrato (a diferencia de `RateLimitExceededException.ERROR_TYPE = "rate-limit-exceeded"`, que sí coincide 1:1 con §2 línea 55).
- **Recomendación:** En `E3.2`, cambiar `InvalidCredentialsException.ERROR_TYPE` a `"authentication-failed"` para mantener paridad exacta con `wave1-openapi-contract.md` §2.
- **Estado:** **Cerrado y verificado en `E3.2`** *(ver §11.2)*.

#### `SEC-E3-03` — `SecurityConfig` habilita `/swagger-ui/**` condicionado solo a `springdoc.api-docs.enabled` en lugar de `springdoc.swagger-ui.enabled`
- **Severidad:** **Baja** *(Defensa en profundidad — no afecta `prod`, donde ambas propiedades son literalmente `false`)*
- **Categoría OWASP / ASVS:** Principio de Mínimo Privilegio / Reducción de Superficie de Ataque (ASVS §14.3, `DEC-IMPL-14`)
- **Artefactos afectados:**
  - [SecurityConfig.java](../../backend/src/main/java/com/jafethsoft/auth/config/SecurityConfig.java#L38-L51)
  - [application-test.yml](../../backend/src/main/resources/application-test.yml#L9-L13)
- **Descripción reproducible:**
  1. En `SecurityConfig`, el bloque `if (apiDocsEnabled)` otorga `permitAll()` tanto a `/v3/api-docs/**` como a `/swagger-ui.html` y `/swagger-ui/**`.
  2. En `application-test.yml`, `springdoc.api-docs.enabled: true` y `springdoc.swagger-ui.enabled: false`; aunque `springdoc` no registra la UI y `prod` fija ambas en `false`, el `SecurityFilterChain` debería reflejar independientemente cada flag.
- **Recomendación:** En `E3.2`, inyectar `@Value("${springdoc.swagger-ui.enabled:false}") boolean swaggerUiEnabled` y separar el `permitAll()` de `/v3/api-docs` / `/v3/api-docs/**` del de `/swagger-ui.html` / `/swagger-ui/**`.
- **Estado:** **Cerrado y verificado en `E3.2`** *(ver §11.2)*.

#### `SEC-E3-04` — Defensa en profundidad contra TOCTOU de cuenta inactiva en `updatePasswordAndClearMustChange` y validación estricta de caracteres de control en bootstrap
- **Severidad:** **Baja** *(Defensa en profundidad — no bloqueante)*
- **Categoría OWASP / ASVS:** Control de Acceso / Validación de Entrada y Concurrencia (ASVS §2.1, §4.1)
- **Artefactos afectados:**
  - [JpaUsuarioRepository.java](../../backend/src/main/java/com/jafethsoft/auth/infrastructure/persistence/JpaUsuarioRepository.java#L77-L90)
  - [AdminBootstrapService.java](../../backend/src/main/java/com/jafethsoft/auth/application/AdminBootstrapService.java#L98-L124)
  - [JpaUserAccountAdapter.java](../../backend/src/main/java/com/jafethsoft/auth/infrastructure/persistence/JpaUserAccountAdapter.java#L136-L141)
- **Descripción reproducible:**
  1. `updatePasswordAndClearMustChange` ejecuta `UPDATE usuarios ... WHERE id = :userId` sin cláusula `AND activo = TRUE` (a diferencia de `recordSuccessfulLogin`, líneas `69–71`). Si un usuario autenticado invocara `POST /api/v1/auth/change-password` en `E3.2` y un administrador lo desactivara durante el cálculo de Argon2id, la actualización completaría sobre una cuenta inactiva.
  2. `AdminBootstrapService.validateAdminCode`/`validateAdminName` permiten caracteres ISO de control (ej. `\r\n`, probado en `AdminBootstrapServiceTest` L303–332) para almacenamiento en BD, sanitizándolos únicamente al loguear; aunque provienen de variables de entorno confiables y se insertan por SQL parametrizado, conviene rechazar caracteres de control en identificadores de usuario.
  3. `JpaUserAccountAdapter.recordFailedLoginAttempt` no valida defensivamente `maxAttempts >= 1`.
- **Recomendación:** En `E3.2`, añadir `AND activo = TRUE` en `updatePasswordAndClearMustChange` (verificando retorno `== 1` en el flujo auto-gestionado de `change-password`), rechazar `Character.isISOControl(ch)` en `validateAdminCode`/`validateAdminName` y validar `maxAttempts >= 1` en `recordFailedLoginAttempt`.
- **Estado:** **Cerrado y verificado en `E3.2`** *(ver §11.2)*.

#### Notas Preventivas Trazadas para `E3.2` / `E3.3` (Informativas, sin hallazgo)
1. **Regla ArchUnit de pureza `..domain..`:** Aunque las 8 clases de `com.jafethsoft.auth.domain` fueron auditadas manualmente con `0` imports de Spring/JPA/Jackson, se recomienda añadir en `ModularArchitectureTest` una regla explícita prohibiendo dependencias de `..domain..` hacia `org.springframework..` y `jakarta.persistence..`.
2. **Recordatorio `GlobalExceptionHandler` en `E3.2`:** En `E3.1` `shared/web/GlobalExceptionHandler.java` permanece intacto; en `E3.2` deberá relanzar `AuthenticationException` y `AccessDeniedException` (y extraer `ProblemDetailFactory` sin violar ArchUnit `shared` ↛ `auth`) antes de habilitar `@EnableMethodSecurity` y controladores `auth`.

### 10.5 Dictamen Formal — Subtarea `E3.1`

- **Suite verificada (`mvn clean verify`, `2026-12-04`, Oracle JDK `21.0.6`, UTF-8, `America/Bogota`, PostgreSQL `16.3` `jafethsoft_test`, `BUILD SUCCESS` en `31.544 s` — reportes verificados directamente en `backend/target/`):**
  - **Surefire (`166/166` OK; `0` fallos, `0` errores, `0` omitidos):** `ModularArchitectureTest` (`5`), `AdminBootstrapServiceTest` (`23`), `AuthSecurityYamlConfigTest` (`7`), `PasswordEncoderConfigTest` (`5`), `StackCompatibilitySmokeTest` (`2`), `ConsecutiveServiceTest` (`9`), `MoneyFormatterTest` (`25`), `NumberToWordsServiceTest` (`56`), `FlywaySecurityConfigTest` (`22`), `GlobalExceptionHandlerTest` (`12`).
  - **Failsafe (`15/15` OK; `0` fallos, `0` errores, `0` omitidos — confirmado en `failsafe-summary.xml`):** `AdminBootstrapRunnerIT` (`2`), `UsuarioPersistenceIT` (`4`), `ApplicationContextAndFlywayIT` (`2`), `BogotaTimeAndPrecisionIT` (`2`), `ConsecutiveServiceIT` (`5`).
  - **Total verificado:** **`181/181` OK**.
- **Balance de hallazgos en `E3.1`:** `0` Críticos, `0` Altos, `1` Medio (`SEC-E3-01`, sin impacto explotable en `E3.1`, remediación obligatoria al inicio de `E3.2` antes de cablear CORS), `3` Bajos (`QA-E3-02`, `SEC-E3-03`, `SEC-E3-04`); **`SEC-E1-01` CERRADO DEFINITIVAMENTE**.
- **Integridad del legado y licencias:** `0` AGPL / `0` iText (`187` deps auditadas); SHA-256 `legacy-vbnet/jafeth.mdb` = `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`; `0` cambios en `database/`, `frontend/`, `reports/`, `legacy-vbnet/`, `treasury` y `reporting`.
- **Dictamen Formal de Subtarea `E3.1`:** **`GO — SUBTAREA E3.1 APROBADA`**.
- **Siguiente paso habilitado (tras aprobación explícita del propietario):** Registrar el commit de `E3.1` en `feat/wave1-e3-backend-auth` e iniciar la Subtarea **`E3.2`** incorporando desde su primer paso la remediación de **`SEC-E3-01`** (`app.auth.cors.allowed-origins` *fail-closed* en `prod`) y los ajustes menores `QA-E3-02`, `SEC-E3-03` y `SEC-E3-04`.

---

## 11. Auditoría Independiente — Subtarea `E3.2` (Spring Security `7.1.3`, CSRF SPA, Sesiones `30m`/`8h`, Fuerza Bruta/Rate Limit y Endpoints REST — Ronda 1 + Cierre Ronda 2)

**Fecha de auditoría independiente:** `2026-12-04` *(Ronda 1 `NO-GO` por `SEC-E3-05` → remediación verificada en Ronda 2 → `GO`)*
**Rama auditada:** `feat/wave1-e3-backend-auth` *(cierre `E3.2`: código `3c7ac2c` sobre `906abe3` + cierre documental)*
**Alcance:** Remediación de los 4 hallazgos de `E3.1` (`SEC-E3-01`, `QA-E3-02`, `SEC-E3-03`, `SEC-E3-04`), capa transversal `shared` (`ProblemDetailFactory`, `GlobalExceptionHandler`, `OpenApiConfig`, `ModularArchitectureTest`), capa `auth.application` (`AuthService`, `JafethUserPrincipal`, `JafethUserDetailsService`, `LoginAttemptTracker`, `LoginRateLimitService`, `SecurityAuditLogger`), capa `auth.web.*` y `auth.config` (`SecurityConfig`, `SpaCsrfTokenRequestHandler`, `AuthController`, `HttpSessionManager`, `ActiveUserSessionRegistry`, `AuthExceptionHandler`, `ProblemDetailResponseWriter`, `ProblemAuthenticationEntryPoint`, `ProblemAccessDeniedHandler`, los 4 filtros de seguridad), pruebas unitarias/`@WebMvcTest`/smoke IT y [module-auth.md](../implementation/module-auth.md).

### 11.1 Tabla Consolidada de Alcance Auditado (`E3.2` — Estado Final Ronda 2)

| Dimensión / Artefacto Auditado | Criterio Verificado (`ADR-001`, `ADR-003`, `ADR-010`, `DEC-IMPL-14`, `wave1-openapi-contract.md`) | Resultado Independiente | Evidencia Verificada |
|---|---|---|---|
| **Cierre de Hallazgos `E3.1`** — `SEC-E3-01`, `QA-E3-02`, `SEC-E3-03`, `SEC-E3-04` | CORS *fail-closed* sin `localhost` en base/`prod` + rechazo *fail-fast* de `*`; slug `authentication-failed`; separación `api-docs.enabled` vs `swagger-ui.enabled`; `AND activo = TRUE` en cambio de clave, rechazo ISO control en bootstrap y guarda `maxAttempts >= 1` | **APROBADO (4/4 CERRADOS)** | Inspección línea por línea + `AuthSecurityYamlConfigTest` (`7/7`), `SecurityConfigCorsValidationTest` (`6/6`), `AdminBootstrapServiceTest` (`29/29`), `UsuarioPersistenceIT` (`5/5`) |
| **Transversal `shared` y Fronteras ArchUnit (`TC-SEC-07`)** — [ProblemDetailFactory.java](../../backend/src/main/java/com/jafethsoft/shared/web/ProblemDetailFactory.java), [GlobalExceptionHandler.java](../../backend/src/main/java/com/jafethsoft/shared/web/GlobalExceptionHandler.java), [OpenApiConfig.java](../../backend/src/main/java/com/jafethsoft/shared/config/OpenApiConfig.java), [ModularArchitectureTest.java](../../backend/src/test/java/com/jafethsoft/architecture/ModularArchitectureTest.java) | `GlobalExceptionHandler` relanza `AuthenticationException` y `AccessDeniedException` sin depender de `com.jafethsoft.auth..`; `ProblemDetailFactory` unifica RFC 9457 (`-05:00`, `correlationId`); nueva regla ArchUnit `domainLayerShouldNotDependOnSpringOrJpa` activa | **APROBADO** | Revisión directa + `ModularArchitectureTest` (`6/6`) + `GlobalExceptionHandlerTest` (`12/12`) + `AuthControllerWebMvcTest.tcSec07...` (`401`/`403` RFC 9457, nunca `500`) |
| **Casos de Uso, Anti-Enumeración, Bloqueo y Rate Limit** — [AuthService.java](../../backend/src/main/java/com/jafethsoft/auth/application/AuthService.java), [LoginAttemptTracker.java](../../backend/src/main/java/com/jafethsoft/auth/application/LoginAttemptTracker.java), [LoginRateLimitService.java](../../backend/src/main/java/com/jafethsoft/auth/application/LoginRateLimitService.java), [SecurityAuditLogger.java](../../backend/src/main/java/com/jafethsoft/auth/application/SecurityAuditLogger.java), [JafethUserPrincipal.java](../../backend/src/main/java/com/jafethsoft/auth/application/JafethUserPrincipal.java), [JafethUserDetailsService.java](../../backend/src/main/java/com/jafethsoft/auth/application/JafethUserDetailsService.java), [RoleInfo.java](../../backend/src/main/java/com/jafethsoft/auth/domain/RoleInfo.java) | `DUMMY_PASSWORD_HASH` Argon2id real; `401` idéntico (`authentication-failed`) en inexistente/inactivo/bloqueado/clave errónea/TOCTOU; `Argon2id` fuera de transacciones JDBC en `authenticate` y `changePassword` (`QA-E3-08` cerrado) con escrituras atómicas `REQUIRES_NEW`; `RoleInfo implements Serializable` (`QA-E3-07` cerrado); política `12..128` + `!isBlank()` + distinta; ventana deslizante acotada (`10_000` IPs, `Clock`, `ReentrantLock`); logs estructurados sanitizados anti-CRLF sin secretos | **APROBADO (`QA-E3-07`, `QA-E3-08` CERRADOS)** | Inspección línea por línea + `AuthServiceTest` (`13/13`) + `LoginRateLimitServiceTest` (`2/2`) + `SecurityAuditLoggerTest` (`1/1`) + `ModularArchitectureTest` (`6/6`) |
| **CSRF SPA, CORS, Headers y Endpoints REST** — [SecurityConfig.java](../../backend/src/main/java/com/jafethsoft/auth/config/SecurityConfig.java), [SpaCsrfTokenRequestHandler.java](../../backend/src/main/java/com/jafethsoft/auth/config/SpaCsrfTokenRequestHandler.java), [AuthController.java](../../backend/src/main/java/com/jafethsoft/auth/web/AuthController.java), DTOs `auth.web.dto.*`, [AuthExceptionHandler.java](../../backend/src/main/java/com/jafethsoft/auth/web/AuthExceptionHandler.java), [ProblemDetailResponseWriter.java](../../backend/src/main/java/com/jafethsoft/auth/web/ProblemDetailResponseWriter.java), [ProblemAuthenticationEntryPoint.java](../../backend/src/main/java/com/jafethsoft/auth/web/ProblemAuthenticationEntryPoint.java), [ProblemAccessDeniedHandler.java](../../backend/src/main/java/com/jafethsoft/auth/web/ProblemAccessDeniedHandler.java) | CSRF SPA activo sin `.csrf().disable()` obligatorio en `POST /login`, `/logout`, `/change-password`; cookie `XSRF-TOKEN` con `Path=/`, `SameSite`, `Secure` por perfil (`true` literal en `prod`); `Cache-Control: no-store`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`; DTOs `record` enmascarando contraseñas en `toString()`; sin doble registro Servlet de filtros | **APROBADO** | Inspección línea por línea + `AuthControllerWebMvcTest` (`9/9`) + `AuthEndpointsSmokeIT` (`2/2` en Tomcat 11 + PostgreSQL `16.3`) |
| **Sesiones HTTP (`30m`/`8h`) y Registro Activo** — [HttpSessionManager.java](../../backend/src/main/java/com/jafethsoft/auth/web/HttpSessionManager.java), [ActiveUserSessionRegistry.java](../../backend/src/main/java/com/jafethsoft/auth/web/ActiveUserSessionRegistry.java), [AbsoluteSessionExpirationFilter.java](../../backend/src/main/java/com/jafethsoft/auth/web/filter/AbsoluteSessionExpirationFilter.java) | Rotación `JSESSIONID` (`changeSessionId`) y `XSRF-TOKEN` en `login` y `change-password`; preservación de `JAFETH_SESSION_CREATED_AT` (`8h`); expiración `Max-Age=0` y `401` tras `logout`; revocación de otras sesiones activas; desvinculación limpia de usuario previo y limpieza de `revokedSessionIds` ante `IllegalStateException` (`QA-E3-06` cerrado) | **APROBADO (`QA-E3-06` CERRADO)** | Inspección línea por línea + `ActiveUserSessionRegistryTest` (`2/2`) + `AuthControllerWebMvcTest` + `AuthEndpointsSmokeIT` |
| **Filtros de Rate Limit y Guardia `activo`/`must_change_password` (CWE-436)** — [LoginRateLimitFilter.java](../../backend/src/main/java/com/jafethsoft/auth/web/filter/LoginRateLimitFilter.java), [MustChangePasswordGuardFilter.java](../../backend/src/main/java/com/jafethsoft/auth/web/filter/MustChangePasswordGuardFilter.java), [CsrfCookieFilter.java](../../backend/src/main/java/com/jafethsoft/auth/web/filter/CsrfCookieFilter.java) | Orden exacto sin doble ejecución Servlet; IP estricta desde `request.getRemoteAddr()`; `PathPatternRequestMatcher` en ambos filtros (inmune a *percent-encoding* `%6cogin` / `/%61pi/...`, CWE-436); allowlist con método HTTP exacto; revalidación de `activo` en toda petición autenticada con `JafethUserPrincipal` (`SEC-E3-05` cerrado) | **APROBADO (`SEC-E3-05` CERRADO)** | Inspección línea por línea + `AuthControllerWebMvcTest.secE305...` + `AuthEndpointsSmokeIT.secE305ShouldBlockPercentEncodedBypassAttemptsOnRealTomcat` (Tomcat 11 + PG `16.3`) |
| **Documentación, Reportes `mvn clean verify` y Alcance** — [module-auth.md](../implementation/module-auth.md), `backend/target/{surefire,failsafe}-reports/` | `module-auth.md` actualizada con las 8 remediaciones (`SEC-E3-01..05`, `QA-E3-06..08`); reportes verificados en disco (`206/206` Surefire + `18/18` Failsafe = `224/224` OK); `0` cambios en `pom.xml`, `database/`, `frontend/`, `reports/`, `legacy-vbnet/`, `treasury`, `reporting`; SHA-256 `jafeth.mdb` intacto | **APROBADO** | Verificación directa en `backend/target/surefire-reports/*.txt` (`206`) y `backend/target/failsafe-reports/failsafe-summary.xml` (`18`) + inspección de `module-auth.md` |

### 11.2 Evidencia Verificada de Cierre de Hallazgos de `E3.1`

1. **`SEC-E3-01` (Media) — CERRADO Y VERIFICADO EN `E3.2`:**
   - [application.yml](../../backend/src/main/resources/application.yml#L41-L42) y [application-prod.yml](../../backend/src/main/resources/application-prod.yml#L21-L22) fijan `app.auth.cors.allowed-origins: ${APP_CORS_ALLOWED_ORIGINS:}` (*fail-closed*, 0 referencias a `localhost`); [application-dev.yml](../../backend/src/main/resources/application-dev.yml#L19-L20) restringe `http://localhost:5173` a `dev`; [SecurityConfig.java](../../backend/src/main/java/com/jafethsoft/auth/config/SecurityConfig.java#L76-L102) rechaza *fail-fast* cualquier `*` con `allowCredentials=true`. Verificado por `AuthSecurityYamlConfigTest` (`7/7`) y `SecurityConfigCorsValidationTest` (`6/6`).
2. **`QA-E3-02` (Baja) — CERRADO Y VERIFICADO EN `E3.2`:**
   - [InvalidCredentialsException.java](../../backend/src/main/java/com/jafethsoft/auth/domain/exception/InvalidCredentialsException.java#L10) alineado a `ERROR_TYPE = "authentication-failed"` conforme a [wave1-openapi-contract.md](../implementation/wave1-openapi-contract.md#L51).
3. **`SEC-E3-03` (Baja) — CERRADO Y VERIFICADO EN `E3.2`:**
   - [SecurityConfig.java](../../backend/src/main/java/com/jafethsoft/auth/config/SecurityConfig.java#L125-L126) y líneas `163–168` separan independientemente `springdoc.api-docs.enabled` (`/v3/api-docs/**`) de `springdoc.swagger-ui.enabled` (`/swagger-ui.html`, `/swagger-ui/**`).
4. **`SEC-E3-04` (Baja) — CERRADO Y VERIFICADO EN `E3.2`:**
   - [JpaUsuarioRepository.java](../../backend/src/main/java/com/jafethsoft/auth/infrastructure/persistence/JpaUsuarioRepository.java#L84-L85) incluye `AND activo = TRUE` en `updatePasswordAndClearMustChange` (`UsuarioPersistenceIT` L236–248); [AdminBootstrapService.java](../../backend/src/main/java/com/jafethsoft/auth/application/AdminBootstrapService.java#L103-L141) rechaza `Character.isISOControl` (`AdminBootstrapServiceTest` L302–342); [JpaUserAccountAdapter.java](../../backend/src/main/java/com/jafethsoft/auth/infrastructure/persistence/JpaUserAccountAdapter.java#L140-L142) valida `maxAttempts >= 1` (`UsuarioPersistenceIT` L252–264).

### 11.3 Bitácora de Hallazgos Detectados en `E3.2` (Ronda 1) y Evidencia de Cierre (Ronda 2)

- **Hallazgos detectados en Ronda 1 (`NO-GO`):** `0` Críticos, `1` Alto (`SEC-E3-05`), `1` Medio (`QA-E3-06`), `2` Bajos (`QA-E3-07`, `QA-E3-08`).
- **Hallazgos abiertos tras Ronda 2:** **`0` Críticos, `0` Altos, `0` Medios, `0` Bajos** *(4/4 remediados y verificados)*.

#### `SEC-E3-05` — Bypass de `MustChangePasswordGuardFilter` (`activo = false` y `must_change_password = true`) y de `LoginRateLimitFilter` (`429`) mediante codificación porcentual URL (CWE-436)
- **Severidad:** **Alta (Bloqueante en Ronda 1)**
- **Categoría OWASP / ASVS:** Control de Acceso Roto / Diferencial de Interpretación de Rutas / Fuerza Bruta (OWASP A01:2021, A07:2021, ASVS §4.1, §2.2, CWE-436)
- **Artefactos afectados:** [LoginRateLimitFilter.java](../../backend/src/main/java/com/jafethsoft/auth/web/filter/LoginRateLimitFilter.java), [MustChangePasswordGuardFilter.java](../../backend/src/main/java/com/jafethsoft/auth/web/filter/MustChangePasswordGuardFilter.java)
- **Descripción (Ronda 1):** Ambos filtros comparaban rutas literalmente contra `HttpServletRequest.getRequestURI()` (URI cruda sin decodificar según Jakarta Servlet §3.5), mientras `StrictHttpFirewall` permite caracteres ASCII codificados en porcentaje (`%61`, `%6c`) y `AuthorizationFilter`/Spring MVC decodifican segmentos (`PathSegment.valueToMatch()`). Esto permitía evadir `LoginRateLimitFilter` mediante `POST /api/v1/auth/%6cogin` y evadir `MustChangePasswordGuardFilter` (`activo = false` y `must_change_password = true`) mediante `GET /%61pi/v1/...`.
- **Remediación verificada en Ronda 2:**
  1. [LoginRateLimitFilter.java](../../backend/src/main/java/com/jafethsoft/auth/web/filter/LoginRateLimitFilter.java#L25-L26) (y L50) adopta `PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/auth/login")`.
  2. [MustChangePasswordGuardFilter.java](../../backend/src/main/java/com/jafethsoft/auth/web/filter/MustChangePasswordGuardFilter.java#L38-L45) y líneas `68–99` revalidan `activo` en BD para **toda** petición autenticada con `JafethUserPrincipal` (sin depender del prefijo) y evalúan `/api/v1/**` y la *allowlist* con método HTTP exacto mediante `PathPatternRequestMatcher` (`OrRequestMatcher`).
  3. Regresión verificada en [AuthControllerWebMvcTest.java](../../backend/src/test/java/com/jafethsoft/auth/web/AuthControllerWebMvcTest.java#L350-L412) (`secE305ShouldEnforceRateLimitAndGuardsOnPercentEncodedUrls`) y sobre Tomcat 11 real + PostgreSQL `16.3` en [AuthEndpointsSmokeIT.java](../../backend/src/test/java/com/jafethsoft/auth/integration/AuthEndpointsSmokeIT.java#L205-L288) (`secE305ShouldBlockPercentEncodedBypassAttemptsOnRealTomcat`).
- **Estado:** **CERRADO Y VERIFICADO EN RONDA 2**.

#### `QA-E3-06` — Corrupción potencial de mapeo usuario↔sesión en `ActiveUserSessionRegistry` y entrada huérfana en `revokedSessionIds`
- **Severidad:** **Media**
- **Categoría OWASP / ASVS:** Gestión de Sesiones / Integridad de Estado Concurrente (ASVS §3.3)
- **Artefacto afectado:** [ActiveUserSessionRegistry.java](../../backend/src/main/java/com/jafethsoft/auth/web/ActiveUserSessionRegistry.java#L26-L46), líneas `91–97`
- **Remediación verificada en Ronda 2:** `registerSession` captura `previousUserId = userIdBySessionId.put(sessionId, userId)` y, si difiere del nuevo `userId`, retira `sessionId` de `sessionsByUserId.get(previousUserId)` (eliminando el mapa si queda vacío); `revokeOtherSessions` limpia `revokedSessionIds.remove(sessionId)` dentro de `catch (IllegalStateException)`. Verificado por [ActiveUserSessionRegistryTest.java](../../backend/src/test/java/com/jafethsoft/auth/web/ActiveUserSessionRegistryTest.java#L21-L66) (`2/2`).
- **Estado:** **CERRADO Y VERIFICADO EN RONDA 2**.

#### `QA-E3-07` — `JafethUserPrincipal` (`Serializable`) contenía campo `RoleInfo` no serializable
- **Severidad:** **Baja**
- **Artefacto afectado:** [RoleInfo.java](../../backend/src/main/java/com/jafethsoft/auth/domain/RoleInfo.java#L10-L17)
- **Remediación verificada en Ronda 2:** `RoleInfo` implementa `java.io.Serializable` (`serialVersionUID = 1L`, 0 dependencias de frameworks, confirmado por `ModularArchitectureTest` `6/6`); serialización/deserialización íntegra de `JafethUserPrincipal` verificada en [AuthServiceTest.java](../../backend/src/test/java/com/jafethsoft/auth/application/AuthServiceTest.java#L215-L240).
- **Estado:** **CERRADO Y VERIFICADO EN RONDA 2**.

#### `QA-E3-08` — `AuthService.changePassword` retenía `@Transactional` durante dos cálculos `Argon2id`
- **Severidad:** **Baja**
- **Artefactos afectados:** [AuthService.java](../../backend/src/main/java/com/jafethsoft/auth/application/AuthService.java#L133-L162), [LoginAttemptTracker.java](../../backend/src/main/java/com/jafethsoft/auth/application/LoginAttemptTracker.java#L42-L52)
- **Remediación verificada en Ronda 2:** Retirado `@Transactional` de `AuthService.changePassword` (verificado por reflexión en [AuthServiceTest.java](../../backend/src/test/java/com/jafethsoft/auth/application/AuthServiceTest.java#L191-L197)); `passwordEncoder.matches` y `passwordEncoder.encode` corren fuera de transacción y la actualización atómica (`WHERE id = :userId AND activo = TRUE`) se ejecuta en `LoginAttemptTracker.updatePasswordAndClearMustChange` (`Propagation.REQUIRES_NEW`).
- **Estado:** **CERRADO Y VERIFICADO EN RONDA 2**.

### 11.4 Dictamen Formal Final — Subtarea `E3.2`

- **Suite verificada en disco (`mvn clean verify`, `2026-12-04`, Oracle JDK `21.0.6`, UTF-8, `America/Bogota`, PostgreSQL `16.3` `jafethsoft_test`, `BUILD SUCCESS` en `44.667 s`):**
  - **Surefire (`206/206` OK; `0` fallos, `0` errores, `0` omitidos):** `ModularArchitectureTest` (`6`), `AdminBootstrapServiceTest` (`29`), `AuthServiceTest` (`13`), `LoginRateLimitServiceTest` (`2`), `SecurityAuditLoggerTest` (`1`), `AuthSecurityYamlConfigTest` (`7`), `PasswordEncoderConfigTest` (`5`), `SecurityConfigCorsValidationTest` (`6`), `ActiveUserSessionRegistryTest` (`2`), `AuthControllerWebMvcTest` (`9`), `StackCompatibilitySmokeTest` (`2`), `ConsecutiveServiceTest` (`9`), `MoneyFormatterTest` (`25`), `NumberToWordsServiceTest` (`56`), `FlywaySecurityConfigTest` (`22`), `GlobalExceptionHandlerTest` (`12`).
  - **Failsafe (`18/18` OK; `0` fallos, `0` errores, `0` omitidos — confirmado en `failsafe-summary.xml`):** `AdminBootstrapRunnerIT` (`2`), `UsuarioPersistenceIT` (`5`), `AuthEndpointsSmokeIT` (`2`), `ApplicationContextAndFlywayIT` (`2`), `BogotaTimeAndPrecisionIT` (`2`), `ConsecutiveServiceIT` (`5`).
  - **Total verificado:** **`224/224` OK**.
- **Balance final de hallazgos `E3.2`:** `0` Críticos, `0` Altos, `0` Medios y `0` Bajos abiertos (`SEC-E3-01..05` y `QA-E3-02`, `QA-E3-06..08` cerrados y verificados).
- **Dictamen Formal Final de Subtarea `E3.2`:** **`GO — SUBTAREA E3.2 APROBADA`**.
- **Siguiente paso habilitado (pendiente de autorización expresa del propietario):** Iniciar la Subtarea **`E3.3`** con suites reales de integración sobre Tomcat + PostgreSQL `16.3` cubriendo concurrencia multi-hilo en bloqueo de cuenta (`5` intentos) y `AdminBootstrapService`, `Clock` determinista (`15m` desbloqueo, `8h` expiración absoluta preservada tras `change-password`), revocación multi-sesión real HTTP, expulsión inmediata por desactivación `activo = false`, anti-spoofing `X-Forwarded-For` sobre servidor real y matriz RBAC de los 3 roles (`ADMIN`, `ACCOUNTANT`, `SELLER`) antes del Gate final `E3` → `E4`/`E6`.

---

## 12. Auditoría Independiente — Subetapa `E3.3` (Pruebas de Integración Reales en Tomcat 11 + PostgreSQL `16.3` y Endurecimiento de Sesiones `30m`/`8h`)

**Fecha de auditoría independiente:** `2026-12-04`
**Rama auditada:** `feat/wave1-e3-backend-auth` *(sobre commit `4008730`, pre-commit `E3.3`)*
**Alcance:** Endurecimiento productivo de expiración por inactividad basada en `Clock` (`AuthProperties`, `application.yml`, `HttpSessionManager`, `AbsoluteSessionExpirationFilter`) y revocación total de sesiones ante desactivación (`ActiveUserSessionRegistry`, `MustChangePasswordGuardFilter`, `SecurityConfig`), más suites reales de integración sobre servidor Tomcat 11 (`RANDOM_PORT`) y PostgreSQL `16.3` (`jafethsoft_test`) cubriendo Líneas A–F (`BruteForceAndRateLimitIT`, `AuthFlowSecurityIT`, `MutableTestClock`, `ActiveUserSessionRegistryTest`, `AuthSecurityYamlConfigTest`).

### 12.1 Tabla de Alcance Auditado por Líneas A–F (`E3.3`)

| Línea / Dimensión Auditada | Artefactos Auditados | Criterios Verificados (`ADR-003`, `ADR-010`, `DEC-IMPL-14`, `TC-AUTH-01..05`, `TC-SEC-02/06/07`) | Resultado Independiente | Evidencia Verificada |
|---|---|---|---|---|
| **Línea A — Concurrencia real, fuerza bruta (`5` fallos / `15m`), anti-enumeración y bootstrap** | [BruteForceAndRateLimitIT.java](../../backend/src/test/java/com/jafethsoft/auth/integration/BruteForceAndRateLimitIT.java) (`a1`, `a2`, `a3`) | `12` hilos HTTP simultáneos (`CountDownLatch`, `HikariCP=25`) → `12/12` `401` RFC 9457, `0` `500`, `failed_login_attempts=5`, `locked_until=T0+15m`, clave válida bloqueada sin `JSESSIONID`; `8` hilos simultáneos sobre `AdminBootstrapService` → `1` creado / `7` omitidos (`pg_advisory_xact_lock`, `COUNT(*)=1`); anti-enumeración 4 vías 100 % idéntica en status/headers/campos JSON/mensajes; recuperación `+15m01s` y post-expiración sin DoS permanente | **APROBADO** | Inspección línea por línea + ejecución Failsafe `BruteForceAndRateLimitIT` (`4/4`, `3.295 s`, PG `16.3`) |
| **Línea B — Expiración determinista `30m` inactividad y `8h` absoluto por `Clock`** | [AuthProperties.java](../../backend/src/main/java/com/jafethsoft/auth/config/AuthProperties.java), [application.yml](../../backend/src/main/resources/application.yml), [HttpSessionManager.java](../../backend/src/main/java/com/jafethsoft/auth/web/HttpSessionManager.java), [AbsoluteSessionExpirationFilter.java](../../backend/src/main/java/com/jafethsoft/auth/web/filter/AbsoluteSessionExpirationFilter.java), [MutableTestClock.java](../../backend/src/test/java/com/jafethsoft/auth/integration/MutableTestClock.java), [AuthFlowSecurityIT.java](../../backend/src/test/java/com/jafethsoft/auth/integration/AuthFlowSecurityIT.java) (`b1`, `b2`), [AuthSecurityYamlConfigTest.java](../../backend/src/test/java/com/jafethsoft/auth/config/AuthSecurityYamlConfigTest.java) | `@ConstructorBinding` con default `30m` (`app.auth.session.idle-timeout: ${SESSION_TIMEOUT:30m}`); validación *fail-fast* (`maxAbsoluteHours >= 1`, `idleTimeout > 0`); orden estricto **revocación → `8h` absoluto → `30m` inactividad → refresco `lastAccessedAt`** (solo si sigue vigente); pruebas deterministas sin `Thread.sleep` (`29m50s` OK, `+30m01s` idle → `401` + `Max-Age=0`; actividad continua hasta `7h55m` OK, `8h01m` → `401` + `Max-Age=0` + `activeSessionCount == 0`) | **APROBADO** | Inspección línea por línea + `AuthSecurityYamlConfigTest` (`7/7`) + `AuthFlowSecurityIT` (`b1`, `b2`) |
| **Línea C — Rotación `JSESSIONID`/`XSRF-TOKEN`, revocación multi-sesión y preservación de `8h`** | [HttpSessionManager.java](../../backend/src/main/java/com/jafethsoft/auth/web/HttpSessionManager.java), [ActiveUserSessionRegistry.java](../../backend/src/main/java/com/jafethsoft/auth/web/ActiveUserSessionRegistry.java), [AuthFlowSecurityIT.java](../../backend/src/test/java/com/jafethsoft/auth/integration/AuthFlowSecurityIT.java) (`c1`) | Sesiones A y B mantenidas activas hasta `T0 + 4h`; `POST /change-password` en A → `204`, rotación de `JSESSIONID` y `XSRF-TOKEN`, rechazo `401` de `JSESSIONID` previo, rechazo `403` de `X-XSRF-TOKEN` previo, revocación inmediata `401` de Sesión B (`activeSessionCount == 1`) y preservación exacta de `JAFETH_SESSION_CREATED_AT = T0` (expira a `T0 + 8h01m`, solo `4h01m` tras el cambio de clave) | **APROBADO** | Inspección línea por línea + `AuthFlowSecurityIT` (`c1`) |
| **Línea D — Expulsión inmediata ante `activo = FALSE` y limpieza total de registro** | [ActiveUserSessionRegistry.java](../../backend/src/main/java/com/jafethsoft/auth/web/ActiveUserSessionRegistry.java), [MustChangePasswordGuardFilter.java](../../backend/src/main/java/com/jafethsoft/auth/web/filter/MustChangePasswordGuardFilter.java), [SecurityConfig.java](../../backend/src/main/java/com/jafethsoft/auth/config/SecurityConfig.java), [ActiveUserSessionRegistryTest.java](../../backend/src/test/java/com/jafethsoft/auth/web/ActiveUserSessionRegistryTest.java), [AuthFlowSecurityIT.java](../../backend/src/test/java/com/jafethsoft/auth/integration/AuthFlowSecurityIT.java) (`d1`) | `revokeAllSessions(userId)` invocado por `MustChangePasswordGuardFilter` al detectar `!activo` en BD; ambas sesiones activas expulsadas con `401` (`authentication-failed`), `JSESSIONID=; Max-Age=0` y `activeSessionCount == 0`; limpieza de `revokedSessionIds` vía `HttpSessionDestroyedEvent` y `catch (IllegalStateException)` sin huérfanos ni fugas de memoria | **APROBADO** | Inspección línea por línea + `ActiveUserSessionRegistryTest` (`3/3`) + `AuthFlowSecurityIT` (`d1`) |
| **Línea E — Rate limiting por IP (`20 req / 15m`) y resistencia anti-spoofing sobre Tomcat real** | [BruteForceAndRateLimitIT.java](../../backend/src/test/java/com/jafethsoft/auth/integration/BruteForceAndRateLimitIT.java) (`e1`), [pom.xml](../../backend/pom.xml) | `20` intentos con `X-Forwarded-For`, `X-Real-IP` y `Forwarded` distintos en cada solicitud pasan (`401`); intento `#21` con 21ª IP falsificada → `429` RFC 9457 (`rate-limit-exceeded`) + `Retry-After > 0` + `X-Correlation-Id`; recuperación limpia a `+15m01s`; `0` Redis, `0` dependencias nuevas | **APROBADO** | Inspección de `pom.xml` (sin cambios) + `BruteForceAndRateLimitIT` (`e1`) |
| **Línea F — Matriz RBAC completa (3 roles + anónimo + `must_change_password`), headers y CORS** | [AuthFlowSecurityIT.java](../../backend/src/test/java/com/jafethsoft/auth/integration/AuthFlowSecurityIT.java) (`f1`) | Anónimo (`401` en 6 rutas); `02 CONTADOR` (`200` consulta, `403` crear/anular); `03 VENDEDOR` (`200` consulta, `201` crear, `403` anular); `01 ADMINISTRADOR` (`200`/`201`/`200`); `004` (`ROLE_ADMIN` con `must_change_password=true` → `403 password-change-required` en consulta/crear/anular, habilitado tras `change-password`); `logout` invalidando sesión en todos los roles; headers `nosniff`, `DENY`, `no-referrer`, `no-store` y rechazo CORS para `https://evil.example` | **APROBADO** | Inspección línea por línea + `AuthFlowSecurityIT` (`f1`) |
| **Evidencia de Ejecución, Secretos y Control de Alcance** | `backend/target/{surefire,failsafe}-reports/`, [pom.xml](../../backend/pom.xml) | Surefire `207/207` + Failsafe `27/27` = **`234/234` OK** (`0` fallos, `0` errores, `0` omitidos); `0` `Thread.sleep`; `0` secretos reales; `0` cambios en `pom.xml`, `database/`, `legacy-vbnet/`, `treasury`, `reporting` | **APROBADO** | Verificación directa en `failsafe-summary.xml` (`27`), `BruteForceAndRateLimitIT.txt` (`4`), `AuthFlowSecurityIT.txt` (`5`), `ActiveUserSessionRegistryTest.txt` (`3`), `AuthSecurityYamlConfigTest.txt` (`7`) y `pom.xml` |

### 12.2 Bitácora de Hallazgos (`E3.3`)

- **Hallazgos Críticos (Bloqueantes absolutos):** **0**
- **Hallazgos Altos (Bloqueantes):** **0**
- **Hallazgos Medios:** **0**
- **Hallazgos Bajos (Documental — no bloqueante):** **1** (`DOC-E3-09`)

#### `DOC-E3-09` — Sincronizar `documentation/implementation/module-auth.md` (§3 y §5) con las incorporaciones de `E3.3`
- **Severidad:** **Baja** *(Documental — no bloqueante)*
- **Categoría:** Trazabilidad Técnica y Documentación de Módulo (`01-project-governance.md`)
- **Artefacto afectado:** [module-auth.md](../implementation/module-auth.md#L55-L93)
- **Riesgo:** Desfase menor entre la documentación técnica del módulo `auth` y el comportamiento efectivo del código (`E3.3` añadió `app.auth.session.idle-timeout` / `JAFETH_SESSION_LAST_ACCESSED_AT` en `AbsoluteSessionExpirationFilter`, `revokeAllSessions` en `MustChangePasswordGuardFilter` + `ActiveUserSessionRegistry`, y ejecutó `BruteForceAndRateLimitIT` y `AuthFlowSecurityIT`).
- **Causa:** `module-auth.md` se encontraba sincronizada al cierre de `E3.2` y se actualiza en la consolidación documental de `E3.3`.
- **Remediación:** Actualizadas §3, §5 y §6 de [module-auth.md](../implementation/module-auth.md) al consolidar la documentación obligatoria de `E3.3`.
- **Prueba de regresión requerida:** Verificación documental independiente en `E3.4` confirmando concordancia 1:1 con código y pruebas.
- **Estado:** **Cerrado y verificado en `E3.4.3` / `E3.4.4`** *(ver §13.2)*.

### 12.3 Dictamen Formal — Subetapa `E3.3`

- **Suite verificada directamente en disco (`mvn clean verify`, `2026-12-04`, Oracle JDK `21.0.6`, UTF-8, `America/Bogota`, PostgreSQL `16.3` `jafethsoft_test`, `BUILD SUCCESS` en `50.424 s`):**
  - **Surefire (`207/207` OK; `0` fallos, `0` errores, `0` omitidos):** todas las suites unitarias y `@WebMvcTest` en verde (`ActiveUserSessionRegistryTest` `3/3`, `AuthSecurityYamlConfigTest` `7/7`, resto de suites intactas).
  - **Failsafe (`27/27` OK; `0` fallos, `0` errores, `0` omitidos — confirmado en `failsafe-summary.xml`):** `AdminBootstrapRunnerIT` (`2`), `UsuarioPersistenceIT` (`5`), `AuthEndpointsSmokeIT` (`2`), `BruteForceAndRateLimitIT` (`4`), `AuthFlowSecurityIT` (`5`), `ApplicationContextAndFlywayIT` (`2`), `BogotaTimeAndPrecisionIT` (`2`), `ConsecutiveServiceIT` (`5`).
  - **Total verificado:** **`234/234` OK**.
- **Balance de hallazgos en `E3.3`:** `0` Críticos, `0` Altos, `0` Medios, `1` Bajo documental (`DOC-E3-09`, remediado en docs de `E3.3` con verificación formal de cierre en `E3.4`).
- **Dictamen Formal de Subetapa `E3.3`:** **`GO — SUBETAPA E3.3 APROBADA`** *(commits consolidados en `feat/wave1-e3-backend-auth`: `cdf0bd1` y `b21208e`)*.
- **Siguiente paso habilitado:** Ejecución de la Subetapa **`E3.4` (`Gate E3 → E4/E6`)** *(ver §13)*.

---

## 13. Dictamen Final Consolidado de Salida — Gate `E3` → `E4 / E6` (`Subetapa E3.4`: `E3.4.1`–`E3.4.4`)

**Fecha de auditoría independiente y dictamen consolidado:** `2026-12-04`
**Rama auditada:** `feat/wave1-e3-backend-auth` (`E3.1`: `33dc704`, `906abe3`; `E3.2`: `3c7ac2c`, `4008730`; `E3.3`: `cdf0bd1`, `b21208e` + remediaciones `E3.4.1` verificadas en `E3.4.2`/`E3.4.3` + cierre documental `E3.4.4`)
**Rama base verificada:** `main` intacta en `785118fa0a29747693dc57af739640c955db701b` (`785118f`)
**Evidencia consolidada final:** Ejecución real `mvn clean verify` (`2026-12-04`, `BUILD SUCCESS` en `51.607 s`, Oracle JDK `21.0.6`, `UTF-8`, `America/Bogota`, Spring Boot `4.1.3`, Spring Security `7.1.3`, Apache Tomcat `11.0.27`, Flyway `12.4.0`, PostgreSQL `16.3` `jafethsoft_test`), auditoría de licencias `THIRD-PARTY.txt` (`187` artefactos) y revisión independiente línea por línea de `qa-security` (`E3.4.3`).

### 13.1 Matriz Consolidada de Verificación — Criterios del Gate `E3` → `E4 / E6` (`test-plan.md` §5.2)

| # | Criterio de Salida (`ADR-001`, `ADR-003`, `ADR-010`, `ADR-011`, `DEC-IMPL-14..16`) | Alcance Verificado | Resultado Independiente | Evidencia Verificada en Disco |
|---|---|---|---|---|
| 1 | **`mvn clean verify` verde en `backend` (Surefire + Failsafe)** | Ejecución completa tras `E3.4.1` en JDK `21.0.6` (`UTF-8`, `America/Bogota`) contra Tomcat `11.0.27` + PostgreSQL `16.3` (`jafethsoft_test`) | **APROBADO (`239/239`)** | `BUILD SUCCESS` (`51.607 s`). **Surefire `210/210`** (`16` suites: `ActiveUserSessionRegistryTest` `5`, `AuthSecurityYamlConfigTest` `8`, `AuthServiceTest` `13`, `SecurityAuditLoggerTest` `1`, `AuthControllerWebMvcTest` `9`, `AdminBootstrapServiceTest` `29`, `PasswordEncoderConfigTest` `5`, `LoginRateLimitServiceTest` `2`, `SecurityConfigCorsValidationTest` `6`, `ModularArchitectureTest` `6`, `GlobalExceptionHandlerTest` `12`, resto `shared`). **Failsafe `29/29`** (`failsafe-summary.xml`: `AuthFlowSecurityIT` `7`, `BruteForceAndRateLimitIT` `4`, `UsuarioPersistenceIT` `5`, `AuthEndpointsSmokeIT` `2`, `AdminBootstrapRunnerIT` `2`, + `9` ITs `shared`). `0` fallos, `0` errores, `0` omitidas, `0` `Thread.sleep`. |
| 2 | **Remediaciones de auditoría previa `E3.4` (`AUD-E3-01`, `AUD-E3-02`, `SEC-E3-10` [log], `AUD-E3-06` [*fail-fast*], `AUD-E3-03(b)`)** | Recuperación de rutas públicas ante sesiones obsoletas manteniendo CSRF obligatorio y sin `SecurityContext` vivo; atomicidad por `userId` en `ActiveUserSessionRegistry` con `invalidate()` fuera de `compute(...)`; log `PASSWORD_CHANGE_FAILED`; *fail-fast* `BruteForce`; `@Parameter(hidden = true)` en `CsrfToken` | **APROBADO (`5/5` CERRADOS)** | Revisión independiente línea por línea de los `7` archivos productivos y `5` suites de prueba (`E3.4.3`), `0` defectos técnicos nuevos introducidos. |
| 3 | **Controles de seguridad OWASP ASVS (`TC-AUTH-01..05`, `TC-SEC-02/03/05/06/07`)** | `Argon2id`, anti-enumeración 4 vías + `DUMMY_PASSWORD_HASH`, fuerza bruta `5/15m` concurrente (`12` hilos), rate limit IP `20/15m` anti-spoofing, CSRF SPA en todos los `POST` + CWE-436 (`PathPatternRequestMatcher`), sesiones `30m`/`8h` por `Clock`, expulsión inmediata `activo=false`, RBAC 3 roles, headers, CORS *fail-closed*, Swagger `false` literal en `prod` | **APROBADO** | `BruteForceAndRateLimitIT` (`4/4`), `AuthFlowSecurityIT` (`7/7`), `AuthEndpointsSmokeIT` (`2/2`), `AuthControllerWebMvcTest` (`9/9`), `AuthSecurityYamlConfigTest` (`8/8`), `SecurityConfigCorsValidationTest` (`6/6`), `AdminBootstrapRunnerIT` (`2/2`). |
| 4 | **Licencias y árbol de dependencias (`TC-SEC-08`)** | Reconfirmación `E3.4.2` con `license-maven-plugin:2.6.0:add-third-party` y `mvn -o dependency:tree` (`pom.xml` sin cambios desde `E3.1` `906abe3`) | **APROBADO (`0` AGPL)** | `backend/target/license-audit/THIRD-PARTY.txt`: `187` artefactos, **`0` AGPL**, **`0` `itext`/`lowagie`** (`bcprov-jdk18on:1.87` Bouncy Castle Licence MIT-equivalente; `spring-security-*:7.1.3` Apache-2.0; `openpdf:3.0.5.jaspersoft.1` MPL-2.0/LGPL-2.1+). |
| 5 | **Integridad de alcance, secretos, ArchUnit y legado** | `0` secretos en `backend/src/main` y `documentation/`; `0` cambios en `pom.xml`, `database/`, `frontend/`, `reports/`, `legacy-vbnet/`, `treasury`, `reporting`; `ModularArchitectureTest` `6/6`; SHA-256 `jafeth.mdb` | **APROBADO** | Escaneo de secretos (`0` hallazgos), `git diff --check` (`0` advertencias), `ModularArchitectureTest` (`6/6`), SHA-256 `legacy-vbnet/jafeth.mdb` = `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`. |
| 6 | **Documentación y cierre de `DOC-E3-09`** | Sincronización de `module-auth.md` (`L5`, `L11`, §2–§6), `DEC-IMPL-16`, `G-01`–`G-05` y consistencia transversal de los 11 documentos de cierre `E3.4.4` | **APROBADO (`DOC-E3-09` CERRADO)** | Auditoría `E3.4.3` + verificación documental integral `E3.4.4` (`0` enlaces rotos, `0` contradicciones con código ni Git). |

### 13.2 Bitácora de Hallazgos Cerrados en `E3.4` (`6/6` con Evidencia Verificada)

| ID | Severidad Original | Subtarea de Remediación | Evidencia en Código / Documentación | Prueba y Validación Independiente (`E3.4.3`) | Estado Final |
|---|---|---|---|---|---|
| **`AUD-E3-01`** | **Media** | `E3.4.1` | [AbsoluteSessionExpirationFilter.java](../../backend/src/main/java/com/jafethsoft/auth/web/filter/AbsoluteSessionExpirationFilter.java#L42-L160), [MustChangePasswordGuardFilter.java](../../backend/src/main/java/com/jafethsoft/auth/web/filter/MustChangePasswordGuardFilter.java#L39-L122): omite `GET /actuator/health`; en `GET /api/v1/auth/csrf` y `POST /api/v1/auth/login` con sesión obsoleta (`8h`/`30m`/revocada/`!activo`) invalida sesión, limpia `SecurityContextHolder`, expira `JSESSIONID` (`Max-Age=0`) y continúa la cadena (manteniendo CSRF obligatorio y `PathPatternRequestMatcher` anti-CWE-436); incluye `POST /api/v1/auth/login` en `ALLOWLIST_MATCHER`. | `AuthFlowSecurityIT.g1` (`7/7` OK en Tomcat `11.0.27` + PG `16.3`), verificado por `qa-security` en `E3.4.3`. | **CERRADO Y VERIFICADO** |
| **`AUD-E3-02`** | **Media** | `E3.4.1` | [ActiveUserSessionRegistry.java](../../backend/src/main/java/com/jafethsoft/auth/web/ActiveUserSessionRegistry.java#L30-L162): mutaciones atómicas por `userId` vía `ConcurrentHashMap#compute`/`computeIfPresent`; extracción de sesiones a invalidar y ejecución de `otherSession.invalidate()` estrictamente fuera del lambda atómico; `revokedSessionIds.remove(sessionId)` en `finally`. | `ActiveUserSessionRegistryTest` (`5/5` OK: reentrancia síncrona `HttpSessionDestroyedEvent` + `12` hilos × `60` iteraciones mismo `userId`, `0` huérfanos), verificado por `qa-security` en `E3.4.3`. | **CERRADO Y VERIFICADO** |
| **`SEC-E3-10`** *(auditoría)* | **Baja** | `E3.4.1` | [SecurityAuditLogger.java](../../backend/src/main/java/com/jafethsoft/auth/application/SecurityAuditLogger.java#L67-L74) y [AuthService.java](../../backend/src/main/java/com/jafethsoft/auth/application/AuthService.java#L147-L162): evento `SECURITY_EVENT=PASSWORD_CHANGE_FAILED` sanitizado anti-CRLF (sin contraseñas ni tokens) en `invalid_current_password` y `account_inactive`. | `SecurityAuditLoggerTest` (`1/1` OK) y `AuthServiceTest` (`13/13` OK), verificado por `qa-security` en `E3.4.3`. | **CERRADO (auditoría) — rate limit diferido a `E8`** |
| **`AUD-E3-06`** *(*fail-fast*)* | **Baja** | `E3.4.1` | [AuthProperties.java](../../backend/src/main/java/com/jafethsoft/auth/config/AuthProperties.java#L81-L95): validación *fail-fast* en constructor compacto de `BruteForce` (`maxFailedAttempts` `1..Short.MAX_VALUE`, `lockoutMinutes >= 1`). | `AuthSecurityYamlConfigTest` (`8/8` OK), verificado por `qa-security` en `E3.4.3`. | **CERRADO (*fail-fast*) — código muerto cosmético diferido** |
| **`AUD-E3-03(b)`** | **Baja** | `E3.4.1` | [AuthController.java](../../backend/src/main/java/com/jafethsoft/auth/web/AuthController.java#L12) y L54: `@Parameter(hidden = true)` sobre `CsrfToken csrfToken`. | `AuthFlowSecurityIT.g2` (`GET /v3/api-docs` confirma `0` parámetros en `GET /api/v1/auth/csrf`), verificado por `qa-security` en `E3.4.3`. | **CERRADO (`(b)`) — pulido OpenAPI `(a,c)` diferido a `E4`/`E6`** |
| **`DOC-E3-09`** | **Baja** *(Doc)* | `E3.3` + `E3.4.4` | [module-auth.md](../implementation/module-auth.md): sincronización completa (§2–§6, cabecera `L5`/`L11`, tabla de hallazgos `§4` y trazabilidad `§6` con `239/239`). | Auditoría independiente `qa-security` (`E3.4.3`) confirmando concordancia 1:1 con código y reportes en disco + cierre final `E3.4.4`. | **CERRADO Y VERIFICADO** |

### 13.3 Balance Consolidado de la Etapa `E3` y Elementos Diferidos / Riesgos Aceptados (NO Cerrados)

- **Balance acumulado de Etapa `E3` (`E3.1`–`E3.4`):**
  - **Críticos abiertos:** **0**
  - **Altos abiertos:** **0** *(1 detectado y cerrado: `SEC-E3-05`)*
  - **Medios abiertos:** **0** *(5 detectados/heredados y cerrados: `SEC-E1-01`, `SEC-E3-01`, `QA-E3-06`, `AUD-E3-01`, `AUD-E3-02`)*
  - **Bajos cerrados en `E3`:** **10** (`QA-E3-02`, `SEC-E3-03`, `SEC-E3-04`, `QA-E3-07`, `QA-E3-08`, `DOC-E3-09`, `SEC-E3-10` [auditoría], `AUD-E3-06` [*fail-fast*], `AUD-E3-03(b)` + `G-01..G-05` documentales)
- **Elementos explícitamente diferidos y riesgos aceptados (conservan estado abierto / diferido; NO se declaran resueltos):**

| ID / Concepto | Severidad / Tipo | Etapa Destino | Estado Real (Conservado) |
|---|---|---|---|
| **`AUD-E3-05`** (retirar `.allowEmptyShould(true)` y ampliar reglas ArchUnit `..application..`/`..domain..`) | Baja | **`E4`** | **CERRADO Y VERIFICADO en `E4.2`** *(`ModularArchitectureTest` `10/10` OK, `0` `.allowEmptyShould(true)` — ver §15.3)* |
| **`AUD-E3-03(a,c)`** (pulido OpenAPI 3 AND compuesto y `@Content ProblemDetail`/`Retry-After` en `@ApiResponse`) | Baja | **`E4` / `E6`** | **Diferido a `E4`/`E6`** *(el contrato autoritativo es `wave1-openapi-contract.md`)* |
| **`QA-E2-04`** (reglas gramaticales para sufijos alternos en `NumberToWordsService` / `PD-05`) | Baja *(heredado `E2`)* | **`E5`** | **Abierto en backlog para `E5`** |
| **`SEC-E3-10` (rate limit en `change-password`)** | Baja | **`E8`** | **Diferido a `E8`** *(mitigado por sesión activa + CSRF + `Argon2id`)* |
| **Limitación F — SCA / escaneo automatizado de CVEs en dependencias Maven** | Riesgo aceptado | **`E8`** | **Diferido a `E8`** *(versiones activas al día: Boot `4.1.3`, Security `7.1.3`, BC `1.87`, PG JDBC `42.7.14`)* |
| **`SEC-E1-03`** (rol runtime BD sin `DELETE`/`TRUNCATE` en producción) y **sub-ítem CI Docker de `QA-E1-05`** | Baja *(heredado `E1`)* | **`E8`** | **Abiertos en seguimiento para `E8`** |
| **`AUD-E3-04`** (redundancia menor `SpaCsrfTokenRequestHandler` / `CsrfCookieFilter`) y **`RateLimitExceededException`** sin invocación (`AUD-E3-06`) | Baja *(cosmético)* | **Backlog** | **Aceptado sin impacto de seguridad** |
| **Sesiones HTTP y rate limiter en memoria (`ADR-010`, `DEC-IMPL-14`)** | Limitación arquitectónica Ola 1 | **Producción multi-instancia** | **Aceptada para monolito instancia única en Ola 1** *(sin Redis)* |
| **Revocación inmediata ante cambio de rol (`perfil_id`)** | Nota preventiva | **Ola 2** *(admin usuarios)* | **Trazada para Ola 2** *(`ActiveUserSessionRegistry.revokeAllSessions` ya listo)* |

### 13.4 Dictamen Formal de Salida — Gate `E3` → `E4 / E6`

- **Dictamen Formal Consolidado (`qa-security` `E3.4.3` + cierre documental `E3.4.4`):** **`GO — ETAPA E3 APROBADA PARA CIERRE FORMAL`**.
- **Estado de autorización:** Aprobada e integrada en `main` mediante `merge --no-ff` (`37fedb6`, con commits `96c3bde` y `4ec8443`). Etapa `E4` (`treasury`) iniciada bajo supervisión en rama `feat/wave1-e4-backend-treasury` (ver §14).

---

## 14. Auditoría Independiente — Subtarea `E4.1` (Dominio Puro `treasury.domain` y Persistencia/Consultas `caja_menor` en PostgreSQL `16.3`)

**Fecha de auditoría independiente:** `2026-12-07`  
**Rama auditada:** `feat/wave1-e4-backend-treasury` *(creada desde `main` `37fedb6`)*  
**Alcance auditado (modo solo lectura, 0 archivos modificados por QA):** `package-info.java` (`1` modificado), `10` tipos puros en `com.jafethsoft.treasury.domain`, `2` componentes en `com.jafethsoft.treasury.infrastructure.persistence` (`CajaMenorEntity`, `JdbcEgresoRepositoryAdapter`), `3` suites de prueba (`EgresoDomainTest`, `JdbcEgresoRepositoryAdapterTest`, `CajaMenorPersistenceIT`), `ModularArchitectureTest`, `V2__create_caja_menor.sql`, `DEC-IMPL-17`, `wave1-openapi-contract.md` §4 y reportes Surefire/Failsafe en `backend/target/`.

### 14.1 Tabla de Alcance Auditado y Verificación de Criterios (`E4.1`)

| # | Dimensión / Criterio Auditado | Artefactos Inspeccionados Línea por Línea | Resultado Independiente | Evidencia Verificada en Disco |
|---|---|---|---|---|
| 1 | **Pureza de dominio y fronteras arquitectónicas (`ADR-001`, `DEC-IMPL-17` §3)** | [package-info.java](../../backend/src/main/java/com/jafethsoft/treasury/package-info.java), `10` archivos en `treasury/domain/`, `2` archivos en `treasury/infrastructure/persistence/`, [ModularArchitectureTest.java](../../backend/src/test/java/com/jafethsoft/architecture/ModularArchitectureTest.java) | **APROBADO** *(seguimiento `AUD-E3-05` en `E4.2`)* | `treasury.domain`: `0` imports de `org.springframework..`, `jakarta.persistence..` o `com.jafethsoft.auth..`. `treasury.infrastructure`: `0` imports de `auth.infrastructure.persistence.UsuarioEntity` (`creadoPor`/`anuladoPor` resueltos por `JOIN` JDBC de solo lectura). `0` clases en `treasury.application` ni `treasury.web`. `ModularArchitectureTest` **`6/6` OK** (`2.564 s`). *(Nota: en `E4.2` cerrar `AUD-E3-05` añadiendo regla ArchUnit explícita `treasury` ↛ `auth.infrastructure` y retirando `.allowEmptyShould(true)`).* |
| 2 | **Alineación 1:1 de `CajaMenorEntity` con `V2__create_caja_menor.sql`** | [CajaMenorEntity.java](../../backend/src/main/java/com/jafethsoft/treasury/infrastructure/persistence/CajaMenorEntity.java), [V2__create_caja_menor.sql](../../database/migrations/V2__create_caja_menor.sql) | **APROBADO** | Las `13` columnas mapean 1:1 (`NUMERIC(14,2)`, `VARCHAR(255/20/500)`, `TIMESTAMPTZ` ↔ `Instant`, `IDENTITY`); los `9` campos originales inmutables tienen `updatable = false` y `0` setters públicos; `0` relaciones `@ManyToOne` hacia `auth`; validado en Hibernate 7 con `ddl-auto=validate` contra PostgreSQL `16.3` ([CajaMenorPersistenceIT.java](../../backend/src/test/java/com/jafethsoft/treasury/integration/CajaMenorPersistenceIT.java#L104-L105)). |
| 3 | **Reglas monetarias, escala exacta y validación de textos (`DEC-IMPL-17` §2, §5; `ADR-008`)** | [NuevoEgresoData.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/NuevoEgresoData.java), [Egreso.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/Egreso.java), [AnulacionInfo.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/AnulacionInfo.java), [EgresoFiltro.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/EgresoFiltro.java) | **APROBADO CON HALLAZGOS** (`SEC-E4-01`, `QA-E4-02`, `SEC-E4-02`, `QA-E4-03`) | `valor >= 1000.00`, `scale <= 2` (sin truncamiento silencioso) y tope `<= 999_999_999_999.00` verificados, pero `setScale(2, UNNECESSARY)` se ejecuta antes de comprobar `MAX_VALOR` (**`SEC-E4-01`**, riesgo DoS con `1E+50000000`). Rechazo `Character.isISOControl` antes de `trim()` verificado en `nombre`/`concepto`/`letras`/`motivo`, pero falta mínimo `5` chars en `motivo` (**`QA-E4-02`**), falta validación ISO control/`\u0000` y longitud en `EgresoFiltro.nombre` (**`SEC-E4-02`**) y existe inconsistencia `trim()` vs `isBlank()` ante espacios Unicode (**`QA-E4-03`**). |
| 4 | **Seguridad SQL, `ORDER BY` whitelist, `ILIKE` escape y zona horaria `America/Bogota` (`DEC-IMPL-17` §4; `ADR-008`)** | [EgresoSort.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/EgresoSort.java), [JdbcEgresoRepositoryAdapter.java](../../backend/src/main/java/com/jafethsoft/treasury/infrastructure/persistence/JdbcEgresoRepositoryAdapter.java) | **APROBADO** *(observación menor `QA-E4-04`)* | `100 %` consultas parametrizadas vía `JdbcClient`; `0` concatenación de entrada de usuario; `ORDER BY` exclusivo desde `EnumMap<EgresoSort, String>` (`6` entradas con desempate determinista `cm.numero DESC`); `estado` solo literal cerrado desde `switch` exhaustivo; `escapeLikePattern` en orden estricto `\` → `%` → `_` con `ESCAPE '\'`; rango semiabierto `[fechaDesde 00:00:00-05:00, (fechaHasta+1d) 00:00:00-05:00)` en `America/Bogota`; `OffsetDateTime` `-05:00` truncado a microsegundos; `Isolation.REPEATABLE_READ` en `findPage` asegurando consistencia MVCC entre página y `SUM(valor) FILTER (WHERE estado = 'ACTIVO')` (`COALESCE(..., 0.00)` escala `2`); `offset` en `long` (sin overflow `int`). |
| 5 | **Concurrencia pesimista, inmutabilidad y nulabilidad JDBC (`ADR-003`, `ADR-007`)** | [JdbcEgresoRepositoryAdapter.java](../../backend/src/main/java/com/jafethsoft/treasury/infrastructure/persistence/JdbcEgresoRepositoryAdapter.java#L102-L117), [L128-L154](../../backend/src/main/java/com/jafethsoft/treasury/infrastructure/persistence/JdbcEgresoRepositoryAdapter.java#L128-L154), [L236-L278](../../backend/src/main/java/com/jafethsoft/treasury/infrastructure/persistence/JdbcEgresoRepositoryAdapter.java#L236-L278), [L321](../../backend/src/main/java/com/jafethsoft/treasury/infrastructure/persistence/JdbcEgresoRepositoryAdapter.java#L321) | **APROBADO** | `SET LOCAL lock_timeout = '5s'` + `SELECT ... FOR UPDATE` en `lockByNumeroForUpdate` (sin contaminar conexiones del pool); `Propagation.MANDATORY` verificado en `insert`, `lockByNumeroForUpdate` y `markAsAnnulled`; `UPDATE` exclusivo sobre las `4` columnas mutables (`WHERE id = :id AND estado = 'ACTIVO'`) preservando intactos los `9` campos protegidos por `trg_caja_menor_proteger_inmutabilidad` (`SQLSTATE 23514`); `anulado_por_id` leído con `rs.getObject("anulado_por_id", Long.class)` (nunca `getLong`). |
| 6 | **Suites de prueba propias `E4.1` y ejecución global `mvn clean verify`** | [EgresoDomainTest.java](../../backend/src/test/java/com/jafethsoft/treasury/domain/EgresoDomainTest.java), [JdbcEgresoRepositoryAdapterTest.java](../../backend/src/test/java/com/jafethsoft/treasury/infrastructure/persistence/JdbcEgresoRepositoryAdapterTest.java), [CajaMenorPersistenceIT.java](../../backend/src/test/java/com/jafethsoft/treasury/integration/CajaMenorPersistenceIT.java), [AuthControllerWebMvcTest.java](../../backend/src/test/java/com/jafethsoft/auth/web/AuthControllerWebMvcTest.java#L255), reportes `backend/target/{surefire,failsafe}-reports/` | **BLOQUEADO EN BUILD GLOBAL POR `QA-E4-01` (PREEXISTENTE `E3`)** | **Suites `E4.1` y Failsafe `100 %` verdes:** `EgresoDomainTest` **`38/38`** (`0.123 s`), `JdbcEgresoRepositoryAdapterTest` **`3/3`** (`0.009 s`), `ModularArchitectureTest` **`6/6`** (`2.564 s`), `CajaMenorPersistenceIT` **`5/5`** (`1.215 s`), **Failsafe total `34/34` OK** (`failsafe-summary.xml`: `0` fallos, `0` errores, `0` omitidos). **Surefire global `250/251`:** fallo real verificado en `AuthControllerWebMvcTest.txt` (`L263`, `expected:<200> but was:<401>`) por fecha fija `2026-12-04T13:00:00Z` en `L255` (**`QA-E4-01`**). |
| 7 | **Control de alcance e integridad de legado** | `backend/pom.xml`, `database/migrations/`, `legacy-vbnet/jafeth.mdb`, `shared/`, `auth/`, `frontend/`, `reports/` | **APROBADO** | `0` cambios fuera del alcance autorizado de `E4.1`; SHA-256 `legacy-vbnet/jafeth.mdb` intacto (`3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`). |

---

### 14.2 Bitácora Detallada de Hallazgos (`E4.1`)

#### `QA-E4-01` — Fallo determinista preexistente (`E3`) en `AuthControllerWebMvcTest` por fecha fija contra `Clock` en vivo (rompe `mvn clean verify`)
- **Severidad:** **Alta (Bloqueante para `mvn clean verify` verde e integración a `main` — preexistente de `E3`, fuera del alcance de `treasury`)**
- **Categoría QA:** Determinismo de pruebas automatizadas (`testing-security` Regla Crítica #3)
- **Artefactos afectados:** [AuthControllerWebMvcTest.java](../../backend/src/test/java/com/jafethsoft/auth/web/AuthControllerWebMvcTest.java#L80), [L255-L263](../../backend/src/test/java/com/jafethsoft/auth/web/AuthControllerWebMvcTest.java#L255-L263)
- **Evidencia verificada:** `backend/target/surefire-reports/com.jafethsoft.auth.web.AuthControllerWebMvcTest.txt`: `Tests run: 9, Failures: 1` → `shouldServeMeChangePasswordAndLogoutPreservingSessionCreatedAtAndRotatingTokens`: `AssertionError: Status expected:<200> but was:<401>` en `AuthControllerWebMvcTest.java:263`.
- **Causa:** La clase importa `TimeConfig.class` (`L80`, que expone `Clock.system(America/Bogota)` en tiempo real), mientras el test fija manualmente `Instant initialCreatedAt = Instant.parse("2026-12-04T13:00:00Z")` (`L255`) en `MockHttpSession`. Al ejecutarse el `2026-12-07` (> `8h` después), `AbsoluteSessionExpirationFilter` expira legítimamente la sesión y responde `401 Unauthorized`.
- **Riesgo:** El build completo `mvn clean verify` falla permanentemente desde `2026-12-04T21:00:01Z`, impidiendo validar regresiones completas y bloqueando CI/CD y el cierre de `E4`.
- **Remediación concreta (requiere autorización explícita para editar `backend/src/test/java/com/jafethsoft/auth/`):** Reemplazar `TimeConfig.class` en el slice `@WebMvcTest` por un `@TestConfiguration` con `Clock.fixed(Instant.parse("2026-12-04T15:00:00Z"), TimeConfig.BOGOTA_ZONE)` (fijando también `SESSION_LAST_ACCESSED_AT_ATTR` coherente con el `Clock` fijo), o bien inyectar el bean `Clock` en el test y calcular `Instant.now(clock).minus(Duration.ofHours(1))`. Preferir `Clock.fixed(...)` para determinismo absoluto.
- **Prueba de regresión requerida:** `mvn clean verify` completo en verde (`251/251` Surefire + `34/34` Failsafe) sin dependencia del reloj del sistema.

---

#### `SEC-E4-01` — Potencial DoS por agotamiento de memoria/CPU al invocar `BigDecimal.setScale(2, UNNECESSARY)` antes de validar `MAX_VALOR` (CWE-400)
- **Severidad:** **Media** *(en `E4.1` sin endpoint HTTP expuesto; **escalaría a Alta** en `E4.2` al exponerse `POST /api/v1/egresos`)*
- **Categoría OWASP / ASVS:** Consumo Irrestricto de Recursos / DoS algorítmico (OWASP API4:2023, CWE-400)
- **Artefacto afectado:** [NuevoEgresoData.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/NuevoEgresoData.java#L44-L61) *(en particular L48–L59)*
- **Causa:** `validateAndNormalizeValor` comprueba `rawValor.scale() > 2` (`L48`) y enseguida llama `rawValor.setScale(2, RoundingMode.UNNECESSARY)` (`L51`) **antes** de verificar `MIN_VALOR` (`L52`) y `MAX_VALOR` (`L55`). Un valor en notación científica con exponente positivo grande como `new BigDecimal("1E+50000000")` (solo `10` bytes en un JSON `{"valor": 1e50000000}`) tiene `scale() == -50_000_000 <= 2`, supera `L48` y fuerza en `L51` la expansión de un `BigInteger` de `50_000_002` dígitos.
- **Riesgo:** Congelamiento prolongado de CPU o `OutOfMemoryError` en la JVM con un payload JSON mínimo en `POST /api/v1/egresos` (`E4.2`) por un usuario autenticado (`SELLER`/`ADMIN`).
- **Remediación concreta:** Evaluar `rawValor.compareTo(MIN_VALOR) < 0` y `rawValor.compareTo(MAX_VALOR) > 0` **antes** de invocar `rawValor.setScale(2, RoundingMode.UNNECESSARY)` (en OpenJDK 21, `BigDecimal.compareTo` compara el exponente ajustado `precision - scale` en `O(1)` sin expandir el `BigInteger`).
- **Prueba de regresión requerida:** Añadir en `EgresoDomainTest` un caso con `new BigDecimal("1E+100000000")` verificando rechazo inmediato con `ValidationDomainException` sobre `field = "valor"`.

---

#### `QA-E4-02` — `AnulacionInfo.validateAndNormalizeMotivo` y `markAsAnnulled` no exigen la longitud mínima de `5` caracteres tras `trim()` (`DEC-IMPL-17` §5)
- **Severidad:** **Media**
- **Categoría QA / Regla de Negocio:** Integridad de auditoría y conformidad contractual (`DEC-IMPL-17` §5, `wave1-openapi-contract.md` §4.5)
- **Artefactos afectados:** [AnulacionInfo.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/AnulacionInfo.java#L14), [L26-L45](../../backend/src/main/java/com/jafethsoft/treasury/domain/AnulacionInfo.java#L26-L45); [JdbcEgresoRepositoryAdapter.java](../../backend/src/main/java/com/jafethsoft/treasury/infrastructure/persistence/JdbcEgresoRepositoryAdapter.java#L268)
- **Causa:** `DEC-IMPL-17` §5 y `wave1-openapi-contract.md` §4.5 exigen que `motivo` tenga entre **`5` y `500` caracteres** tras `trim()`. Sin embargo, `AnulacionInfo` solo define `MAX_MOTIVO_LENGTH = 500` y rechaza `trimmed.isEmpty()`, permitiendo motivos de `1` a `4` caracteres (p. ej. `"a"`, `"ok"`, `"1234"`) tanto en `AnulacionInfo` como en la escritura directa `JdbcEgresoRepositoryAdapter.markAsAnnulled(...)`. Tampoco existen casos límite para `4`, `5` y `500` caracteres en `EgresoDomainTest` ni en `JdbcEgresoRepositoryAdapterTest`.
- **Riesgo:** Incumplimiento de la regla de dominio acordada en `DEC-IMPL-17` §5 y posibilidad de registrar auditorías de anulación triviales si cualquier flujo de aplicación invoca `markAsAnnulled` o `AnulacionInfo` sin validación adicional.
- **Remediación concreta:** Añadir `public static final int MIN_MOTIVO_LENGTH = 5;` en `AnulacionInfo` y validar `if (trimmed.length() < MIN_MOTIVO_LENGTH)` dentro de `validateAndNormalizeMotivo` *(seguro incluso en lectura porque el sistema Access heredado `cajamenor` no cuenta con anulaciones históricas)*.
- **Prueba de regresión requerida:** Agregar en `EgresoDomainTest` y `JdbcEgresoRepositoryAdapterTest` casos límite exactos: `4` chars (rechazado), `"  1234  "` (rechazado tras `trim()`), `5` chars (aceptado), `500` chars (aceptado) y `501` chars (rechazado).

---

#### `SEC-E4-02` — `EgresoFiltro.nombre` no rechaza caracteres de control ISO (`\u0000`) ni acota longitud máxima (provoca `500` en PostgreSQL UTF-8 y `ILIKE` no acotado)
- **Severidad:** **Media**
- **Categoría OWASP / ASVS:** Validación de Entradas / Manejo de Errores (OWASP A03:2021, ASVS §5.1.3, §7.4)
- **Artefactos afectados:** [EgresoFiltro.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/EgresoFiltro.java#L28-L31), [JdbcEgresoRepositoryAdapter.java](../../backend/src/main/java/com/jafethsoft/treasury/infrastructure/persistence/JdbcEgresoRepositoryAdapter.java#L177-L180)
- **Causa:** `EgresoFiltro` normaliza `nombre` solo con `trim()` sin rechazar `Character.isISOControl` ni imponer longitud máxima (p. ej. `255`, acorde a `caja_menor.nombre VARCHAR(255)`). PostgreSQL UTF-8 rechaza el carácter NUL (`\u0000`, enviables como `%00` en query param `GET /api/v1/egresos?nombre=...`) con `PSQLException: invalid byte sequence for encoding "UTF8": 0x00` (`SQLSTATE 22021`), lo que en `E4.2` caerá en `GlobalExceptionHandler.handleGenericException` devolviendo **`500 Internal Server Error`** y llenando logs de `ERROR` en lugar de `400 Bad Request`. Asimismo, un parámetro `nombre` arbitrariamente largo lleno de `%`/`_` duplica su tamaño tras `escapeLikePattern` y degrada la evaluación `ILIKE`.
- **Riesgo:** Fallos `500` inducibles por cualquier usuario autenticado (`ADMIN`, `ACCOUNTANT`, `SELLER`) y abuso de CPU en consultas `ILIKE`.
- **Remediación concreta:** En `EgresoFiltro`, validar `if (nombre.codePoints().anyMatch(Character::isISOControl))` antes del recorte y rechazar `trimmed.length() > NuevoEgresoData.MAX_TEXT_LENGTH` (`255`) con `ValidationDomainException("nombre", ...)`.
- **Prueba de regresión requerida:** Pruebas en `EgresoDomainTest` rechazando `\u0000`, `\n`, `\r` y cadenas de `256` caracteres en `EgresoFiltro.nombre`, y validación `400` en `EgresoControllerWebMvcTest` (`E4.2`).

---

#### `QA-E4-03` — Inconsistencia entre `trim().isEmpty()` (ASCII `<= U+0020`) e `isBlank()` (espacios Unicode) entre escritura y lectura del dominio
- **Severidad:** **Baja**
- **Categoría QA:** Consistencia interna de invariantes de dominio
- **Artefactos afectados:** [NuevoEgresoData.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/NuevoEgresoData.java#L72-L75), [AnulacionInfo.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/AnulacionInfo.java#L35-L38), [EgresoFiltro.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/EgresoFiltro.java#L29-L30) frente a [Egreso.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/Egreso.java#L34-L48) y [UsuarioResumen.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/UsuarioResumen.java#L18-L25)
- **Causa:** `NuevoEgresoData` y `AnulacionInfo` usan `raw.trim()` y `trimmed.isEmpty()` (solo recortan `<= U+0020`), mientras `Egreso` valida con `isBlank()` (considera whitespace Unicode como `U+3000` o `U+2003`). Un valor `"\u3000"` supera `NuevoEgresoData` y el `CHECK length(trim(...)) > 0` de PostgreSQL (`0x20`), se inserta en BD y luego falla al hidratarse `new Egreso(...)` dentro de `JdbcEgresoRepositoryAdapter.insert()` (`L152`). En `AnulacionInfo`/`markAsAnnulled` permitiría persistir un motivo visualmente en blanco (`"\u3000".repeat(5)`).
- **Riesgo:** Rechazo inconsistente tras el `INSERT` en caso borde Unicode o almacenamiento de motivos visualmente vacíos.
- **Remediación concreta:** Usar `strip()` (en lugar de `trim()`) de forma uniforme en todos los records del paquete `treasury.domain` tras la verificación de `Character.isISOControl`.
- **Prueba de regresión requerida:** Caso unitario en `EgresoDomainTest` con `"\u3000"` y `"\u2003"` en `NuevoEgresoData`, `AnulacionInfo` y `EgresoFiltro`.

---

#### `QA-E4-04` — Casos límite extremos en `findPage` (`fechaHasta == LocalDate.MAX` / años fuera de rango PostgreSQL `TIMESTAMPTZ` y fórmula `totalPages`)
- **Severidad:** **Baja**
- **Categoría QA:** Robustez en valores límite
- **Artefactos afectados:** [JdbcEgresoRepositoryAdapter.java](../../backend/src/main/java/com/jafethsoft/treasury/infrastructure/persistence/JdbcEgresoRepositoryAdapter.java#L195), [L224](../../backend/src/main/java/com/jafethsoft/treasury/infrastructure/persistence/JdbcEgresoRepositoryAdapter.java#L224); [EgresoFiltro.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/EgresoFiltro.java#L32-L36)
- **Causa:** `filtro.fechaHasta().plusDays(1)` (`L195`) lanza `DateTimeException` si `fechaHasta == LocalDate.MAX`, y fechas con año `> 294276` exceden el rango `TIMESTAMPTZ` de PostgreSQL (`500`). En `L224`, `(aggregates.totalElements() + filtro.size() - 1L) / filtro.size()` es seguro en operación real, pero `((aggregates.totalElements() - 1L) / filtro.size()) + 1L` evita desbordamiento teórico de suma cerca de `Long.MAX_VALUE`.
- **Riesgo:** Error `500` únicamente ante fechas extremas artificiales en `GET /api/v1/egresos`.
- **Remediación concreta:** Acotar años válidos en `EgresoFiltro` (p. ej. `1900..9999`) y ajustar la fórmula de `totalPages` a `((aggregates.totalElements() - 1L) / filtro.size()) + 1L`.

---

### 14.3 Balance de Hallazgos y Dictamen Formal Independiente — Subtarea `E4.1`

- **Balance de hallazgos propios de `E4.1` (`treasury`):**
  - **Críticos:** **0**
  - **Altos:** **0**
  - **Medios:** **3** (`SEC-E4-01`, `QA-E4-02`, `SEC-E4-02`)
  - **Bajos:** **2** (`QA-E4-03`, `QA-E4-04`)
- **Balance de hallazgos preexistentes bloqueantes de build (`auth`, heredado de `E3`):**
  - **Altos (Build CI / `mvn clean verify`):** **1** (`QA-E4-01` en `AuthControllerWebMvcTest.java:255`)
- **Evidencia de ejecución verificada en disco (`2026-12-07`, PostgreSQL `16.3` `jafethsoft_test`):**
  - **Suites propias `E4.1` + ArchUnit:** `EgresoDomainTest` **`38/38`**, `JdbcEgresoRepositoryAdapterTest` **`3/3`**, `ModularArchitectureTest` **`6/6`**, `CajaMenorPersistenceIT` **`5/5`** (`0` fallos, `0` errores, `0` omitidos).
  - **Failsafe global (`failsafe-summary.xml`):** **`34/34` OK** (`0` fallos, `0` errores, `0` omitidos).
  - **Surefire global:** **`250/251`** (`1` fallo exclusivamente en `AuthControllerWebMvcTest.java:263` por `QA-E4-01`).
- **Dictamen Formal Independiente (`qa-security`):** **`GO CONDICIONADO`**
  - El diseño modular, la pureza de `treasury.domain`, el mapeo 1:1 de `CajaMenorEntity` contra `V2` (`ddl-auto=validate`), el desacoplamiento total respecto a `auth.infrastructure`, la parametrización SQL, la whitelist `EnumMap` de ordenamiento, el escape `ILIKE`, los rangos semiabiertos `America/Bogota`, `Isolation.REPEATABLE_READ` y el bloqueo `SET LOCAL lock_timeout = '5s'` + `SELECT ... FOR UPDATE` con `Propagation.MANDATORY` están **sólidamente implementados y verificados contra PostgreSQL `16.3`**.
  - **Condiciones obligatorias para aprobar sin reservas y avanzar a `E4.2` / cerrar `E4`:**
    1. **Condición #1 (Obligatoria antes de exponer endpoints HTTP en `E4.2` — remediación recomendada en un parche rápido de cierre de `E4.1`):** Remediar los **`3` hallazgos Medios propios de `E4.1`** (`SEC-E4-01` orden `compareTo` antes de `setScale`, `QA-E4-02` `MIN_MOTIVO_LENGTH = 5` en `AnulacionInfo`/`markAsAnnulled`, y `SEC-E4-02` rechazo ISO control/`\u0000` + máx. `255` en `EgresoFiltro.nombre`), junto con los ajustes menores `QA-E4-03` (`strip()` uniforme) y `QA-E4-04`, incorporando sus pruebas de regresión en `EgresoDomainTest` y `JdbcEgresoRepositoryAdapterTest`.
    2. **Condición #2 (Bloqueante para declarar `mvn clean verify` verde e integrar `feat/wave1-e4-backend-treasury` en `main`):** Con autorización explícita del propietario para tocar `backend/src/test/java/com/jafethsoft/auth/web/AuthControllerWebMvcTest.java`, remediar **`QA-E4-01`** eliminando la dependencia del reloj en vivo (`Clock.fixed` en `@WebMvcTest`) y certificar `mvn clean verify` al `100 %` (`0` fallos, `0` errores, `0` omitidos).
    3. **Verificación obligatoria en `E4.2` (ítem diferido `AUD-E3-05`):** Añadir en `ModularArchitectureTest` la regla ArchUnit explícita que prohíba dependencias de `treasury..` hacia `auth.infrastructure..` y retirar `.allowEmptyShould(true)` en las reglas aplicables.

### 14.4 Auditoría Independiente Ronda 2 — Verificación de Cierre de Hallazgos y Dictamen Final de Subtarea `E4.1`

**Fecha de verificación independiente (Ronda 2):** `2026-12-07`  
**Alcance verificado (modo solo lectura, 0 archivos modificados por QA):** Inspección línea por línea del parche de cierre de `E4.1` (`NuevoEgresoData.java`, `AnulacionInfo.java`, `EgresoFiltro.java`, `Egreso.java`, `UsuarioResumen.java`, `EstadoEgreso.java`, `EgresoSort.java`, `JdbcEgresoRepositoryAdapter.java`, `EgresoDomainTest.java`, `JdbcEgresoRepositoryAdapterTest.java`, `AuthControllerWebMvcTest.java`) y validación directa de las `18` suites Surefire y el resumen Failsafe en `backend/target/`.

#### Tabla de Verificación de Cierre de Hallazgos (`6/6` Cerrados)

| ID | Severidad Ronda 1 | Evidencia Verificada en Código (Líneas Exactas) | Pruebas de Regresión Verificadas en Disco | Estado Final |
|---|---|---|---|---|
| **`QA-E4-01`** *(preexistente `E3`)* | **Alta** *(build CI)* | [AuthControllerWebMvcTest.java](../../backend/src/test/java/com/jafethsoft/auth/web/AuthControllerWebMvcTest.java#L83-L87), [L259-L261](../../backend/src/test/java/com/jafethsoft/auth/web/AuthControllerWebMvcTest.java#L259-L261), [L440-L447](../../backend/src/test/java/com/jafethsoft/auth/web/AuthControllerWebMvcTest.java#L440-L447): reemplaza `TimeConfig.class` por `FixedClockTestConfig` (`Clock.fixed(2026-12-04T15:00:00Z, America/Bogota)`), fija `SESSION_LAST_ACCESSED_AT_ATTR = 2026-12-04T14:55:00Z` coherente con `FIXED_NOW`, conserva intactas todas las aserciones de `E3` (`0` relajación) y mantiene `0` cambios en `auth/src/main/**`. | `AuthControllerWebMvcTest.txt`: **`9/9` OK** (`4.315 s`, `0` fallos). | **CERRADO Y VERIFICADO** |
| **`SEC-E4-01`** | **Media** | [NuevoEgresoData.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/NuevoEgresoData.java#L44-L60): valida `rawValor.scale() > 2` (`L48`), `rawValor.compareTo(MIN_VALOR) < 0` (`L51`) y `rawValor.compareTo(MAX_VALOR) > 0` (`L54`) **antes** de invocar `rawValor.setScale(2, RoundingMode.UNNECESSARY)` (`L59`), rechazando exponentes extremos en `O(1)` sin expandir `BigInteger`. Confirmado además [Egreso.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/Egreso.java#L37) (`scale() == 2` sin `setScale`). | [EgresoDomainTest.java](../../backend/src/test/java/com/jafethsoft/treasury/domain/EgresoDomainTest.java#L277-L291) (`1E+50000000`, `1E+100000000`, `1E-100000000`, `-1E+100000000`): **`47/47` OK** en `0.096 s`. | **CERRADO Y VERIFICADO** |
| **`QA-E4-02`** | **Media** | [AnulacionInfo.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/AnulacionInfo.java#L14-L52): define `MIN_MOTIVO_LENGTH = 5` (`L14`) y valida `stripped.length() < MIN_MOTIVO_LENGTH` (`L41`) tras `Character.isISOControl` (`L35`) y `strip()` (`L40`). [JdbcEgresoRepositoryAdapter.java](../../backend/src/main/java/com/jafethsoft/treasury/infrastructure/persistence/JdbcEgresoRepositoryAdapter.java#L266) delega en `AnulacionInfo.validateAndNormalizeMotivo("motivoAnulacion", motivoAnulacion)` antes de tocar BD. | [EgresoDomainTest.java](../../backend/src/test/java/com/jafethsoft/treasury/domain/EgresoDomainTest.java#L372-L398) (`4`, `"  1234  "`, `5`, `500`, `501` chars) y [JdbcEgresoRepositoryAdapterTest.java](../../backend/src/test/java/com/jafethsoft/treasury/infrastructure/persistence/JdbcEgresoRepositoryAdapterTest.java#L68-L92) (`jdbcInvoked == false`). | **CERRADO Y VERIFICADO** |
| **`SEC-E4-02`** | **Media** | [EgresoFiltro.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/EgresoFiltro.java#L30-L43): rechaza `Character.isISOControl` (`L31`) antes de `strip()` (`L36`), exige `stripped.length() <= NuevoEgresoData.MAX_TEXT_LENGTH` (`255`, `L37`) y normaliza vacío a `null` (`L42`), eliminando el vector `SQLSTATE 22021` (`\u0000` → `500`) y patrones `ILIKE` no acotados. | [EgresoDomainTest.java](../../backend/src/test/java/com/jafethsoft/treasury/domain/EgresoDomainTest.java#L154-L173) (`\u0000`, `\n`, `\r`, `\t`, `"abc\u0000def"`, `256` chars rechazados; `255` aceptado). | **CERRADO Y VERIFICADO** |
| **`QA-E4-03`** | **Baja** | Uso uniforme de `strip()` (`0` apariciones residuales de `.trim()` en `treasury.domain`): [NuevoEgresoData.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/NuevoEgresoData.java#L71), [AnulacionInfo.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/AnulacionInfo.java#L40), [EgresoFiltro.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/EgresoFiltro.java#L36), [Egreso.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/Egreso.java#L77-L79), [UsuarioResumen.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/UsuarioResumen.java#L24-L25), [EstadoEgreso.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/EstadoEgreso.java#L19), [EgresoSort.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/EgresoSort.java#L32). | [EgresoDomainTest.java](../../backend/src/test/java/com/jafethsoft/treasury/domain/EgresoDomainTest.java#L168-L172), [L296-L298](../../backend/src/test/java/com/jafethsoft/treasury/domain/EgresoDomainTest.java#L296-L298), [L388-L393](../../backend/src/test/java/com/jafethsoft/treasury/domain/EgresoDomainTest.java#L388-L393) y [JdbcEgresoRepositoryAdapterTest.java](../../backend/src/test/java/com/jafethsoft/treasury/infrastructure/persistence/JdbcEgresoRepositoryAdapterTest.java#L80-L82) (`\u3000`, `\u2003`, `"\u3000".repeat(5)`). | **CERRADO Y VERIFICADO** |
| **`QA-E4-04`** | **Baja** | [EgresoFiltro.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/EgresoFiltro.java#L23-L24), [L44-L53](../../backend/src/main/java/com/jafethsoft/treasury/domain/EgresoFiltro.java#L44-L53) restringe `fechaDesde`/`fechaHasta` al rango `[1900, 9999]` (garantizando `fechaHasta.plusDays(1)` seguro en Java y PostgreSQL `TIMESTAMPTZ`); [JdbcEgresoRepositoryAdapter.java](../../backend/src/main/java/com/jafethsoft/treasury/infrastructure/persistence/JdbcEgresoRepositoryAdapter.java#L222), [L278-L290](../../backend/src/main/java/com/jafethsoft/treasury/infrastructure/persistence/JdbcEgresoRepositoryAdapter.java#L278-L290) extrae `computeTotalPages` con `((totalElements - 1L) / size) + 1L` sin overflow de suma y saturación segura a `Integer.MAX_VALUE`. | [EgresoDomainTest.java](../../backend/src/test/java/com/jafethsoft/treasury/domain/EgresoDomainTest.java#L175-L200) y [JdbcEgresoRepositoryAdapterTest.java](../../backend/src/test/java/com/jafethsoft/treasury/infrastructure/persistence/JdbcEgresoRepositoryAdapterTest.java#L95-L118) (`4/4` OK). | **CERRADO Y VERIFICADO** |

#### Balance Final y Dictamen Formal — Subtarea `E4.1`

- **Suite completa verificada directamente en disco (`mvn clean verify`, `2026-12-07`, Oracle JDK `21.0.6`, PostgreSQL `16.3` `jafethsoft_test`, `BUILD SUCCESS` en `53.678 s`):**
  - **Surefire (`261/261` OK en `18` suites; `0` fallos, `0` errores, `0` omitidos):** `EgresoDomainTest` (`47`), `JdbcEgresoRepositoryAdapterTest` (`4`), `AuthControllerWebMvcTest` (`9`), `ModularArchitectureTest` (`6`), `AdminBootstrapServiceTest` (`29`), `AuthServiceTest` (`13`), `LoginRateLimitServiceTest` (`2`), `SecurityAuditLoggerTest` (`1`), `AuthSecurityYamlConfigTest` (`8`), `PasswordEncoderConfigTest` (`5`), `SecurityConfigCorsValidationTest` (`6`), `ActiveUserSessionRegistryTest` (`5`), `ConsecutiveServiceTest` (`9`), `MoneyFormatterTest` (`25`), `NumberToWordsServiceTest` (`56`), `FlywaySecurityConfigTest` (`22`), `GlobalExceptionHandlerTest` (`12`), `StackCompatibilitySmokeTest` (`2`).
  - **Failsafe (`34/34` OK — confirmado en `failsafe-summary.xml`; `0` fallos, `0` errores, `0` omitidos):** `CajaMenorPersistenceIT` (`5`, `1.109 s`) + `29` pruebas de integración `auth`/`shared` (`100 %` verdes).
  - **Total verificado:** **`295/295` OK**.
- **Integridad de fronteras y pureza:** `0` defectos nuevos introducidos; `treasury.domain` libre de Spring/JPA/`auth`; `0` cambios en `auth/src/main/**`, `backend/pom.xml`, `database/migrations/` ni `legacy-vbnet/`.
- **Balance final de hallazgos abiertos en `E4.1`:** **`0` Críticos, `0` Altos, `0` Medios, `0` Bajos** *(6/6 hallazgos de Ronda 1 cerrados y verificados)*.
- **Nota de seguimiento para `E4.2` (no bloqueante en `E4.1`):** Conservar en `E4.2` el cierre planificado de **`AUD-E3-05`** añadiendo en `ModularArchitectureTest` la regla ArchUnit explícita `treasury..` ↛ `auth.infrastructure..` y retirando `.allowEmptyShould(true)` en las reglas aplicables.
- **Dictamen Formal Final de Subtarea `E4.1` (`qa-security`):** **`GO — SUBTAREA E4.1 APROBADA`**. Habilitada para consolidación/commit de `E4.1` y avance hacia **`E4.2`** (`treasury.application` y `treasury.web`). *(Commit consolidado `9978342` en `feat/wave1-e4-backend-treasury`.)*

---

## 15. Auditoría Independiente — Subtarea `E4.2` (`treasury.application`, `treasury.web`, RBAC, CSRF, OpenAPI 3 y Cierre de `AUD-E3-05`)

**Fecha de auditoría independiente:** `2026-12-07`  
**Rama auditada:** `feat/wave1-e4-backend-treasury` *(sobre commit `9978342`, `E4.1` 100 % intacta)*  
**Alcance auditado (modo solo lectura, 0 archivos modificados por QA):** `21` archivos de `E4.2` (`package-info.java`, `ModularArchitectureTest.java`, `5` clases en `treasury/application/`, `10` clases en `treasury/web/` y `dto/`, `3` suites nuevas en `test/treasury/` y `documentation/implementation/module-treasury.md`) + `OpenApiConfig.java` + reportes reales Surefire/Failsafe en `backend/target/`.

### 15.1 Tabla de Alcance Auditado y Verificación de Criterios (`E4.2`)

| # | Dimensión / Criterio Auditado | Artefactos Inspeccionados Línea por Línea | Resultado Independiente | Evidencia Verificada en Disco |
|---|---|---|---|---|
| 1 | **Reglas de negocio, orden de bloqueo y fronteras transaccionales en `EgresoService` (`ADR-003`, `ADR-007`, `ADR-008`, `DEC-IMPL-17`)** | [EgresoService.java](../../backend/src/main/java/com/jafethsoft/treasury/application/EgresoService.java), [CrearEgresoCommand.java](../../backend/src/main/java/com/jafethsoft/treasury/application/CrearEgresoCommand.java), [AnularEgresoCommand.java](../../backend/src/main/java/com/jafethsoft/treasury/application/AnularEgresoCommand.java), [EgresoCreadoResult.java](../../backend/src/main/java/com/jafethsoft/treasury/application/EgresoCreadoResult.java), [TreasuryAuditLogger.java](../../backend/src/main/java/com/jafethsoft/treasury/application/TreasuryAuditLogger.java) | **APROBADO** | Provisional (`L62-65`) delega en `ConsecutiveService.consultarSiguienteProvisional(CAJA_MENOR)` en `@Transactional(readOnly = true)` sin bloqueo ni reserva. `crearEgreso` (`L67-113`) valida textos (`strip()`, `isISOControl`, `<= 255`), `valor` (`scale <= 2`, `compareTo` antes de `setScale` — `SEC-E4-01`) y calcula `letras` (`<= 138` chars `<< 255`) **antes** de `obtenerSiguienteDefinitivo(CAJA_MENOR)` e `insert`, detecta `numeroCambioRespectoProvisional` y registra auditoría anti-CRLF. `listarEgresos` (`L115-121`) usa `@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)`; `obtenerPorNumero` (`L123-131`) responde `400` si `<= 0` y `404` si inexistente. `anularEgreso` (`L133-179`) valida `numero > 0` y `motivo` (`5..500` tras `strip()`, sin ISO control) **antes** de `lockByNumeroForUpdate`, retorna `404`/`409`, ajusta `anuladoEn = max(ahora, creadoEn)` en `America/Bogota` truncado a microsegundos, ejecuta `markAsAnnulled` y emite `TREASURY_EVENT=EGRESO_ANNULLED`. |
| 2 | **RBAC, Inmutabilidad estructural, CSRF, `Cache-Control: no-store` y `Location` en `EgresoController` (`wave1-openapi-contract.md` §4 y §6)** | [EgresoController.java](../../backend/src/main/java/com/jafethsoft/treasury/web/EgresoController.java), [TreasuryExceptionHandler.java](../../backend/src/main/java/com/jafethsoft/treasury/web/TreasuryExceptionHandler.java) | **APROBADO** *(observación cosmética `QA-E4-06`)* | `@PreAuthorize` exacto: `ADMIN`/`ACCOUNTANT`/`SELLER` en los 3 `GET` (`L73`, `L155`, `L207`); `ADMIN`/`SELLER` en `POST /api/v1/egresos` (`L99`); **exclusivamente `ADMIN`** en `POST /api/v1/egresos/{numero}/anular` (`L245`). **Cero endpoints `PUT`/`PATCH`/`DELETE`** (`405 Method Not Allowed` RFC 9457 con `Allow`). `Cache-Control: no-store` en los `5` endpoints (`L94`, `L150`, `L202`, `L240`, `L299`) y en `TreasuryExceptionHandler` (`L58`). `Location: /api/v1/egresos/{numero}` (`L147`) construido únicamente con `Long > 0` generado por BD (inmune a CRLF/open redirect). `PessimisticLockingFailureException` → `409 Conflict` (`business-conflict`) sin fuga SQL ni stack trace (`L39-60`). |
| 3 | **DTOs `record`, Bean Validation, precisión monetaria y OpenAPI 3 (`DEC-IMPL-17`, `AUD-E3-03`)** | [CrearEgresoRequest.java](../../backend/src/main/java/com/jafethsoft/treasury/web/dto/CrearEgresoRequest.java), [AnularEgresoRequest.java](../../backend/src/main/java/com/jafethsoft/treasury/web/dto/AnularEgresoRequest.java), [ProvisionalConsecutivoResponse.java](../../backend/src/main/java/com/jafethsoft/treasury/web/dto/ProvisionalConsecutivoResponse.java), [UsuarioResumenResponse.java](../../backend/src/main/java/com/jafethsoft/treasury/web/dto/UsuarioResumenResponse.java), [AnulacionResponse.java](../../backend/src/main/java/com/jafethsoft/treasury/web/dto/AnulacionResponse.java), [EgresoResponse.java](../../backend/src/main/java/com/jafethsoft/treasury/web/dto/EgresoResponse.java), [EgresoCreadoResponse.java](../../backend/src/main/java/com/jafethsoft/treasury/web/dto/EgresoCreadoResponse.java), [EgresoPageResponse.java](../../backend/src/main/java/com/jafethsoft/treasury/web/dto/EgresoPageResponse.java), [OpenApiConfig.java](../../backend/src/main/java/com/jafethsoft/shared/config/OpenApiConfig.java) | **APROBADO** *(nota `QA-E4-06` y diferido `AUD-E3-03(a)`)* | `8` DTOs Java `record` inmutables (0 `@Entity` expuestas). `EgresoResponse`/`EgresoCreadoResponse` exponen `valor` (`BigDecimal` escala `2`), `valorVisual` (`HALF_UP`), `valorFormateado` (`MoneyFormatter`) y `OffsetDateTime` `-05:00`; `EgresoPageResponse` hace copia defensiva `List.copyOf(content)` y expone `totalValorActivoVisual`/`totalValorActivoFormateado`. `@Pattern("^[^\\u0000-\\u001F\\u007F-\\u009F]*$")` equivale exactamente a `Character.isISOControl` en tiempo lineal `O(n)`. `@DecimalMin`/`@DecimalMax`/`@Digits` + validación en `EgresoService` blindan `1E+50000000` y `1500.500`. `@Parameter(hidden = true)` presente sobre `@AuthenticationPrincipal JafethUserPrincipal` (`L133`, `L285`). `@ApiResponse` documenta `@Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))` en todos los códigos de error (`AUD-E3-03(c)` cumplido en `treasury`). |
| 4 | **Cierre de `AUD-E3-05` en `ModularArchitectureTest`** | [ModularArchitectureTest.java](../../backend/src/test/java/com/jafethsoft/architecture/ModularArchitectureTest.java) | **APROBADO (`AUD-E3-05` CERRADO)** | `10` reglas activas con **`0` `.allowEmptyShould(true)`**: `shared`, `..domain..`, `..application..`, `..web..`, `auth` ↛ `treasury`/`reporting`, `treasury` ↛ `auth.infrastructure`/`auth.web`, `treasury.domain` ↛ `auth`, `@RestController` sin `@Entity`, `0` `@Autowired` en campos y `0` ciclos entre módulos hermanos. `ModularArchitectureTest.txt`: **`10/10` OK** (`3.147 s`). |
| 5 | **Calidad de suites `E4.2` y ejecución real `mvn clean verify`** | [EgresoServiceTest.java](../../backend/src/test/java/com/jafethsoft/treasury/application/EgresoServiceTest.java), [TreasuryAuditLoggerTest.java](../../backend/src/test/java/com/jafethsoft/treasury/application/TreasuryAuditLoggerTest.java), [EgresoControllerWebMvcTest.java](../../backend/src/test/java/com/jafethsoft/treasury/web/EgresoControllerWebMvcTest.java), reportes `backend/target/{surefire,failsafe}-reports/` | **APROBADO** | **Surefire (`21` suites): `280/280` OK** (`ModularArchitectureTest` `10/10`, `EgresoServiceTest` `7/7`, `TreasuryAuditLoggerTest` `2/2`, `EgresoControllerWebMvcTest` `6/6`, `EgresoDomainTest` `47/47`, `JdbcEgresoRepositoryAdapterTest` `4/4`, `AuthControllerWebMvcTest` `9/9`, resto intacto). **Failsafe (`failsafe-summary.xml`): `34/34` OK** (`CajaMenorPersistenceIT` `5/5`, `1.446 s`). **Total: `314/314` OK** (`0` fallos, `0` errores, `0` omitidos). |
| 6 | **Concordancia documental y control de alcance** | [module-treasury.md](../implementation/module-treasury.md), integridad `E4.1`, `pom.xml`, `database/migrations/`, `legacy-vbnet/` | **APROBADO** *(`DOC-E4-05` sincronizado en cierre `E4.2`)* | Arquitectura, endpoints, reglas de negocio y tabla de equivalencias VB.NET concuerdan 1:1 con el código real (`DOC-E4-05` sincronizado inmediatamente en `module-treasury.md` con `314/314` OK). `0` cambios fuera de alcance; SHA-256 `legacy-vbnet/jafeth.mdb` intacto (`3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`). |

---

### 15.2 Bitácora Detallada de Hallazgos (`E4.2`)

- **Hallazgos Críticos:** **0**
- **Hallazgos Altos:** **0**
- **Hallazgos Medios:** **0**
- **Hallazgos Bajos (no bloqueantes):** **2** (`DOC-E4-05` sincronizado en cierre documental de `E4.2`; `QA-E4-06` cosmético en seguimiento para `E4.3`/`E4.4`)

#### `DOC-E4-05` — Sincronizar `documentation/implementation/module-treasury.md` (§cabecera, §5 y §6) con la corrida real `mvn clean verify` (`314/314` OK)
- **Severidad:** **Baja** *(Documental — no bloqueante)*
- **Categoría:** Trazabilidad Técnica y Documentación de Módulo (`01-project-governance.md`)
- **Artefacto afectado:** [module-treasury.md](../implementation/module-treasury.md)
- **Causa:** Redactado antes de la corrida `mvn clean verify` fuera de sandbox.
- **Remediación aplicada:** Actualizadas cabecera, §5 y §6 de [module-treasury.md](../implementation/module-treasury.md) al consolidar el cierre documental de `E4.2` reflejando `314/314` OK (`EgresoControllerWebMvcTest` `6/6` ejecutada y verificada) y dictamen `GO` §15.
- **Estado:** **CERRADO Y VERIFICADO EN `E4.4`** *(ver §17.2)*.

#### `QA-E4-06` — Ajustes menores en validación `@Size` cruda vs `strip()` y redacción de `TreasuryExceptionHandler` (`409`)
- **Severidad:** **Baja** *(Cosmético / Precisión — sin impacto de seguridad)*
- **Categoría QA:** Consistencia contractual y claridad de mensajes HTTP
- **Artefactos afectados:** [CrearEgresoRequest.java](../../backend/src/main/java/com/jafethsoft/treasury/web/dto/CrearEgresoRequest.java#L18), [L29](../../backend/src/main/java/com/jafethsoft/treasury/web/dto/CrearEgresoRequest.java#L29); [AnularEgresoRequest.java](../../backend/src/main/java/com/jafethsoft/treasury/web/dto/AnularEgresoRequest.java#L12); [TreasuryExceptionHandler.java](../../backend/src/main/java/com/jafethsoft/treasury/web/TreasuryExceptionHandler.java#L50)
- **Causa:** `@Size(max = 255/500)` valida antes de `strip()` (ligeramente más restrictivo ante espacios extremos en longitud exacta `255`/`500`) y el texto de `TreasuryExceptionHandler:50` menciona `"El egreso..."` aunque también cubre `POST /api/v1/egresos` sobre `control_consecutivos`.
- **Seguimiento:** En `E4.3` cubrir en IT real sin mocks el rechazo `400` de `"  1234  "` en `POST /api/v1/egresos/{numero}/anular` y la expulsión `401` de usuario `activo = false` sobre `/api/v1/egresos`; generalización opcional del mensaje en `E4.4`.
- **Estado:** **Cobertura IT cerrada y verificada en `E4.3` (§16.2); sub-ítems cosméticos opcionales aceptados en backlog (§17.3)** *(Baja, no bloqueante)*.

---

### 15.3 Confirmación Formal de Cierre de `AUD-E3-05` y Estado de `AUD-E3-03`

- **`AUD-E3-05` (Endurecimiento ArchUnit en `ModularArchitectureTest`):** **CERRADO Y VERIFICADO EN `E4.2`**. Retirado `.allowEmptyShould(true)` de todas las reglas (`0` ocurrencias) e incorporadas `4` nuevas reglas de frontera (`applicationLayerShouldNotDependOnWebOrInfrastructure`, `authShouldNotDependOnTreasuryOrReporting`, `treasuryShouldNotDependOnAuthInfrastructureOrWeb`, `treasuryDomainShouldNotDependOnAuth`). Resultado verificado: **`10/10` OK** (`3.147 s`).
- **`AUD-E3-03` (Pulido OpenAPI 3):** Sub-ítem `(c)` (`@Content ProblemDetail` en `@ApiResponse`) **cumplido al `100 %`** en los `5` endpoints de `EgresoController`; sub-ítem `(a)` (esquema AND compuesto en Swagger para `POST`) se conserva como cosmético diferido (el runtime exige cookie + CSRF obligatoriamente vía `SecurityConfig`).

---

### 15.4 Balance de Hallazgos y Dictamen Formal Independiente — Subtarea `E4.2`

- **Balance de hallazgos de `E4.2`:**
  - **Críticos:** **0**
  - **Altos:** **0**
  - **Medios:** **0**
  - **Bajos (no bloqueantes):** **2** (`DOC-E4-05` remediado en `module-treasury.md`; `QA-E4-06` en seguimiento `E4.3`/`E4.4`)
- **Evidencia consolidada verificada en disco (`mvn clean verify`, `2026-12-07`, Oracle JDK `21.0.6`, PostgreSQL `16.3` `jafethsoft_test`):**
  - **Surefire (`21` suites):** **`280/280` OK** (`0` fallos, `0` errores, `0` omitidos).
  - **Failsafe (`failsafe-summary.xml`):** **`34/34` OK** (`0` fallos, `0` errores, `0` omitidos).
  - **Total verificado:** **`314/314` OK**.
- **Dictamen Formal Independiente (`qa-security`):** **`GO — SUBTAREA E4.2 APROBADA`**.
- **Siguiente paso habilitado:** Consolidar commit de `E4.2` (`525e9ae`) y avanzar hacia **`E4.3`** (suites de integración real end-to-end sobre Tomcat `11` + PostgreSQL `16.3`).

---

## 16. Auditoría Independiente — Subtarea `E4.3` (Pruebas de Integración Reales en Tomcat `11` + PostgreSQL `16.3` para `treasury`)

**Fecha de auditoría independiente:** `2026-12-09`  
**Rama auditada:** `feat/wave1-e4-backend-treasury` *(sobre commit `525e9ae`, `E4.1` `9978342` y `E4.2` `525e9ae` 100 % intactos)*  
**Alcance auditado (modo solo lectura, 0 archivos modificados por QA):** `2` suites HTTP de integración real ([EgresoSecurityAndFlowIT.java](../../backend/src/test/java/com/jafethsoft/treasury/integration/EgresoSecurityAndFlowIT.java) [`854` líneas, `5` tests] y [EgresoConcurrencyIT.java](../../backend/src/test/java/com/jafethsoft/treasury/integration/EgresoConcurrencyIT.java) [`482` líneas, `3` tests]) + reportes reales Surefire/Failsafe en `backend/target/` (`322/322` OK). **`0` cambios en `backend/src/main/**`, `backend/pom.xml`, `database/migrations/` ni `legacy-vbnet/`.**

### 16.1 Tabla de Alcance Auditado y Verificación de Criterios (`E4.3`)

| # | Bloque / Criterio Auditado | Artefacto y Líneas Verificadas | Resultado Independiente | Evidencia Verificada en Disco |
|---|---|---|---|---|
| 1 | **Ausencia real de mocks y anti-patrones (Integración real Tomcat `11` + PG `16.3`)** | [EgresoSecurityAndFlowIT.java](../../backend/src/test/java/com/jafethsoft/treasury/integration/EgresoSecurityAndFlowIT.java#L60-L122), [EgresoConcurrencyIT.java](../../backend/src/test/java/com/jafethsoft/treasury/integration/EgresoConcurrencyIT.java#L63-L122) | **APROBADO** | `0` `@MockitoBean`/`@Mock`, `0` `@Transactional` en clase IT, `0` `Thread.sleep`. `HttpClient` real sobre `RANDOM_PORT` + PostgreSQL `16.3` (`jafethsoft_test` verificado con `SafeTestFlywayCleanGuard` en `@BeforeEach` y `@AfterAll`), `MutableTestClock`, `@DirtiesContext(AFTER_CLASS)`, `HikariCP=25` en concurrencia (`5` en flujo) y `DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS` para precisión exacta. |
| 2 | **Matriz RBAC completa (`TC-RBAC-01..04`), `must_change_password` y expulsión `activo = FALSE` (`QA-E4-06`)** | [EgresoSecurityAndFlowIT.java](../../backend/src/test/java/com/jafethsoft/treasury/integration/EgresoSecurityAndFlowIT.java#L124-L262) | **APROBADO** | Anónimo (`401 authentication-failed` en 5 endpoints incluso con CSRF válido); `03 VENDEDOR` (`200`×3 `GET`, `201` + `Location` + `no-store` en `POST /egresos`, `403` en `POST /anular`); `02 CONTADOR` (`200`×3 `GET`, `403`×2 `POST`); `01 ADMIN` (`200`/`201`/`200`); `must_change_password = true` (`403 password-change-required` en los 5 endpoints + desbloqueo tras `change-password`); **`activo = FALSE`** expulsando con `401` + `JSESSIONID=; Max-Age=0` tanto en `GET`, en sesión hermana revocada, como en usuario independiente cuya primera petición es `POST /api/v1/egresos`. |
| 3 | **Inmutabilidad estructural y auditoría de anulación (`TC-IMM-01..05`, `QA-E4-06`)** | [EgresoSecurityAndFlowIT.java](../../backend/src/test/java/com/jafethsoft/treasury/integration/EgresoSecurityAndFlowIT.java#L264-L351), [EgresoConcurrencyIT.java](../../backend/src/test/java/com/jafethsoft/treasury/integration/EgresoConcurrencyIT.java#L239-L337) | **APROBADO** | `PUT`/`PATCH`/`DELETE` sobre `/egresos` y `/egresos/{n}` → `405 method-not-allowed` + `Allow`; motivos inválidos incluyendo **`"  1234  "` sin mocks**, `501` chars, `\n` y `\u0000` → `400`; `999999` → `404`, `0` → `400`; snapshot directo en PostgreSQL probando `100 %` conservación de los `9` campos originales + `estado = ANULADO`, `anulado_por`, `anulado_en >= created_at` (`-05:00`) y `motivo_anulacion`; re-anulación secuencial → `409`; **`8` hilos `ADMIN` concurrentes** → exactamente **`1` `200 OK` + `7` `409 Conflict` + `0` `500`** y `motivo_anulacion` en BD igual al del hilo ganador. |
| 4 | **Concurrencia de consecutivos (`TC-CON-01`, `TC-CON-02`, `TC-CON-04`)** | [EgresoConcurrencyIT.java](../../backend/src/test/java/com/jafethsoft/treasury/integration/EgresoConcurrencyIT.java#L124-L237) | **APROBADO** | `TC-CON-01`: 3 consultas provisionales retornan `1` con `ultimo_numero == 0` en BD. `TC-CON-04`: 2 usuarios ven provisional `1`; `SELLER` crea `#1` (`numeroCambioRespectoProvisional = false`); `ADMIN` recibe `#2` (`numeroCambioRespectoProvisional = true`). `TC-CON-02`: **`20` hilos HTTP simultáneos** (`CountDownLatch`, 4 sesiones) → `20/20` `201 Created`, conjunto exacto `{1..20}`, `0` duplicados/huecos, `Location` exacto, `ultimo_numero == 20`, `COUNT(*) == 20`. |
| 5 | **Límites monetarios, precisión `NUMERIC(14,2)`, `HALF_UP` y letras RAE (`TC-MON-01..02`, `SEC-E4-01`)** | [EgresoSecurityAndFlowIT.java](../../backend/src/test/java/com/jafethsoft/treasury/integration/EgresoSecurityAndFlowIT.java#L353-L416) | **APROBADO** | Rechazos `400`: `-100.00`, `0.00`, `999`, `999.99`, `1500.555`, `1000000000000.00`, `1e50000000` (`SEC-E4-01`), `"   "`, `\u3000`, `\u0000`, `\n` y JSON mal formado (`malformed-request`). Válidos: `1000.00`, `1000.01`, `1500.49`, `1500.50`, `1002.50` (`HALF_UP` → `1003` `"$ 1.003"` != `HALF_EVEN`) con verificación directa `SELECT valor FROM caja_menor` (`scale == 2` intacto) y `letras` RAE exactas. |
| 6 | **Filtros `America/Bogota`, medianoche, totales activos, paginación y `sort` (`TC-MON-03`)** | [EgresoSecurityAndFlowIT.java](../../backend/src/test/java/com/jafethsoft/treasury/integration/EgresoSecurityAndFlowIT.java#L418-L551) | **APROBADO** | `MutableTestClock` en `2026-11-27T23:30:00-05:00` (`28 nov 04:30Z`) vs `2026-11-28T00:15:00-05:00` (restaurado en `finally`): partición diaria exacta en `-05:00`, `totalValorActivoVisual`/`Formateado` excluyendo anulados (`$ 2.001` día 27, `$ 4.000` día 28, `$ 6.001` activos, `$ 0` anulados), los `6` `sort` de whitelist, paginación `size=1`/`totalPages=3`, y `8` rechazos `400` (`fechaDesde > fechaHasta`, años `1899`/`10000`, `page=-1`, `size=0/101`, `estado=INVALIDO`, `numero=0`). |
| 7 | **Seguridad HTTP (`TC-SEC-01/02/03/07`) e higiene RFC 9457** | [EgresoSecurityAndFlowIT.java](../../backend/src/test/java/com/jafethsoft/treasury/integration/EgresoSecurityAndFlowIT.java#L553-L655) | **APROBADO** | CSRF obligatorio en ambos `POST` (`403 access-denied`); escape `LIKE` (`100%_REAL\TEST`) sin falsos positivos contra señuelo (`1000XREALXTEST`); SQLi `' OR 1=1 --` (`200`, `0` filas); `%00` (`400 validation-error`, nunca `500`); SQLi en `sort` (`400`); XSS literal + `X-Content-Type-Options: nosniff`; higiene RFC 9457 (`application/problem+json`, `Cache-Control: no-store`, `timestamp` `-05:00`, `correlationId`, `0` stack traces / `SELECT` / `SQLSTATE`) verificada en `400`, `401`, `403`, `404`, `405` y `409`. |
| 8 | **Evidencia de ejecución en disco e integridad de alcance** | `backend/target/failsafe-reports/failsafe-summary.xml`, `EgresoConcurrencyIT.txt`, `EgresoSecurityAndFlowIT.txt`, `CajaMenorPersistenceIT.txt` y `21` suites Surefire | **APROBADO** | **Surefire: `280/280` OK.** **Failsafe (`11` suites): `42/42` OK** (`EgresoConcurrencyIT` `3/3` `3.409 s`, `EgresoSecurityAndFlowIT` `5/5` `4.520 s`, `CajaMenorPersistenceIT` `5/5` `1.473 s` + `29/29` `auth`/`shared`). **Total: `322/322` OK.** `0` cambios en `src/main/**`, `pom.xml`, `database/`, `legacy-vbnet/` (SHA-256 `jafeth.mdb` intacto). |

### 16.2 Bitácora de Hallazgos (`E4.3`) y Verificación de `QA-E4-06`

- **Hallazgos nuevos en `E4.3`:** **`0` Críticos, `0` Altos, `0` Medios, `0` Bajos**.
- **Verificación formal de `QA-E4-06`:**
  - **Cobertura IT pendiente (`"  1234  "` sin mocks y expulsión inmediata `activo = FALSE` en `GET`/`POST /api/v1/egresos`):** **CERRADA Y VERIFICADA** en [EgresoSecurityAndFlowIT.java](../../backend/src/test/java/com/jafethsoft/treasury/integration/EgresoSecurityAndFlowIT.java#L231-L261) y [L294](../../backend/src/test/java/com/jafethsoft/treasury/integration/EgresoSecurityAndFlowIT.java#L294).
  - **Sub-ítems cosméticos opcionales de `QA-E4-06` (Baja, no bloqueantes — para evaluación en `E4.4`):** (a) `@Size(max = 255/500)` sobre cadena cruda antes de `strip()` en `CrearEgresoRequest`/`AnularEgresoRequest` (más conservador que `"tras trim()"`, sin impacto de seguridad); y (b) redacción de `TreasuryExceptionHandler.java:50` (`"El egreso está siendo procesado..."` también aplicable a contención en `POST /egresos`).

### 16.3 Balance y Dictamen Formal Independiente — Subtarea `E4.3`

- **Balance de hallazgos en `E4.3`:** **`0` Críticos, `0` Altos, `0` Medios, `0` Bajos nuevos** *(sub-ítem de pruebas de `QA-E4-06` cerrado y verificado)*.
- **Evidencia consolidada verificada en disco (`mvn clean verify`, `2026-12-09`, Oracle JDK `21.0.6`, Tomcat `11.0.27` + PostgreSQL `16.3` `jafethsoft_test`):** **`322/322` OK** (`280/280` Surefire + `42/42` Failsafe; `0` fallos, `0` errores, `0` omitidos).
- **Dictamen Formal Independiente (`qa-security`):** **`GO — SUBTAREA E4.3 APROBADA`**.
- **Siguiente paso habilitado:** Commit de `E4.3` consolidado (`6023c93`) y Gate final **`E4.4`** ejecutado en **§17**.

---

## 17. Dictamen Final Consolidado de Salida — Gate `E4` → `E5 / E7` (Subtarea `E4.4`)

**Fecha de auditoría independiente y dictamen consolidado:** `2026-12-09`  
**Rama auditada:** `feat/wave1-e4-backend-treasury` (`E4.1`: `9978342`; `E4.2`: `525e9ae`; `E4.3`: `6023c93` + cierre documental `E4.4`)  
**Rama base verificada:** `main` intacta en `37fedb6`  
**Evidencia consolidada fresca sobre commit `6023c93`:** Ejecución limpia `mvn clean verify` (`2026-12-09`, `BUILD SUCCESS` en `55.075 s`, Oracle JDK `21.0.6`, `UTF-8`, `America/Bogota`, Spring Boot `4.1.3`, Spring Security `7.1.3`, Apache Tomcat `11.0.27`, Hibernate `7.4.15.Final`, Flyway `12.4.0`, PostgreSQL `16.3` `jafethsoft_test`), auditoría fresca de licencias `THIRD-PARTY.txt` + `dependency-tree.txt` (`187` artefactos, `0` AGPL) e inspección independiente en modo solo lectura de `qa-security` (`0` archivos modificados por QA).

### 17.1 Matriz Consolidada de Verificación — Criterios del Gate `E4` → `E5 / E7` (`test-plan.md` §5.2)

| # | Criterio de Salida (`ADR-001`, `ADR-003`, `ADR-007`, `ADR-008`, `DEC-IMPL-17`, `test-plan.md` §5.2) | Alcance Verificado | Resultado Independiente | Evidencia Verificada en Disco |
|---|---|---|---|---|
| 1 | **`mvn clean verify` fresco 100 % verde sobre `6023c93` (Surefire + Failsafe)** | Ejecución limpia en JDK `21.0.6` (`UTF-8`, `America/Bogota`) contra Tomcat `11.0.27` + PostgreSQL `16.3` (`jafethsoft_test`) | **APROBADO (`322/322`)** | `BUILD SUCCESS` (`55.075 s`). **Surefire `280/280`** (`21` suites: `ModularArchitectureTest` `10`, `EgresoDomainTest` `47`, `JdbcEgresoRepositoryAdapterTest` `4`, `EgresoServiceTest` `7`, `TreasuryAuditLoggerTest` `2`, `EgresoControllerWebMvcTest` `6`, `AuthControllerWebMvcTest` `9`, resto `auth`/`shared` `195`). **Failsafe `42/42`** (`failsafe-summary.xml`: `EgresoSecurityAndFlowIT` `5` [`3.155 s`], `EgresoConcurrencyIT` `3` [`2.129 s`], `CajaMenorPersistenceIT` `5` [`1.169 s`], + `29` ITs `auth`/`shared`). `0` fallos, `0` errores, `0` omitidos, `0` mocks en ITs, `0` `Thread.sleep`. |
| 2 | **Matriz RBAC completa y expulsión inmediata (`TC-RBAC-01..04`, `TC-SEC-01`)** | 4 identidades (Anónimo, `02 CONTADOR`, `03 VENDEDOR`, `01 ADMINISTRADOR`) × 5 endpoints `/api/v1/egresos/**` + `must_change_password = true` + `activo = FALSE` | **APROBADO** | `EgresoControllerWebMvcTest` (`6/6`) y `EgresoSecurityAndFlowIT` (`L124-262`: `401` anónimo, `403` Contador crear/anular, `403` Vendedor anular, `403 password-change-required` en 5 endpoints + desbloqueo, `401` + `JSESSIONID=; Max-Age=0` ante `activo = FALSE` en `GET`, sesión hermana y `POST`). |
| 3 | **Inmutabilidad estructural, trigger `V2` y anulación auditada exclusiva `ADMIN` (`TC-IMM-01..05`)** | `0` endpoints `PUT`/`PATCH`/`DELETE`, conservación `9/9` campos originales en PG, motivo `5..500` chars tras `strip()`, `404` inexistente, `409` en re-anulación secuencial y concurrente (`8` hilos) | **APROBADO** | `CajaMenorPersistenceIT` (`5/5`, trigger `SQLSTATE 23514`), `EgresoServiceTest` (`7/7`), `EgresoControllerWebMvcTest` (`6/6`), `EgresoSecurityAndFlowIT` (`L264-351`: `405` + `Allow`, `"  1234  "` sin mocks `400`, diff directo PG `9/9` columnas), `EgresoConcurrencyIT` (`L239-337`: `8` hilos `ADMIN` → `1` `200 OK` + `7` `409 Conflict` + `0` `500`). |
| 4 | **Concurrencia HTTP real de consecutivos y mínimo `$1.000` COP (`TC-CON-01/02/04`, `TC-MON-01..03`)** | Provisional sin reserva, cambio provisional vs definitivo, `20` hilos HTTP simultáneos, `NUMERIC(14,2)` intacto vs `HALF_UP`, letras RAE, `America/Bogota` medianoche y anti-DoS `SEC-E4-01` | **APROBADO** | `EgresoConcurrencyIT` (`L124-237`: `20/20` `201 Created`, conjunto `{1..20}`, `0` duplicados/huecos, `ultimo_numero == 20`), `EgresoSecurityAndFlowIT` (`L353-551`: `1002.50 -> 1003`, `SELECT valor` escala `2`, `1e50000000` → `400`, borde `23:30-05:00` vs `00:15-05:00`, `6` `sort` whitelist). |
| 5 | **Seguridad HTTP, SQL parametrizado, ArchUnit (`AUD-E3-05`) y contrato OpenAPI (`TC-SEC-02/03/06/07`)** | CSRF obligatorio en `POST`, `JdbcClient` parametrizado, escape `ILIKE`, `%00` → `400`, XSS literal + `nosniff`, RFC 9457 sin fugas, `Cache-Control: no-store`, `10/10` reglas ArchUnit sin `allowEmptyShould(true)` | **APROBADO (`AUD-E3-05` CERRADO)** | `ModularArchitectureTest` (`10/10` [`1.962 s`], `0` `.allowEmptyShould(true)`), `TreasuryAuditLoggerTest` (`2/2`), `EgresoControllerWebMvcTest` (`409` `CannotAcquireLockException` sin fuga SQL), `EgresoSecurityAndFlowIT` (`L553-655`). |
| 6 | **Licencias y árbol de dependencias (`TC-SEC-08`)** | Auditoría fresca `2026-12-09` con `license-maven-plugin:2.6.0:add-third-party` y `mvn -o dependency:tree` (`backend/pom.xml` intacto desde `E3.1`) | **APROBADO (`0` AGPL)** | `backend/target/license-audit/THIRD-PARTY.txt` y `dependency-tree.txt`: **`187` artefactos**, **`0` AGPL**, **`0` `itext`/`lowagie`** (`Spring Boot 4.1.3`, `Spring Security 7.1.3`, `Hibernate 7.4.15.Final`, `Flyway 12.4.0`, `PG JDBC 42.7.14`, `JasperReports 7.1.1` + `OpenPDF 3.0.5.jaspersoft.1` [`MPL-2.0 OR LGPL-2.1+`], `bcprov-jdk18on:1.87` MIT-equivalente, `ArchUnit 1.5.1`, `PDFBox 3.0.8`). |
| 7 | **Integridad de alcance, secretos, legado y documentación transversal** | `46` archivos en `37fedb6..6023c93` estrictamente en `backend/` y `documentation/`; `0` secretos; `module-treasury.md` (`DOC-E4-05`), `regression-matrix.md`, `test-plan.md`, `security-findings.md` | **APROBADO (`DOC-E4-05` CERRADO)** | `0` cambios en `pom.xml`, `database/`, `legacy-vbnet/`, `frontend/`, `reports/`; `0` secretos en `backend/src/main/**`; SHA-256 `legacy-vbnet/jafeth.mdb` = `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`; `DOC-E4-05` verificado cerrado en `module-treasury.md`. |

---

### 17.2 Bitácora Consolidada de Hallazgos Cerrados en Etapa `E4` (`8` Ítems + Cobertura IT `QA-E4-06`)

| ID | Severidad Original | Subtarea de Detección / Cierre | Evidencia Verificada en Código / Documentación | Prueba y Validación Independiente | Estado Final |
|---|---|---|---|---|---|
| **`QA-E4-01`** *(preexistente `E3`)* | **Alta** *(build CI)* | `E4.1` R1 → `E4.1` R2 (`9978342`) | [AuthControllerWebMvcTest.java](../../backend/src/test/java/com/jafethsoft/auth/web/AuthControllerWebMvcTest.java#L83-L87), [L440-L447](../../backend/src/test/java/com/jafethsoft/auth/web/AuthControllerWebMvcTest.java#L440-L447): `FixedClockTestConfig` (`Clock.fixed`) + `SESSION_LAST_ACCESSED_AT_ATTR` coherente; `0` cambios en `auth/src/main/**`. | `AuthControllerWebMvcTest` **`9/9` OK**; `mvn clean verify` `322/322` OK (§14.4). | **CERRADO Y VERIFICADO** |
| **`SEC-E4-01`** | **Media** *(Alta en `E4.2`)* | `E4.1` R1 → `E4.1` R2 (`9978342`) | [NuevoEgresoData.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/NuevoEgresoData.java#L44-L60) y [EgresoService.java](../../backend/src/main/java/com/jafethsoft/treasury/application/EgresoService.java#L188-L204): `compareTo(MIN_VALOR)`/`compareTo(MAX_VALOR)` antes de `setScale(2, UNNECESSARY)` (anti-DoS CWE-400). | `EgresoDomainTest` (`47/47`), `EgresoServiceTest` (`7/7`), `EgresoControllerWebMvcTest` (`6/6`), `EgresoSecurityAndFlowIT` (`1e50000000` → `400`). | **CERRADO Y VERIFICADO** |
| **`QA-E4-02`** | **Media** | `E4.1` R1 → `E4.1` R2 (`9978342`) | [AnulacionInfo.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/AnulacionInfo.java#L14-L52) y [JdbcEgresoRepositoryAdapter.java](../../backend/src/main/java/com/jafethsoft/treasury/infrastructure/persistence/JdbcEgresoRepositoryAdapter.java#L266): `MIN_MOTIVO_LENGTH = 5` tras `isISOControl` y `strip()`. | `EgresoDomainTest`, `JdbcEgresoRepositoryAdapterTest`, `EgresoServiceTest`, `EgresoSecurityAndFlowIT` (`"1234"`, `"  1234  "` → `400`). | **CERRADO Y VERIFICADO** |
| **`SEC-E4-02`** | **Media** | `E4.1` R1 → `E4.1` R2 (`9978342`) | [EgresoFiltro.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/EgresoFiltro.java#L30-L43): rechazo `Character.isISOControl` (`\u0000`) antes de `strip()` y tope `255` chars. | `EgresoDomainTest`, `EgresoControllerWebMvcTest`, `EgresoSecurityAndFlowIT` (`?nombre=test%00null` → `400`, nunca `500`). | **CERRADO Y VERIFICADO** |
| **`QA-E4-03`** | **Baja** | `E4.1` R1 → `E4.1` R2 (`9978342`) | Uso uniforme de `strip()` (`0` `.trim()` residuales en `treasury.domain` y `EgresoService`). | `EgresoDomainTest`, `JdbcEgresoRepositoryAdapterTest`, `EgresoSecurityAndFlowIT` (`\u3000`, `\u2003`). | **CERRADO Y VERIFICADO** |
| **`QA-E4-04`** | **Baja** | `E4.1` R1 → `E4.1` R2 (`9978342`) | [EgresoFiltro.java](../../backend/src/main/java/com/jafethsoft/treasury/domain/EgresoFiltro.java#L23-L24), [L44-L53](../../backend/src/main/java/com/jafethsoft/treasury/domain/EgresoFiltro.java#L44-L53) (`[1900, 9999]`) y [JdbcEgresoRepositoryAdapter.java](../../backend/src/main/java/com/jafethsoft/treasury/infrastructure/persistence/JdbcEgresoRepositoryAdapter.java#L278-L290) (`computeTotalPages` sin overflow). | `EgresoDomainTest`, `JdbcEgresoRepositoryAdapterTest` (`4/4`), `EgresoSecurityAndFlowIT` (`1899`/`10000` → `400`). | **CERRADO Y VERIFICADO** |
| **`AUD-E3-05`** *(heredado `E3`)* | **Baja** | `E3.4` → **`E4.2` (`525e9ae`)** | [ModularArchitectureTest.java](../../backend/src/test/java/com/jafethsoft/architecture/ModularArchitectureTest.java): `10` reglas activas (`shared`, `..domain..`, `..application..`, `..web..`, `auth` ↛ `treasury`/`reporting`, `treasury` ↛ `auth.infrastructure`/`auth.web`, `treasury.domain` ↛ `auth`, `@RestController`, `@Autowired`, ciclos) con `0` `.allowEmptyShould(true)`. | `ModularArchitectureTest`: **`10/10` OK** (`1.962 s` en corrida fresca `6023c93`). | **CERRADO Y VERIFICADO** |
| **`DOC-E4-05`** | **Baja** *(Doc)* | `E4.2` → **Verificado `E4.4`** | [module-treasury.md](../implementation/module-treasury.md#L5), [L103-L140](../implementation/module-treasury.md#L103-L140): sincronizado con corridas reales `E4.2` (`314/314`), `E4.3` (`322/322`) y `E4.4` (`322/322`), `EgresoControllerWebMvcTest` (`6/6`), `EgresoSecurityAndFlowIT` (`5/5`) y `EgresoConcurrencyIT` (`3/3`). | Inspección directa en disco de `qa-security` en `E4.4` confirmando concordancia 1:1 con código y reportes. | **CERRADO Y VERIFICADO EN `E4.4`** |
| **`QA-E4-06` (cobertura IT)** | **Baja** | `E4.2` → **`E4.3` (`6023c93`)** | [EgresoSecurityAndFlowIT.java](../../backend/src/test/java/com/jafethsoft/treasury/integration/EgresoSecurityAndFlowIT.java#L231-L261), [L294](../../backend/src/test/java/com/jafethsoft/treasury/integration/EgresoSecurityAndFlowIT.java#L294): rechazo `400` de `"  1234  "` sin mocks y expulsión inmediata `401` + `Max-Age=0` ante `activo = FALSE` en `GET`, sesión hermana y `POST`. | `EgresoSecurityAndFlowIT`: **`5/5` OK** (`3.155 s` en corrida fresca `6023c93`). *(Sub-ítems cosméticos opcionales conservados en §17.3.)* | **CERRADO (cobertura IT) — cosmético en §17.3** |

---

### 17.3 Balance Consolidado de la Etapa `E4` y Elementos Diferidos / Riesgos Aceptados (NO Cerrados)

- **Balance acumulado de Etapa `E4` (`E4.1`–`E4.4`):**
  - **Críticos abiertos:** **0**
  - **Altos abiertos:** **0** *(1 preexistente de `E3` detectado y cerrado: `QA-E4-01`)*
  - **Medios abiertos:** **0** *(3 detectados y cerrados: `SEC-E4-01`, `QA-E4-02`, `SEC-E4-02`)*
  - **Bajos cerrados en `E4`:** **5** (`QA-E4-03`, `QA-E4-04`, `AUD-E3-05`, `DOC-E4-05`, más cobertura IT de `QA-E4-06`)
- **Elementos explícitamente diferidos y riesgos aceptados (conservan estado abierto / diferido hacia su etapa destino; NO se declaran cerrados):**

| ID / Concepto | Severidad / Tipo | Etapa Destino | Estado Real (Conservado) |
|---|---|---|---|
| **`QA-E4-06` (sub-ítems cosméticos opcionales)** — `@Size(max=255/500)` crudo antes de `strip()` y redacción `"El egreso..."` en `TreasuryExceptionHandler:50` | Baja *(cosmético)* | **Backlog** | **Aceptado sin impacto funcional ni de seguridad** *(cobertura IT ya cerrada en `E4.3`)* |
| **`AUD-E3-03(a)`** — Esquema `security` AND compuesto en Swagger para `POST` (`auth` y `treasury`) | Baja *(cosmético OpenAPI)* | **`E6` / Backlog** | **Diferido** *(contrato autoritativo es `wave1-openapi-contract.md`; runtime exige cookie + CSRF obligatoriamente; sub-ítem `(c)` `@Content ProblemDetail` cumplido en `treasury`)* |
| **`QA-E2-04`** — Reglas gramaticales para sufijos monetarios alternos en `NumberToWordsService` / `PD-05` | Baja *(heredado `E2`)* | **`E5`** | **Abierto en backlog para `E5`** |
| **`SEC-E3-10` (rate limit en `change-password`)** | Baja *(heredado `E3`)* | **`E8`** | **Diferido a `E8`** *(mitigado por sesión activa + CSRF + `Argon2id`)* |
| **Limitación F — SCA / escaneo automatizado de CVEs en dependencias Maven** | Riesgo aceptado | **`E8`** | **Diferido a `E8`** *(versiones activas al día: Boot `4.1.3`, Security `7.1.3`, Hibernate `7.4.15.Final`, PG JDBC `42.7.14`, BC `1.87`)* |
| **`SEC-E1-03`** (rol runtime BD sin `DELETE`/`TRUNCATE` en producción) y **sub-ítem CI Docker de `QA-E1-05`** | Baja *(heredado `E1`)* | **`E8`** | **Abiertos en seguimiento para `E8`** |
| **`AUD-E3-04`** (redundancia menor `SpaCsrfTokenRequestHandler`/`CsrfCookieFilter`) y **`RateLimitExceededException`** sin invocación (`AUD-E3-06`) | Baja *(cosmético)* | **Backlog** | **Aceptado sin impacto de seguridad** |
| **Sesiones HTTP y rate limiter en memoria (`ADR-010`, `DEC-IMPL-14`)** | Limitación arquitectónica Ola 1 | **Producción multi-instancia** | **Aceptada para monolito instancia única en Ola 1** *(sin Redis)* |
| **Revocación inmediata ante cambio de rol (`perfil_id`)** | Nota preventiva | **Ola 2** *(admin usuarios)* | **Trazada para Ola 2** *(`ActiveUserSessionRegistry.revokeAllSessions` ya listo)* |

---

### 17.4 Dictamen Formal Consolidado de Salida — Gate `E4` → `E5 / E7`

- **Dictamen Formal Consolidado (`qa-security` — Subtarea `E4.4`):** **`GO — ETAPA E4 APROBADA PARA CIERRE FORMAL`**.
- **Alcance certificado:** Todos los criterios del Gate `E4 → E5/E7` (`test-plan.md` §5.2) han sido verificados con evidencia objetiva y reproducible sobre commit `6023c93` (`322/322` OK en Tomcat `11.0.27` + PostgreSQL `16.3`, `10/10` ArchUnit, `187` dependencias `0` AGPL, `0` secretos, SHA-256 `legacy-vbnet/jafeth.mdb` intacto, `0` hallazgos Críticos/Altos/Medios abiertos).
- **Estado de autorización:** Listo para consolidar el commit documental final de `E4.4` en `feat/wave1-e4-backend-treasury` (sincronizando los `9` documentos de cierre: `security-findings.md` §17, `regression-matrix.md`, `test-plan.md`, `module-treasury.md`, `progress.md`, `implementation-plan.md`, `testing-strategy.md`, `wave1-openapi-contract.md` y `target-architecture.md`) y presentar al propietario para autorización expresa del `merge --no-ff` de `E4` a `main` y habilitación posterior de **`E5` (`reporting` / `recibo_egreso.jrxml`)** y **`E6`/`E7` (`frontend`)**.

---

## 18. Auditoría Independiente QA y Seguridad — Subtarea `E5.1` (`recibo_egreso.jrxml` y Font Extensions)

**Fecha:** 2026-12-09  
**Rama:** `feat/wave1-e5-backend-reporting` (creada desde `main` `1da8bdb`)  
**Alcance auditado:** `reports/templates/recibo_egreso.jrxml`, `reports/fonts/jasperreports_extension.properties`, `reports/fonts/fonts.xml`, `reports/fonts/liberation/*.ttf`, `reports/fonts/LICENSE-*.txt`, `reports/fonts/COPYING-GPL2.txt`, `backend/pom.xml` (`<resources>`), `backend/src/test/java/com/jafethsoft/reporting/ReciboEgresoTemplateTest.java`.

### 18.1 Matriz de Verificación

| # | Criterio | Estado | Evidencia |
|---|---|---|---|
| 1 | **Seguridad y desacoplamiento JRXML** | **CUMPLE** | 0 `<queryString>` SQL (`compiledTemplate.getQuery() == null`); 0 datos del emisor hardcodeados (`P_EMISOR_*` + `P_MOSTRAR_DATOS_EMISOR`); 18/18 `textField` con `markup="none"` y `blankWhenNull="true"`; 4/4 campos largos con `textAdjust="StretchHeight"`; 2/2 imágenes con `onErrorType="Blank"` y `usingCache="true"` en `<background>`. |
| 2 | **Integridad antifraude en anulados** | **CUMPLE** | `<background>` (`P_MARCA_AGUA_IMAGE`), Sub-banda 1 (`DOCUMENTO ANULADO`) y Sub-banda 6 (`INFORMACIÓN DE ANULACIÓN`: `Usuario`, `Fecha`, `Hora`, `Motivo`) controlados por `Boolean.TRUE.equals($F{anulado})`, ocupando `0 pt` en `ACTIVO`. |
| 3 | **Font Extensions y licencias (`0` AGPL)** | **CUMPLE** | `jasperreports_extension.properties` en raíz de classpath + `fonts/fonts.xml` con `Liberation Sans` v2.1.5 (**SIL OFL 1.1**) y `Liberation Sans Narrow` v1.07.6 (**GPL-2.0 con Red Hat Font Exception §1(a)** que exime documentos PDF incrustados; **0 AGPL**). `Identity-H` + `pdfEmbedded="true"` verificados con PDFBox (`100 %` fuentes `LiberationSans*` embebidas, `0` `Helvetica`). |
| 4 | **Higiene, alcance y legado** | **CUMPLE** | `backend/pom.xml` añade únicamente `<resources>` de fuente única (`0` dependencias Maven nuevas); `0` secretos; `legacy-vbnet/jafeth.mdb` SHA-256 intacto (`3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`); `ReciboEgresoTemplateTest` (`3/3`), `ModularArchitectureTest` (`10/10`) y `StackCompatibilitySmokeTest` (`2/2`) = **`15/15` OK** (`8.485 s`). |

### 18.2 Hallazgos de `E5.1` (Todos Remediados Inmediatamente)

| ID | Severidad | Hallazgo | Estado |
|---|---|---|---|
| `QA-E5.1-01` | Baja | `<element kind="image">` en `<background>` consumía `InputStream` sin `usingCache="true"`, riesgoso si un recibo anulado superara 1 página. | **CERRADO** (`usingCache="true"` añadido en `recibo_egreso.jrxml:35`). |
| `QA-E5.1-02` | Baja | El test `ACTIVO` enviaba `watermarkStream = null` y el test `ANULADO` no asertaba `getNumberOfPages()`. | **CERRADO** (`ReciboEgresoTemplateTest` ahora pasa `watermarkStream` no nulo en `ACTIVO` verificando supresión estricta `countImages == 0`, y aserta `getNumberOfPages() == 1` en `ANULADO`). |
| `QA-E5.1-03` | Baja | Dirección/ciudad de prueba en `ReciboEgresoTemplateTest` coincidían con texto legacy en lugar de placeholders sintéticos. | **CERRADO** (reemplazados por `CALLE DEMO 123` y `CIUDAD DEMO`). |

### 18.3 Dictamen Formal Independiente — Subtarea `E5.1`

- **Dictamen (`qa-security`):** **`GO — SUBTAREA E5.1 APROBADA`** (`0` Críticos, `0` Altos, `0` Medios, `3/3` Bajos remediados y verificados con `15/15` OK).
- **Observaciones trazadas para `E5.2`/`E5.3`:** Probar payloads con caracteres de marcado (`<b>...</b>`) confirmando `markup="none"`, logo corrupto validando `onErrorType="Blank"`, y verificación de los 8 `.ttf` en classpath; evaluar en `E5.3` ajuste visual del alto de la caja de valor COP cuando `beneficiarioNombre` crezca a múltiples líneas.

---

## 19. Auditoría Independiente QA y Seguridad — Subtarea `E5.2` (`ReciboEgresoPdfService`, `configuracion_empresa` y Endpoint PDF)

**Fecha:** 2026-12-09  
**Rama:** `feat/wave1-e5-backend-reporting` (sobre commit `84f995f` de `E5.1`)  
**Alcance auditado:** `reporting.domain.*` (`6`), `reporting.application.ReciboEgresoPdfService`, `reporting.infrastructure.persistence.JdbcCompanyConfigRepository`, `reporting.infrastructure.jasper.{JasperTemplateRegistry,WatermarkImageFactory,JasperReciboEgresoRenderer}`, `reporting.web.{ReciboEgresoPdfController,ReportingExceptionHandler}`, `auth.config.SecurityConfig` (`DEC-IMPL-18`), `ModularArchitectureTest` (`13` reglas), `ReciboEgresoPdfServiceTest`, `JasperReciboEgresoRendererTest`, `ReciboEgresoPdfControllerWebMvcTest`, `CompanyConfigPersistenceIT`.

### 19.1 Matriz de Verificación

| # | Criterio | Estado | Evidencia |
|---|---|---|---|
| 1 | **Pureza de `reporting.domain` y ArchUnit** | **CUMPLE** | 6/6 tipos de `reporting.domain` 100 % Java puro (0 Spring, JPA, JasperReports, `auth`, `treasury`), copia defensiva en `PdfDocumentResult`; `ModularArchitectureTest` **`13/13` OK** (`0` `.allowEmptyShould(true)`, `0` ciclos). |
| 2 | **RBAC 3 roles y `must_change_password`** | **CUMPLE** | `@PreAuthorize("hasAnyRole('ADMIN','ACCOUNTANT','SELLER')")` en `ReciboEgresoPdfController`; cubierto por `MustChangePasswordGuardFilter` (`403 password-change-required`); anónimo `401`; verificado en `ReciboEgresoPdfControllerWebMvcTest` (`4/4`). |
| 3 | **Cabeceras `DEC-IMPL-18` sin debilitar `DENY`** | **CUMPLE** | `PathPatternRequestMatcher` (`GET /api/v1/egresos/{numero}/pdf`) + `DelegatingRequestMatcherHeaderWriter` emite `X-Frame-Options: SAMEORIGIN` y `CSP: default-src 'none'; frame-ancestors 'self'` exclusivamente en el endpoint PDF, preservando `X-Frame-Options: DENY` vía `NegatedRequestMatcher` en el resto de la API. |
| 4 | **Anti-Path-Traversal, `<queryString>`, `filename` y `markup="none"`** | **CUMPLE** | `logoPath` restringido a `classpath:reports/assets/<archivo>` (`^[a-zA-Z0-9._-]+\\.(png|jpg|jpeg)$`, sin `..`); `JasperTemplateRegistry` prohíbe `<queryString>`; `filename` construido desde `Long > 0` de dominio; `16/16` `textField` con `markup="none"`. |
| 5 | **RFC 9457 sin fuga interna** | **CUMPLE** | `ReportingExceptionHandler` (`@Order(HIGHEST_PRECEDENCE)`) responde `500 application/problem+json` con `correlationId`, `Cache-Control: no-store` y cero detalles de `JRException`/stack trace. |
| 6 | **Integridad funcional y regresión** | **CUMPLE** | Sin `@Transactional` durante renderizado PDF, `MoneyFormatter` (`HALF_UP`), `America/Bogota` bajo JVM en `UTC`, compilación única *fail-fast*, marca de agua PNG con `Liberation Sans Bold` embebida solo en `ANULADO`; `mvn clean verify` **`340/340` OK** (`297` Surefire + `43` Failsafe en PG `16.3`, `57.552 s`), `0` nuevas deps Maven, `0` migraciones BD, SHA-256 `jafeth.mdb` intacto. |

### 19.2 Hallazgos de `E5.2` (Todos Remediados Inmediatamente)

| ID | Severidad | Hallazgo | Estado |
|---|---|---|---|
| `QA-E5.2-01` | Baja | `WatermarkImageFactory` usaba `toUpperCase()` con locale por defecto y devolvía referencia directa al `byte[]` cacheado en `getWatermarkBytes`. | **CERRADO** (`Locale.ROOT` y copia defensiva `Arrays.copyOf` aplicados y verificados). |
| `QA-E5.2-02` | Baja | `openSafeClasspathLogo` admitía nombres sin restricción explícita de extensión de imagen. | **CERRADO** (patrón endurecido a `^[a-zA-Z0-9._-]+\\.(png|jpg|jpeg)$` case-insensitive + rechazo `..`). |

### 19.3 Dictamen Formal Independiente — Subtarea `E5.2`

- **Dictamen (`qa-security`):** **`GO — SUBTAREA E5.2 APROBADA`** (`0` Críticos, `0` Altos, `0` Medios; `2/2` Bajos de endurecimiento remediados y verificados).
- **Notas trazadas para `E5.3`:** Suite E2E `ReciboEgresoPdfIT` sobre Tomcat 11 + PG `16.3` + PDFBox (3 roles, `activo=false`, `must_change_password`, CWE-436 `%XX`, `SAMEORIGIN`+`CSP` vs `DENY` en `/egresos` y `/me`, `ACTIVO` vs `ANULADO` con redondeo `HALF_UP` y textos largos, concurrencia multi-hilo, inspección visual y auditoría fresca de licencias `THIRD-PARTY.txt`). Nota para `E6`: evaluar exponer `Content-Disposition` en CORS solo si el frontend hiciera `fetch` cross-origin (en proxy *same-origin* no se requiere).

---

## 20. Auditoría Independiente Consolidada QA y Seguridad — Subtarea `E5.3` y Gate `E5 → E7/E8`

**Fecha:** 2026-12-10  
**Rama auditada:** `feat/wave1-e5-backend-reporting` (`E5.1`: `84f995f`, `E5.2`: `acd42a7`, `E5.3`: `ReciboEgresoPdfIT.java`)  
**Modalidad:** Auditoría independiente `qa-security` en modo solo lectura (`0` archivos modificados por QA).

### 20.1 Matriz Consolidada de Verificación (`test-plan.md` §5.2)

| # | Criterio del Gate `E5 → E7/E8` | Resultado | Evidencia Verificada |
|---|---|---|---|
| 1 | **Cobertura E2E `TC-PDF-01..04` (`ACTIVO`/`ANULADO`, texto, visual 150 DPI, `HALF_UP`, `America/Bogota`, UTF-8 largos, fuentes, peso)** | **APROBADO** | `ReciboEgresoPdfIT` (`5/5` OK en `4.313 s`, `0` mocks, `0` `Thread.sleep`): `ACTIVO` (`1002.50` intacto en BD, `$ 1.003` `HALF_UP`, `America/Bogota` con JVM en `UTC`, `1` página, `< 150 KB`, `0` imágenes, `0` px rojos `#B91C1C` en encabezado izquierdo); `ANULADO` (franja `#B91C1C` `> 5 000` px a 150 DPI, marca de agua diagonal `> 5 000` px tintados + `countImages >= 1`, `INFORMACIÓN DE ANULACIÓN`, textos largos UTF-8, `1` página, `< 150 KB`); `100 %` fuentes `LiberationSans`/`LiberationSansNarrow` embebidas (`0` `Helvetica`). |
| 2 | **Seguridad E2E (RBAC 3 roles, anónimo, `must_change_password` + CWE-436, `activo=false`, CSRF, `DEC-IMPL-18`, negativos/path traversal)** | **APROBADO** | CSRF `403` en `POST`; anónimo `401`; `must_change_password` `403` + `/%61pi/v1/egresos/{n}/pdf` (`400`/`403` CWE-436); 3 roles `200` (`inline`/`attachment`, `no-store`, `no-cache`, `nosniff`, `no-referrer`, `SAMEORIGIN`, `CSP: default-src 'none'; frame-ancestors 'self'`), mientras `/api/v1/egresos` y `/api/v1/auth/me` conservan `DENY` sin CSP PDF; `activo=false` → `401` + `Max-Age=0`; `0`/`-5`/`abc` (`400`), `999999` (`404`) y `..%2Fetc%2Fpasswd` (`400`/`404`) sin fuga interna. |
| 3 | **Concurrencia multi-hilo sobre cachés de plantilla y marca de agua** | **APROBADO** | `12` hilos simultáneos (`CountDownLatch`, HikariCP `max=15`) alternando recibos `ACTIVO` y `ANULADO` entre los 3 roles → `12/12` `200 OK`, `%PDF-`, `1` página, sin contaminación cruzada ni errores. |
| 4 | **Arquitectura modular y plantilla JRXML (`E5.1`–`E5.2`)** | **APROBADO** | `ModularArchitectureTest` **`13/13` OK** (`0` `.allowEmptyShould(true)`, `0` ciclos); `recibo_egreso.jrxml` sin `<queryString>`, `markup="none"`, `usingCache="true"` en `<background>`. |
| 5 | **Licencias (`THIRD-PARTY.txt` + `dependency-tree.txt` + `reports/fonts/`)** | **APROBADO** | **`187` artefactos**, **`0` AGPL**, **`0` `itext`/`lowagie`** (`JasperReports 7.1.1` LGPL, `OpenPDF 3.0.5.jaspersoft.1` MPL-2.0/LGPL-2.1+, `PDFBox 3.0.8` Apache-2.0 `test`; `Liberation Sans` v2.1.5 SIL OFL 1.1; `Liberation Sans Narrow` v1.07.6 GPL-2.0 con Red Hat Font Exception §1(a)). |
| 6 | **Ejecución global `mvn clean verify` e integridad de legado** | **APROBADO** | **`345/345` OK** (`297` Surefire + `48` Failsafe en Tomcat `11.0.27` + PostgreSQL `16.3`, `01:03 min`); `legacy-vbnet/jafeth.mdb` SHA-256 intacto (`3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`); `0` nuevas dependencias Maven, `0` migraciones BD. |

### 20.2 Balance de Hallazgos y Elementos Diferidos

- **Hallazgos nuevos en `E5.3`:** **`0`** (`0` Críticos, `0` Altos, `0` Medios, `0` Bajos). Los `5` Bajos detectados en `E5.1` (`QA-E5.1-01..03`) y `E5.2` (`QA-E5.2-01..02`) fueron remediados y verificados.
- **Elementos explícitamente diferidos (NO cerrados):** `PD-03` (`TC-PDF-05`, ajuste estético final contra muestra física/logo oficial en `E8`), `QA-E2-04` (`NumberToWordsService` sufijos alternos `PD-05`, backlog `E8`/Ola 2), nota CORS `Content-Disposition` (`E6`/`E7` solo si hubiera `fetch` cross-origin), más ítems previos de `E1`–`E4` trazados hacia `E8`/Ola 2.

### 20.3 Dictamen Formal Consolidado de Salida — Gate `E5 → E7/E8`

- **Dictamen de Subtarea `E5.3`:** **`GO — SUBTAREA E5.3 APROBADA`**.
- **Dictamen Final Consolidado (`qa-security`):** **`GO — ETAPA E5 APROBADA PARA CIERRE FORMAL E INTEGRACIÓN`**.
- **Habilitación:** Listo para autorización expresa del propietario para commit de `E5.3` y `merge --no-ff` de `feat/wave1-e5-backend-reporting` a `main`, habilitando `E7` (consumo PDF desde frontend) y `E8` (verificación integral de Ola 1).
