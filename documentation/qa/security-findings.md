# Registro Independiente de Hallazgos de Seguridad y QA — JafethSoft Web

**Responsable independiente:** Especialista de QA y Seguridad (`qa-security`)  
**Última actualización:** 2026-12-01  
**Etapa actual:** Ola 1 (Piloto) — Subtarea `E1.3` (Auditoría estática de `E1.1` y `E1.2` + Diseño de suite de verificación `TC-DB-01..06`)  
**Rama auditada:** `feat/wave1-e1-db-env`  
**Referencias vinculantes:**
- [test-plan.md](test-plan.md) (`TC-DB-01` a `TC-DB-06`, §5 Criterios de Bloqueo)
- [postgresql-target-model.md](../architecture/postgresql-target-model.md)
- [decisions.md](../architecture/decisions.md) (`ADR-002`, `ADR-003`, `ADR-007`, `ADR-008`, `ADR-010`, `ADR-011`)
- [local-setup.md](../operations/local-setup.md)

---

## 1. Resumen Ejecutivo — Estado `E1.3`

| Indicador | Resultado Actual (`2026-12-01`) |
|---|---|
| **Auditoría estática de artefactos `E1.1` y `E1.2`** | **APROBADA (5/5 artefactos inspeccionados línea por línea)** |
| **Hallazgos Críticos (Bloqueantes absolutos)** | **0** |
| **Hallazgos Altos (Bloqueantes)** | **0** |
| **Hallazgos Medios** | **1 detectado → 1 remediado en `E1.3`** (`SEC-E1-01`: secretos vacíos en `.env.example` para *fail-fast* real; seguimiento `AdminBootstrapRunner` en `E3`) |
| **Hallazgos Bajos / Seguimiento** | **4 detectados** (`SEC-E1-02` **remediado en `E1.3`**; `SEC-E1-03`, `QA-E1-04`, `QA-E1-05` abiertos para `E2`/`E8`) |
| **Ejecución real de `TC-DB-01..06` en PostgreSQL 16.3 (`jafethsoft_test`)** | **PENDIENTE DE EJECUCIÓN** *(servicio `postgresql-x64-16` activo, requiere aprovisionamiento de `jafethsoft_dev`/`jafethsoft_test` con usuario administrador del propietario)* |
| **Dictamen actual para cierre de Gate `E1` → `E2`** | **NO-GO TEMPORAL** *(bloqueado únicamente por ejecución efectiva pendiente de `TC-DB-01..06` sobre `jafethsoft_test`)* |

> **Regla de integridad QA (*Zero Trust Approval*):** Ningún caso de prueba (`TC-DB-01` a `TC-DB-06`) se declara aprobado ni ejecutado únicamente por inspección estática. El cierre definitivo de `E1` requiere la ejecución efectiva de `V1`, `V2` y [e1_verify_tc_db.sql](../../database/tests/e1_verify_tc_db.sql) sobre `jafethsoft_test` en PostgreSQL `16.3` con salida verificable sin errores.

---

## 2. Alcance Auditado en `E1.3`

| Artefacto | Revisión Estática | Secretos / PII | DDL Destructivo | Alineación Modelo / ADRs |
|---|---|---|---|---|
| [docker-compose.yml](../../docker-compose.yml) | Completada | 0 secretos | Ninguno | Conforme (`127.0.0.1`, `America/Bogota`, `UTF8`, `:?`) |
| [.env.example](../../.env.example) | Completada | 0 secretos reales | N/A | Endurecido tras `SEC-E1-01` (secretos vacíos para *fail-fast*) + nota `QA-E1-04` |
| [local-setup.md](../operations/local-setup.md) | Completada | 0 secretos reales | Ninguno | Endurecido tras `SEC-E1-02` (`\password` interactivo sin historial en texto plano) |
| [V1__init_security_and_company.sql](../../database/migrations/V1__init_security_and_company.sql) | Completada | 0 usuarios/claves/PII | Ninguno | 100% alineado con `ADR-002`, `ADR-003`, `ADR-007`, `ADR-010` |
| [V2__create_caja_menor.sql](../../database/migrations/V2__create_caja_menor.sql) | Completada | 0 secretos/PII | Ninguno | 100% alineado con `ADR-002`, `ADR-003`, `ADR-008` (seguimiento `SEC-E1-03` en `E8`) |

