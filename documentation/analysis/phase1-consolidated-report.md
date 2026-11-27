# Informe Consolidado — Fase 1: Análisis del Sistema Original y Línea Base Pre-Fase 2 (`JafethSoft1.0`)

**Rol coordinador:** Arquitecto Principal (`migration-architect`)  
**Última actualización:** 2026-11-27 *(actualizado con las decisiones del propietario previas a Fase 2)*  
**Estado:** **FASE 1 CONSOLIDADA — EN REVISIÓN FINAL DE PENDIENTES COMERCIALES Y ALCANCE DEL PILOTO (SIN IMPLEMENTACIÓN INICIADA)**

> **Verificación de integridad del código y datos originales:**  
> - `legacy-vbnet/` permanece en estricto modo solo lectura (**0 archivos modificados**).  
> - `legacy-vbnet/jafeth.mdb` (`4,534,272` bytes) conserva exactamente su hash **SHA-256**: `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`.  
> - **No** se ha generado código Java, React, scripts SQL en `database/migrations/` ni plantillas JRXML en `reports/templates/`.

---

## 1. Índice de Documentación Consolidada

| Área | Documento | Contenido |
|---|---|---|
| Consolidado y Pendientes | [phase1-consolidated-report.md](phase1-consolidated-report.md) | Síntesis de hallazgos, clasificación en 4 categorías, matriz de trazabilidad y **matriz final de pendientes priorizados**. |
| Comparativa de Reglas | [legacy-vs-target-rules-matrix.md](legacy-vs-target-rules-matrix.md) | Matriz **VB.NET legado vs. reglas propuestas** + verificación de dependencias de `Vendedores`, `ciudades` y `transportadoras`. |
| Piloto Definitivo | [pilot-proposal.md](pilot-proposal.md) | Alcance definitivo propuesto para Ola 1 (Auth + Layout + Caja Menor + Recibo PDF), criterios de aceptación y hoja de ruta. |
| Arquitectura Destino | [target-architecture.md](../architecture/target-architecture.md) | Arquitectura monolito modular, matriz definitiva RBAC, control atómico de consecutivos (`SELECT FOR UPDATE`), API REST y PostgreSQL. |
| Decisiones (ADRs) | [decisions.md](../architecture/decisions.md) | Registro actualizado `ADR-001` a `ADR-008` con estado exacto de cada decisión. |
| Esquema y Plan BD | [access-schema.md](access-schema.md), [access-queries.md](access-queries.md), [data-reconciliation-plan.md](data-reconciliation-plan.md) | Inventario técnico de `jafeth.mdb` y **Plan de Replicación de Esquema y Validación Funcional (sin migración histórica)**. |
| VB.NET Legado | [inventory-forms.md](inventory-forms.md), [classes-modules.md](classes-modules.md), [business-rules.md](business-rules.md), [dependencies.md](dependencies.md), [form-functionality-matrix.csv](form-functionality-matrix.csv) | Análisis de los 18 formularios, módulos, 15 bugs legados y dependencias `.NET 3.5 / Jet 4.0 / Crystal 10.5`. |
| Reportes Crystal | [crystal-reports-inventory.md](crystal-reports-inventory.md) | Análisis técnico de `rpt_factura.rpt`, `rpt_egreso.rpt` y `rpt_factura_cont.rpt` (archivado como referencia histórica). |

---

## 2. Radiografía Comprobada del Sistema Original

- **Plataforma:** Visual Studio 2008 / VB.NET / `.NET Framework 3.5` (`PlatformTarget=x86`, `OptionStrict=Off`, salida `JafethSoft1.2.exe`).
- **UI y Código:** 18 formularios WinForms 100% modales (`ShowDialog()`), `mdo_principal.vb` (26 variables globales mutables, `encrip` +127, `saltar` vía `SendKeys`) y `Class1.vb` (animación fade descartable). Sin APIs externas, COM/ActiveX personalizados ni controles UI de terceros fuera de `CrystalReportViewer`.
- **Base de Datos (`jafeth.mdb`):** Jet 4.0 con **14 tablas de usuario** (`165` filas de ejemplo tras depuración intencional), **6 relaciones** (solo 2 con `EnforcedRI`), **31 `QueryDefs`** (12 activas, 11 sin uso, 5 rotas, 3 residuales/parametrizadas), 4 tablas transaccionales sin PK y 0 macros/VBA internos.
- **Reportes:** Crystal Reports `10.5.3700.0` (x86): 2 reportes activos (`rpt_factura.rpt` = *CUENTA DE COBRO No.*, `rpt_egreso.rpt` = *RECIBO DE CAJA*) y 1 inactivo/roto (`rpt_factura_cont.rpt` = *FACTURA DE VENTA No.*).
- **Anomalías legadas críticas confirmadas (NO migrar como reglas):** 100% SQL concatenado (SQLi), cifrado reversible `+127`, sin RBAC en el 95% de acciones, sin transacciones ACID, bloqueos "Easter Egg" en facturas `3000`/`3500`/`4000`, edición de usuarios rota (`ok=False`), bug de unidades (`"Unid"` vs `"Und"`/`"UND"`), truncamiento de `con_consecutivo` en `EDA100`, anulación sin reversión ni auditoría, `simbolos()` con crash `< 1000` y faltas ortográficas.

