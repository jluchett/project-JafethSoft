# Registro Independiente de Hallazgos de Seguridad y QA — JafethSoft Web

**Responsable independiente:** Especialista de QA y Seguridad (`qa-security`)  
**Última actualización:** 2026-12-02  
**Etapa actual:** Ola 1 (Piloto) — **Cierre de Subtarea `E1.3` / Etapa `E1` (Evidencia real ejecutada en PostgreSQL `16.3` sobre `jafethsoft_test`)**  
**Rama auditada:** `feat/wave1-e1-db-env`  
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