---

## 3. Bitácora de Hallazgos de Seguridad y Calidad

### `SEC-E1-01` — Placeholders `CHANGE_ME_*` no vacíos neutralizaban guardas *fail-fast* de secretos
- **Severidad:** **Media**
- **Categoría OWASP / ASVS:** Gestión de Secretos / Configuración Segura (ASVS §14.1, §2.1)
- **Artefactos afectados:** `.env.example`, `docker-compose.yml` y futuro `AdminBootstrapRunner` (`E3`).
- **Hallazgo:** Valores no vacíos (`CHANGE_ME_*` de 25–37 caracteres) hacían que `${VAR:?...}` en `docker-compose.yml` los aceptara como válidos y podrían superar una validación simple `length >= 12` en `E3`.
- **Remediación aplicada en `E1.3`:** Se dejaron vacías en `.env.example` las 3 variables de secreto (`DB_PASSWORD=`, `TEST_DB_PASSWORD=`, `APP_BOOTSTRAP_ADMIN_PASSWORD=`), activando *fail-fast* real si no se completan localmente. En `E3` (`AdminBootstrapRunner`) se reforzará además el rechazo de valores vacíos o que contengan `CHANGE_ME`.
- **Estado:** **Remediado en plantilla (`E1.3`)** *(seguimiento en `E3` para `AdminBootstrapRunner`)*.

---

### `SEC-E1-02` — Creación de roles PostgreSQL con `PASSWORD '...'` en sesión interactiva `psql`
- **Severidad:** **Baja**
- **Categoría OWASP / ASVS:** Protección de Secretos en Logs e Historial Local (ASVS §7.1)
- **Artefacto afectado:** `documentation/operations/local-setup.md` (§3.2).
- **Hallazgo:** `CREATE ROLE ... PASSWORD '<...>'` en sesión `psql` puede registrar la contraseña en `psql_history` o logs DDL del servidor.
- **Remediación aplicada en `E1.3`:** Actualizada la sección §3.2 de `local-setup.md` para crear roles sin contraseña en DDL y asignar las credenciales de forma interactiva con `\password jafethsoft_dev_user` y `\password jafethsoft_test_user`.
- **Estado:** **Remediado en `E1.3`**.

---

### `SEC-E1-03` — Formalizar segregación de rol runtime sin `DELETE` en producción sobre `caja_menor`
- **Severidad:** **Baja** *(Seguimiento diferido a producción / `E8`)*
- **Artefacto afectado:** `database/migrations/V2__create_caja_menor.sql`.
- **Descripción:** `V2` omite justificadamente trigger `BEFORE DELETE` para permitir limpieza determinista en `jafethsoft_test`. Antes de producción (`E8`), documentar separación entre rol propietario de Flyway y rol runtime de la aplicación (`SELECT, INSERT, UPDATE` únicamente, sin `DELETE`/`TRUNCATE` sobre tablas contables inmutables).
- **Estado:** **Abierto — Seguimiento en `E8`**.

---

### `QA-E1-04` — Colisión potencial de `TEST_DB_PORT=5432` al usar Docker Compose con `--profile test`
- **Severidad:** **Baja**
- **Artefactos afectados:** `.env.example` y `docker-compose.yml`.
- **Descripción:** `.env.example` fija `TEST_DB_PORT=5432` para PostgreSQL `16.3` nativo; al usar Docker Compose `--profile test`, debe cambiarse a `5433` (ya advertido en `.env.example` y `local-setup.md` §5).
- **Estado:** **Abierto — Mitigado documentalmente en `E1`**.

---

### `QA-E1-05` — Mitad YAML de `TC-DB-06` (`clean-disabled`) y fijación de tag Docker en CI
- **Severidad:** **Baja** *(Seguimiento en `E2`)*
- **Descripción:** (1) La verificación de `spring.flyway.clean-disabled: true` en `application*.yml` corresponde a `E2` cuando se cree `backend/`. (2) Recomendar fijar versión menor (`postgres:16.3-alpine` o digest) en pipelines CI.
- **Estado:** **Abierto — Seguimiento obligatorio en `E2`**.

