# Registro de Avance y Trazabilidad de Implementación — Ola 1 (Piloto)

**Coordinador:** Arquitecto Principal (`migration-architect`)  
**Última actualización:** 2026-11-27  
**Estado global de la Ola 1:** **PLANIFICACIÓN COMPLETADA (`PLAN-01`) — ESPERANDO APROBACIÓN PARA INICIAR ETAPA 0 (GATE TÉCNICO)**

---

## 1. Tablero Resumen por Etapas (Ola 1)

| Etapa | Nombre | Agentes Responsables | Estado | Avance | Evidencia / Cierre |
|---|---|---|---|---:|---|
| **PLAN** | Planificación detallada Ola 1 | `migration-architect` | **Completada (en revisión)** | 100% | Documentos en `documentation/implementation/` |
| **E0** | Higiene Git y Gate Técnico (Pre-Código) | `migration-architect`, `devops`, `database-specialist`, `backend-java`, `frontend-uiux`, `reports-specialist`, `qa-security` | **Pendiente** | 0% | Pendiente aprobación para iniciar |
| **E1** | Entorno Local y Cimiento PostgreSQL + Flyway | `devops`, `database-specialist`, `qa-security` | **Pendiente** | 0% | Bloqueada por `E0` |
| **E2** | Esqueleto Backend Modular + Módulo `shared` | `backend-java`, `qa-security` | **Pendiente** | 0% | Bloqueada por `E1` |
| **E3** | Módulo `auth` (Login, Sesión, Fuerza Bruta, RBAC) | `backend-java`, `qa-security` | **Pendiente** | 0% | Bloqueada por `E2` |
| **E4** | Módulo `treasury` (Backend Caja Menor / Egresos) | `backend-java`, `qa-security` | **Pendiente** | 0% | Bloqueada por `E3` |
| **E5** | Módulo `reporting` (`recibo_egreso.jrxml` + PDF) | `reports-specialist`, `backend-java`, `qa-security` | **Pendiente** | 0% | Bloqueada por `E4` |
| **E6** | Frontend Plataforma Base, Sistema Visual y Auth | `frontend-uiux`, `qa-security` | **Pendiente** | 0% | Bloqueada por `E0` y `E3` |
| **E7** | Frontend Caja Menor / Egresos | `frontend-uiux`, `qa-security` | **Pendiente** | 0% | Bloqueada por `E4`, `E5` y `E6` |
| **E8** | Verificación Integral QA/Seguridad y Cierre Ola 1 | `qa-security`, `devops`, `reports-specialist`, `migration-architect` | **Pendiente** | 0% | Bloqueada por `E5` y `E7` |

---

## 2. Bitácora Detallada de Tareas Ejecutadas

> Cada tarea registra obligatoriamente: Identificador, Objetivo, Archivos creados/modificados, Agente responsable, Decisiones tomadas, Pruebas ejecutadas, Resultado, Pendientes/riesgos y Commit asociado.

### Tarea `PLAN-01` — Planificación Integral de la Ola 1 (Piloto)
- **Identificador:** `PLAN-01`
- **Objetivo:** Auditar estado actual del repositorio/entorno y elaborar el plan detallado de implementación de la Ola 1, el Gate técnico, la estrategia de pruebas y los registros de control sin escribir código ni instalar dependencias.
- **Agente responsable:** `migration-architect`
- **Archivos creados:**
  - `documentation/implementation/implementation-plan.md`
  - `documentation/implementation/phase-2-technical-gate.md`
  - `documentation/implementation/progress.md`
  - `documentation/implementation/testing-strategy.md`
  - `documentation/implementation/decisions-log.md`
- **Archivos modificados:** Ninguno (`legacy-vbnet/` y `jafeth.mdb` intactos; 0 archivos de código generados).
- **Decisiones tomadas:**
  - Dividir la Ola 1 en 9 hitos ordenados (`E0` a `E8`) con propiedad exclusiva de carpetas por agente.
  - Identificar la dependencia crítica entre Ola 3 y Ola 4 (base de `movimientos_inventario` requerida antes de anulación de facturas en Ola 3).
  - Incorporar al Gate Técnico los hallazgos locales: Docker no encontrado, PostgreSQL `16.3` nativo instalado, Node `v26.13.0`, política PowerShell `npm.ps1` y `.gitignore` incompleto.