---

## 3. Clasificación Clara de Estado (Pre-Fase 2)

### 3.1 Decisiones Confirmadas (Vinculantes)
1. **Exclusión definitiva de migración de datos históricos de Access:** **NO migrar** los registros de `jafeth.mdb` ni reconstruir registros eliminados. Replicar en PostgreSQL estructura, tipos adaptados, PK/FK, relaciones, índices, restricciones, consultas, semillas y reglas de negocio necesarias.
2. **Mecanismo y flujo funcional de consecutivos:** Al abrir el documento se consulta el último número y se muestra `ultimo + 1` como **número provisional sin reservar**; al guardar se asigna atómicamente el siguiente disponible mediante **tabla de control de consecutivos + `SELECT ... FOR UPDATE`** en la **misma transacción** + restricción `UNIQUE` (si otro usuario guardó antes, el número definitivo puede diferir del provisional). Prohibido `MAX(numero) + 1` sin bloqueo transaccional.
3. **Roles y matriz definitiva de permisos (aplicada en backend y frontend, con enforcement obligatorio en backend vía Spring Security + reglas de negocio):**
   - `01 Administrador`: consultar todas las operaciones y reportes; crear facturas, egresos y abonos; **anular facturas, egresos y abonos**; administrar usuarios y roles.
   - `02 Contador`: exclusivamente consulta de todas las operaciones y reportes (sin crear, modificar, eliminar ni anular).
   - `03 Vendedor`: consultar todas las operaciones y reportes; crear facturas, egresos y abonos (sin editar, eliminar, anular ni administrar usuarios).
   - **Prohibiciones absolutas para todos los roles:** editar o modificar operaciones guardadas (`No`), eliminar operaciones guardadas (`No`).
4. **Reglas técnicas obligatorias de inmutabilidad y auditoría:**
   - Una vez guardadas, las facturas, los egresos y los abonos son inmutables: **no se pueden editar ni modificar, no se pueden eliminar y únicamente se pueden anular** (exclusivamente por el Administrador). **No existirán endpoints** para editar ni eliminar facturas, egresos ni abonos.
   - La anulación conserva el registro original y registra obligatoriamente **usuario, fecha, hora y motivo**.
   - Los documentos y abonos anulados se identifican claramente en consultas y reportes (y los abonos anulados se excluyen de totales activos).
   - Estas restricciones se aplican en **backend y frontend**.
5. **Reglas comerciales de facturación:** Facturación estrictamente **sin IVA** y **sin descuentos** (validado en backend, frontend y reportes).
6. **Alcance de reportes:** Reconstruir únicamente **`rpt_factura.rpt`** y **`rpt_egreso.rpt`**. `rpt_factura_cont.rpt` queda fuera de la implementación inicial y se conserva solo como referencia histórica.
7. **Moneda y zona horaria:** Moneda **COP**, almacenamiento monetario con **2 decimales (`NUMERIC(14,2)`)**, zona horaria **`America/Bogota`**.

### 3.2 Propuestas Técnicas Aprobadas como Dirección *(sujetas a validación de versiones, dependencias y licencias antes de codificar)*
1. **Stack backend:** Java 21 + Spring Boot 3.x + Maven bajo arquitectura de **monolito modular**.
2. **Stack frontend:** React + Vite + TypeScript + Bootstrap 5 + sistema visual corporativo propio.
3. **Persistencia y migraciones:** PostgreSQL + Flyway.
4. **Reportes:** JasperReports / JRXML con Font Extensions portables y parametrización de datos del emisor en `configuracion_empresa`.
5. **Piloto vertical:** **Autenticación + Layout Web + Caja Menor (Egresos + Recibo PDF)**.
6. **Orientación de diseño de dominio (sujeta a validación comercial):** Recuperar control real de existencias/kardex, normalizar unidades de medida y mantener trazabilidad de anulaciones mediante movimientos compensatorios; corregir `simbolos()` mediante `NumberToWordsService` compartido.

