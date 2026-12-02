# Registro Independiente de Hallazgos de Seguridad y QA — JafethSoft Web

**Responsable independiente:** Especialista de QA y Seguridad (`qa-security`)  
**Última actualización:** 2026-12-02  
**Etapa actual:** Ola 1 (Piloto) — **Cierre de Subtarea `E2.1` (Bootstrap Maven, estructura modular y compatibilidad de stack en `feat/wave1-e2-backend-shared`)** *(secciones históricas de `E1` preservadas en §1–§5)*  
**Ramas auditadas:** `feat/wave1-e1-db-env` (`E1`), `feat/wave1-e2-backend-shared` (`E2.1`)  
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
- **Estado:** **Abierto — Backlog no bloqueante (`E2.2`/`E3`)**.

#### `SEC-E2-02` — Posible divergencia de `correlationId` entre log `ERROR` y respuesta `500` si `CorrelationIdFilter` no ejecutó
- **Severidad:** **Baja** *(Observabilidad / Trazabilidad — no bloqueante)*
- **Categoría OWASP / ASVS:** Registro y Trazabilidad de Errores (ASVS §7.2)
- **Artefacto afectado:** [GlobalExceptionHandler.java](../../backend/src/main/java/com/jafethsoft/shared/web/GlobalExceptionHandler.java#L240-L275)
- **Descripción reproducible:**
  1. En `handleGenericException`, la línea 244 llama `resolveCorrelationId(request)` para el log `ERROR` y la línea 247 invoca `buildProblem(...)`, que vuelve a llamar `resolveCorrelationId(request)` en la línea 274.
  2. En el flujo HTTP normal con `CorrelationIdFilter` activo (`@Order(HIGHEST_PRECEDENCE)`), `MDC` y el atributo de `request` ya contienen el ID y ambos valores coinciden (verificado en `GlobalExceptionHandlerTest`). Únicamente si el manejador se invocara sin el filtro (sin MDC ni atributo en `request`), cada llamada generaría un `UUID` distinto, rompiendo la correlación entre el log del servidor y el `ProblemDetail` retornado.
- **Recomendación:** Reutilizar el `correlationId` ya resuelto (pasándolo como parámetro a `buildProblem` o almacenándolo en `request` si estuvo ausente).
- **Estado:** **Abierto — Backlog no bloqueante (`E2.2`/`E3`)**.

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