- **Pruebas / Verificaciones ejecutadas:**
  - Inspección `git status`, `git log`, `git diff --stat` (detectados 8 archivos de Ronda 2 sin commitear).
  - Verificación de integridad SHA-256 de `legacy-vbnet/jafeth.mdb`: `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B` (sin cambios).
  - Verificación de toolchain local: JDK `21.0.6`, Maven `3.9.9`, Node `v26.13.0`, PostgreSQL `16.3`, ausencia de `docker`.
- **Resultado:** **Completado** (documentación de planificación creada y verificada).
- **Pendientes / Riesgos:**
  - 8 archivos de documentación de Ronda 2 pendientes de commit en Git.
  - Docker no disponible localmente (resolver en `E0.4`).
  - Insumos visuales `PD-03` pendientes para cierre visual final de `recibo_egreso.jrxml`.
- **Commit asociado:** Pendiente de revisión y autorización del propietario.

---

## 3. Matriz de Trazabilidad de la Ola 1 (RTM Viva)

Estados oficiales (`migration-validation`): `pendiente` → `analizado` → `implementado` → `probado` → `aprobado`.

| ID | Módulo | Funcionalidad Original (VB.NET / Access / Crystal) | Implementación Nueva (Ola 1) | Prueba / Validación | Estado | Evidencia |
|---|---|---|---|---|---|---|
| **TRZ-W1-01** | `auth` | `frm_controlacceso`, `tbl_usuarios`, `tbl_perfiles`, `mdo_principal.encrip` | Login/Logout/Me, BCrypt/Argon2id, protección fuerza bruta sin enumeración, RBAC 3 roles (`01`/`02`/`03`) | Suite seguridad `auth` (`TS-AUTH-01..08`) | `analizado` | `pilot-proposal.md`, `target-architecture.md` |
| **TRZ-W1-02** | `shared` | `frm_cajamenor.consecutivo` (`MAX(VAL)+1`), `simbolos()`, formato moneda/fecha Windows | `ConsecutiveService` (`SELECT FOR UPDATE`), `MoneyFormatter` (`HALF_UP` sin decimales), `NumberToWordsService`, reloj `America/Bogota`, `ProblemDetail` | Unitarias + concurrencia multi-hilo (`TS-SHR-01..06`) | `analizado` | `ADR-007`, `ADR-008` |
| **TRZ-W1-03** | `treasury` | `frm_cajamenor.btn_grabar_Click`, `txt_valor_LostFocus` (`>= 1000`), `cajamenor` | `GET /siguiente-numero-provisional`, `POST /api/v1/egresos` (mín. `$1.000`, atómico, inmutable, `ADMIN`/`SELLER`), `GET /api/v1/egresos`, `GET /api/v1/egresos/{numero}` | Integración + RBAC + límites + concurrencia (`TS-TRS-01..10`) | `analizado` | `pilot-proposal.md`, `legacy-vs-target-rules-matrix.md` |
| **TRZ-W1-04** | `treasury` | `frm_cajamenor.btn_anular_Click` (sin rol, sin motivo, sin auditoría) | `POST /api/v1/egresos/{numero}/anular` (exclusivo `ADMIN`, motivo obligatorio, conserva registro con usuario/fecha/hora/motivo, sin `PUT`/`PATCH`/`DELETE`) | Integración + seguridad + inmutabilidad (`TS-TRS-11..16`) | `analizado` | `ADR-003`, `DC-04`, `DC-08` |
| **TRZ-W1-05** | `reporting` | `rpt_egreso.rpt`, `frm_rpt_egreso` (sin marca en anulados, SQL concatenado) | `reports/templates/recibo_egreso.jrxml` + Font Extensions + `GET /api/v1/egresos/{numero}/pdf` (COP sin decimales; en anulados `DOCUMENTO ANULADO`, marca diagonal `ANULADO` y auditoría) | Inspección automática PDF + validación visual `PD-03` (`TS-RPT-01..06`) | `analizado` | `crystal-reports-inventory.md`, `ADR-004` |
| **TRZ-W1-06** | `frontend` | `frm_esc` (escritorio MDI/modal), `frm_controlacceso`, `frm_cajamenor` | Shell React+TS+Bootstrap 5, Login, menú por rol, listado filtrable, registro con provisional/definitivo, detalle inmutable, modal anulación Admin, banner `DOCUMENTO ANULADO`, visor PDF | Vitest + Testing Library + a11y + E2E (`TS-FE-01..10`) | `analizado` | `pilot-proposal.md`, `ADR-005` |