### 3.3 Reglas Comerciales Pendientes de Confirmación
*(Detalle comparativo completo en [legacy-vs-target-rules-matrix.md](legacy-vs-target-rules-matrix.md).)*
1. **Política definitiva de documentos anulados en PDF:** confirmar si se aprueba la propuesta recomendada de **marca de agua diagonal visible (`"ANULADO"` / `"ANULADA"`) + datos de auditoría** (o bloqueo de descarga).
2. **Monto mínimo operativo:** confirmar si se mantiene el mínimo de `\$1.000` COP por recibo de caja menor (aplica al Piloto) y por línea de factura (Ola 3), o si se permite cualquier monto `> 0`.
3. **Números iniciales de consecutivos:** confirmar desde qué número arranca `control_consecutivos` en producción (`CAJA_MENOR`: `1` o continuar numeración actual; `FACTURA`: `1000` u otro; `CLIENTE`: `1000`; `INGRESO`: `EDA1`).
4. **Presentación visual de decimales (0 vs 2):** confirmar si en pantallas y PDFs de COP se muestran 0 decimales (como en el legado `$ 1.250.000`) o 2 decimales (`$ 1.250.000,00`), manteniendo 2 decimales en almacenamiento.
5. **Permisos de `03 Vendedor` sobre Maestros (Ola 2):** confirmar si `Vendedor` solo consulta clientes/proveedores/productos o si puede crear/editar clientes al facturar.
6. **Catálogo de `transportadoras`, `Vendedores` y `ciudades` (Ola 2):** confirmar inclusión de CRUD de `transportadoras` (dependencia activa real en `frm_ingresos`), y decisión sobre `Vendedores` (sin uso activo) y `ciudades` (sin uso activo, hoy texto libre).
7. **Reglas comerciales de Facturación, Abonos e Inventario (Olas 3–4):**
   - Factura `CONTADO`: ¿se marca pagada 100% automáticamente (`saldo = 0`) al emitirla?
   - Anulación de factura que **ya tiene abonos activos**: definir flujo operativo entre exigir anular primero los abonos activos (recomendado para trazabilidad explícita) o anular automáticamente los abonos vinculados dentro de la misma transacción con el mismo motivo.
   - Edición de precio unitario al facturar: ¿permitida solo a `Administrador` o también a `Vendedor`?
   - Kardex y stock: confirmar catálogo oficial de unidades (aclarando `"/32 Kg"` vs `250g`), si la validación de stock en facturación es **bloqueante** o **advertencia**, y si la anulación de factura genera **movimiento compensatorio de inventario**.
   - Textos legales, datos tributarios vigentes del emisor y tamaño físico de papel de los dos reportes.

### 3.4 Insumos que Debe Proporcionar el Propietario
1. **Muestras PDF o escaneadas reales** de `rpt_egreso.rpt` (*Recibo de Caja*) y `rpt_factura.rpt` (*Cuenta de Cobro*, idealmente una corta y una multipágina/con abonos).
2. **Logo oficial vigente** en alta resolución (PNG o SVG).
3. **Confirmación de la firma manuscrita `"Autorizado"`** (si sigue vigente y entrega de imagen autorizada o autorización para reutilizar la extraída de `rpt_factura.rpt`).
4. **Datos tributarios y textos legales vigentes del emisor:** razón social/nombre, NIT, régimen (`No responsable de IVA` vs `Régimen Simplificado`), dirección(es), teléfonos, correo, título del documento (`CUENTA DE COBRO`) y vigencia de la leyenda Art. 774.
5. **Tamaño físico real del papel** (Carta completa vs Media Carta precortada) y número de copias para cada reporte.

---

## 4. Matriz Final de Pendientes Priorizados

