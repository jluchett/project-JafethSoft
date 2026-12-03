# Registro Independiente de Hallazgos de Seguridad y QA — JafethSoft Web

**Responsable independiente:** Especialista de QA y Seguridad (`qa-security`)  
**Última actualización:** 2026-12-03  
**Etapa actual:** Ola 1 (Piloto) — **Cierre Consolidado de Etapa `E2` / Subtarea `E2.4` — Dictamen Final de Gate `E2` → `E3`** (`feat/wave1-e2-backend-shared`: commits `bbf8e60` `E2.1`, `3efcd7d` `E2.2`, `0acbd30` `E2.3`; `main` intacta en `8b0ea52`) *(secciones históricas de `E1`, `E2.1`, `E2.2` y `E2.3` preservadas intactas en §1–§8)*  
**Ramas auditadas:** `feat/wave1-e1-db-env` (`E1`), `feat/wave1-e2-backend-shared` (`E2.1`, `E2.2`, `E2.3`, `E2.4`)  
**Referencias vinculantes:**
- [test-plan.md](test-plan.md) (`TC-DB-01` a `TC-DB-06`, §5 Criterios de Bloqueo)
- [postgresql-target-model.md](../architecture/postgresql-target-model.md)
- [decisions.md](../architecture/decisions.md) (`ADR-002`, `ADR-003`, `ADR-007`, `ADR-008`, `ADR-010`, `ADR-011`)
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
- **Estado:** **Remediado en plantilla (`E1.3`)** *(seguimiento en `E3` para `AdminBootstrapRunner`)*.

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
- **Estado:** **Abierto — Seguimiento obligatorio en `E2`**.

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