---

## 4. Estado Honesto de Ejecución — Casos `TC-DB-01` a `TC-DB-06` (`E1`)

| Caso | Trazabilidad | Cobertura Automatizada en `database/tests/e1_verify_tc_db.sql` | Estado de Ejecución en `jafethsoft_test` |
|---|---|---|---|
| `TC-DB-01` | `ADR-002`, `TRZ-W1-01..03` | 5 tablas, `UTF8`, `America/Bogota`, `convalidated = TRUE`, 3 perfiles, 1 empresa sin PII, 4 consecutivos temporales, 0 usuarios, 0 egresos | **PENDIENTE DE EJECUCIÓN** |
| `TC-DB-02` | `ADR-008`, `CMP-16` | Rechazo `23514` (`valor = 999.99`, `0`, `-500`, `numero = 0`, `password_hash` espacios); aceptación exacta `1000.00` y `1500.50` | **PENDIENTE DE EJECUCIÓN** |
| `TC-DB-03` | `ADR-007` | Rechazo `23505` en `caja_menor.numero`, `usuarios.codigo` y singleton `configuracion_empresa` (`TRUE` → `23505`, `FALSE` → `23514`) | **PENDIENTE DE EJECUCIÓN** |
| `TC-DB-04` | `ADR-003`, `CMP-07` | Estado inválido, `ANULADO` sin auditoría/motivo vacío, `ACTIVO` con motivo, `anulado_en < created_at`, trigger inmutabilidad 9 campos originales, transición `ACTIVO → ANULADO` y bloqueo `ANULADO → ACTIVO` / re-anulación (`23514`) | **PENDIENTE DE EJECUCIÓN** |
| `TC-DB-05` | `ADR-002`, `ADR-003` | `DELETE` bloqueado (`23503`) en `usuarios` (`created_by`, `anulado_por`) y `perfiles`; `pg_constraint` confirma `0` `CASCADE` y `6/6` `RESTRICT` | **PENDIENTE DE EJECUCIÓN** |
| `TC-DB-06` | `ADR-008`, `CMP-11` | `NUMERIC(14,2)`, 11 `TIMESTAMPTZ`, 4 `BIGINT IDENTITY`, 5 índices operativos de `caja_menor` (incl. parcial + `INCLUDE (valor)`), trigger activo | **PENDIENTE DE EJECUCIÓN** *(parte YAML diferida a `E2`)* |

---

## 5. Procedimiento Seguro para Cierre Definitivo de Gate `E1`

Una vez el propietario ejecute [local-setup.md](../operations/local-setup.md) §3 (comprobación previa y creación no destructiva de `jafethsoft_dev` y `jafethsoft_test`):

```powershell
# 1. Aplicar migraciones V1 y V2 sobre jafethsoft_test (exclusivamente)
& "C:\Program Files\PostgreSQL\16\bin\psql.exe" -h localhost -p 5432 -U jafethsoft_test_user -d jafethsoft_test -v ON_ERROR_STOP=1 -f database\migrations\V1__init_security_and_company.sql
& "C:\Program Files\PostgreSQL\16\bin\psql.exe" -h localhost -p 5432 -U jafethsoft_test_user -d jafethsoft_test -v ON_ERROR_STOP=1 -f database\migrations\V2__create_caja_menor.sql

# 2. Ejecutar verificacion QA/Seguridad independiente TC-DB-01..06 (no destructiva, con ROLLBACK automatico)
& "C:\Program Files\PostgreSQL\16\bin\psql.exe" -h localhost -p 5432 -U jafethsoft_test_user -d jafethsoft_test -v ON_ERROR_STOP=1 -f database\tests\e1_verify_tc_db.sql
```

Al recibir la salida íntegra sin errores de esos comandos, `qa-security` actualizará §4 a **APROBADO CON EVIDENCIA** y liberará formalmente el paso a `E2`.