| Prioridad | ID | Categoría | Pendiente / Decisión Requerida | Ola Impactada | ¿Bloquea inicio del Piloto? |
|---|---|---|---|---|:---:|
| **P0 — Crítico** | **PD-01** | Aprobación | Aprobación explícita de esta arquitectura actualizada, la matriz de reglas y el **alcance definitivo del Piloto** (Ola 1). | Ola 1 (Piloto) | **Sí** |
| **P0 — Crítico** | **PD-02** | Técnico (Equipo) | Validación técnica de versiones exactas, compatibilidad y licencias (Java 21, Spring Boot 3.x, PostgreSQL/Flyway, JasperReports/OpenPDF, React/Vite/TS/Bootstrap 5) y elección final cookie `HttpOnly` vs JWT. | Ola 1 (Piloto) | **Sí** *(Gate previo al primer código)* |
| **P0 — Crítico** | **PD-03** | Comercial | Confirmar para Caja Menor (Piloto): **(a)** si aplica monto mínimo `\$1.000` o `> 0`, **(b)** presentación visual COP (0 vs 2 decimales) y **(c)** política definitiva para egresos `ANULADO` en PDF (propuesta: marca de agua visible + trazabilidad). | Ola 1 (Piloto) | **Sí** *(para cerrar reglas del Piloto)* |
| **P1 — Alto** | **PD-04** | Insumos Propietario | Entregar **muestra PDF/escaneada de `rpt_egreso`**, **logo oficial (PNG/SVG)**, **tamaño físico de papel** del recibo y **datos vigentes del emisor** (puede iniciarse backend/UI del Piloto mientras llegan, pero bloquea el cierre visual de `recibo_egreso.jrxml`). | Ola 1 (Piloto) | **Parcial** *(bloquea cierre PDF del Piloto)* |
| **P1 — Alto** | **PD-05** | Comercial | Confirmar consecutivos iniciales deseados para `control_consecutivos` (`CAJA_MENOR`, `FACTURA`, `CLIENTE`, `INGRESO`). | Ola 1 / Corte | **No** *(configurable en semilla antes de producción)* |
| **P1 — Alto** | **PD-06** | Comercial | Definir permisos de `03 Vendedor` sobre Maestros (`clientes`, `proveedores`, `productos`, `transportadoras`), aprobación de CRUD de `transportadoras`, decisión sobre `Vendedores` y `ciudades`, y catálogo oficial de unidades de medida (aclarando `"/32 Kg"`). | Ola 2 (Maestros) | **No** |
| **P2 — Medio** | **PD-07** | Comercial | Confirmar reglas comerciales de Facturación y Abonos: comportamiento de `CONTADO`, mínimo `\$1.000` por línea, edición de precio unitario por rol, y flujo operativo al anular una factura con abonos activos (exigir anular primero los abonos vs anulación coordinada). | Ola 3 (Ventas) | **No** |
| **P2 — Medio** | **PD-08** | Insumos Propietario | Entregar **muestras PDF/escaneadas de `rpt_factura`**, confirmación de **firma `"Autorizado"`**, tamaño de papel (Media Carta vs Carta), textos legales (`CUENTA DE COBRO`, régimen, Art. 774) y copias. | Ola 3 (Ventas) | **No** |
| **P2 — Medio** | **PD-09** | Comercial | Confirmar diseño de Kardex/Inventario: validación de stock en venta (bloqueante vs advertencia) y generación automática de **movimientos compensatorios** al anular facturas. | Ola 4 (Inventario) | **No** |

---

## 5. Línea Base de Matriz de Trazabilidad Actualizada

| ID | Módulo | Funcionalidad Original | Implementación Nueva Propuesta | Estado |
|---|---|---|---|---|
| TRZ-01 | Seguridad *(Piloto)* | `frm_controlacceso`, `frm_esc`, `tbl_perfiles` | `auth` (BCrypt/Argon2 + Spring Security RBAC 3 roles) + Shell React/TS/Bootstrap 5 | Analizado — Pendiente aprobación Piloto |
| TRZ-02 | Tesorería *(Piloto)* | `frm_cajamenor` + `cajamenor` + `rpt_egreso.rpt` | `treasury/petty-cash` (`control_consecutivos` `FOR UPDATE`, inmutable, anulación auditada solo Admin) + `recibo_egreso.jrxml` | Analizado — Pendiente aprobación Piloto |
| TRZ-03 | Seguridad *(Ola 2)* | `frm_usuario` (corrigiendo edición rota `ok=False`) | `auth/users` CRUD exclusivo `ADMIN` + no auto-eliminación | Analizado |
| TRZ-04 | Maestros *(Ola 2)* | `frm_clientes`, `frm_proveedores`, `frm_productos`, `frm_consultas` (+ `transportadoras`) | `catalog` CRUD + búsqueda paginada + catálogo normalizado de medidas | Analizado — Pendientes comerciales Ola 2 |
| TRZ-05 | Ventas *(Ola 3)* | `frm_facturacion` + `rpt_factura.rpt` *(sin `rpt_factura_cont.rpt`)* | `billing/invoices` (sin IVA, sin descuentos, `FOR UPDATE`, inmutable, anulación auditada solo Admin) + `cuenta_cobro.jrxml` | Analizado — Pendientes comerciales/insumos Ola 3 |
| TRZ-06 | Cartera *(Ola 3–4)* | `frm_abonos`, `frm_saldos`, `frm_ventascliente` | `receivables` (abonos inmutables con anulación auditada solo Admin, saldos `LEFT JOIN` sobre abonos activos, ventas/cliente) | Analizado — Pendientes comerciales Ola 3 |
| TRZ-07 | Inventario *(Ola 4)* | `frm_ingresos` + `movimientos`, `grid_ingresos`, `con_existencia` | `inventory` (kardex unificado, medidas normalizadas, movimientos compensatorios) | Analizado — Pendientes comerciales Ola 4 |
| TRZ-08 | Tesorería *(Ola 4)* | `frm_diario` + `con_adia`, `cajamenor` | `treasury/daily-close` (ingresos activos vs egresos activos en `America/Bogota`) | Analizado |
