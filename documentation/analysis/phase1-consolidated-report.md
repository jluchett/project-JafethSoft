# Informe Consolidado — Fase 1: Análisis del Sistema Original y Línea Base Pre-Fase 2 (`JafethSoft1.0`)

**Rol coordinador:** Arquitecto Principal (`migration-architect`)  
**Última actualización:** 2026-11-27 *(Ronda 2 — incorporando nuevas reglas comerciales, presentación monetaria, documentos anulados, facturación/abonos e inventario/kardex confirmadas por el propietario)*  
**Estado:** **FASE 1 CONSOLIDADA — EN REVISIÓN DOCUMENTAL PREVIA A APROBACIÓN DEL GATE TÉCNICO DE FASE 2 (SIN IMPLEMENTACIÓN INICIADA)**

> **Verificación de integridad del código y datos originales:**  
> - `legacy-vbnet/` permanece en estricto modo solo lectura (**0 archivos modificados**).  
> - `legacy-vbnet/jafeth.mdb` (`4,534,272` bytes) conserva exactamente su hash **SHA-256**: `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`.  
> - **No** se ha iniciado el Gate técnico ni se ha generado código Java, React, scripts SQL en `database/migrations/` ni plantillas JRXML en `reports/templates/`.

---

## 1. Índice de Documentación Consolidada

| Área | Documento | Contenido |
|---|---|---|
| Consolidado y Pendientes | [phase1-consolidated-report.md](phase1-consolidated-report.md) | Síntesis de hallazgos, clasificación en 4 categorías, matriz de decisiones confirmadas y pendientes, y matriz de trazabilidad. |
| Comparativa de Reglas | [legacy-vs-target-rules-matrix.md](legacy-vs-target-rules-matrix.md) | Matriz **VB.NET legado vs. reglas nuevas** (`CMP-01` a `CMP-21`) + verificación de dependencias de `Vendedores`, `ciudades` y `transportadoras`. |
| Piloto Definitivo | [pilot-proposal.md](pilot-proposal.md) | Alcance definitivo propuesto para Ola 1 (Auth + Layout + Caja Menor + Recibo PDF), criterios de aceptación y hoja de ruta. |
| Arquitectura Destino | [target-architecture.md](../architecture/target-architecture.md) | Arquitectura monolito modular, matriz definitiva RBAC, `control_consecutivos` (`SELECT FOR UPDATE`), reglas de anulación/kardex, API REST y PostgreSQL. |
| Decisiones (ADRs) | [decisions.md](../architecture/decisions.md) | Registro actualizado `ADR-001` a `ADR-009` con estado exacto de cada decisión. |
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
2. **Consecutivos atómicos y continuidad productiva:** Al abrir el documento se consulta y muestra `ultimo + 1` como **número provisional sin reservar**; al guardar se asigna atómicamente mediante **tabla de control (`control_consecutivos`) + `SELECT ... FOR UPDATE`** en la **misma transacción** + restricción `UNIQUE`. Se conservará la continuidad de la numeración del sistema anterior; los **números iniciales definitivos** serán entregados por el propietario cuando la aplicación esté completamente funcional, antes de producción (**no establecer todavía valores definitivos**).
3. **Roles y matriz definitiva de permisos (aplicada en backend y frontend, con enforcement obligatorio en backend vía Spring Security + reglas de negocio):**
   - `01 Administrador`: consultar todas las operaciones y reportes; crear facturas, egresos y abonos; **anular facturas, egresos y abonos**; administrar usuarios y roles.
   - `02 Contador`: exclusivamente consulta de todas las operaciones y reportes (sin crear, modificar, eliminar ni anular).
   - `03 Vendedor`: consultar todas las operaciones y reportes; crear facturas, egresos y abonos (sin editar, eliminar, anular ni administrar usuarios).
   - **Prohibiciones absolutas para todos los roles:** editar o modificar operaciones guardadas (`No`), eliminar operaciones guardadas (`No`).
4. **Inmutabilidad y trazabilidad de operaciones:**
   - Una vez guardadas, las facturas, los egresos y los abonos son inmutables: **no se pueden editar ni modificar, no se pueden eliminar y únicamente se pueden anular** (exclusivamente por el Administrador). **No existirán endpoints** para editar ni eliminar facturas, egresos ni abonos.
   - La anulación conserva el registro original y registra obligatoriamente **usuario, fecha, hora y motivo**.
5. **Visualización obligatoria de documentos anulados (interfaz y PDF):**
   - Aviso superior con el texto **`DOCUMENTO ANULADO`**.
   - Marca de agua diagonal con **`ANULADO`** o **`ANULADA`**, según corresponda.
   - Información de auditoría visible: **usuario, fecha, hora y motivo**.
6. **Caja Menor:** Mantener un monto mínimo de **`\$1.000` COP** por egreso (validado en backend, BD y frontend).
7. **Facturación sin IVA ni descuentos:** Facturación estrictamente **sin IVA** y **sin descuentos** (validado en backend, frontend y reportes).
8. **Reglas de anulación de facturas y abonos:**
   - **Una factura NO puede anularse mientras tenga abonos activos.**
   - Primero, el Administrador debe **anular individualmente todos los abonos activos asociados**; solo cuando no existan abonos activos podrá anular la factura.
   - Los abonos anulados se conservan con trazabilidad (`usuario`, `fecha`, `hora`, `motivo`) y no afectan los saldos ni el cierre diario.
9. **Reglas de Inventario y Kardex:**
   - **Anulación de facturas:** al confirmarla el Administrador, el sistema devuelve automáticamente e inmediatamente al stock las cantidades de la factura (sin segunda autorización) dentro de la **misma transacción**, registra **movimientos compensatorios en el kardex**, conserva el historial original, evita **devoluciones duplicadas** (bloqueo + `UNIQUE`) y deja los productos disponibles de inmediato para nuevas ventas incluso si hubo ventas posteriores.
   - **Ventas con inventario insuficiente:** el sistema **NO bloquea** la venta; permite guardar la factura, muestra una **advertencia visual** de existencias insuficientes, permite que el inventario quede en **negativo** y registra el movimiento de salida en el kardex.
10. **Moneda, almacenamiento, presentación y zona horaria:**
    - Moneda **COP**, zona horaria **`America/Bogota`**.
    - Almacenamiento en PostgreSQL con **`NUMERIC(14,2)`** (2 decimales) y en Java con **`BigDecimal`**.
    - **Presentación (interfaz y PDF):** mostrar todos los valores monetarios **sin decimales**, redondeando al peso más cercano (`HALF_UP`) **sin modificar el valor almacenado**.
11. **Alcance de reportes:** Reconstruir únicamente **`rpt_factura.rpt`** y **`rpt_egreso.rpt`**. `rpt_factura_cont.rpt` queda fuera de la implementación inicial como referencia histórica.

### 3.2 Propuestas Técnicas Aprobadas como Dirección *(sujetas a validación de versiones, dependencias y licencias en el Gate técnico de Fase 2)*
1. **Stack backend:** Java 21 + Spring Boot 3.x + Maven bajo arquitectura de **monolito modular**.
2. **Stack frontend:** React + Vite + TypeScript + Bootstrap 5 + sistema visual corporativo propio.
3. **Persistencia y migraciones:** PostgreSQL + Flyway.
4. **Reportes:** JasperReports / JRXML con Font Extensions portables y parametrización de datos del emisor en `configuracion_empresa`.
5. **Piloto vertical:** **Autenticación + Layout Web + Caja Menor (Egresos + Recibo PDF)** *(sujeto a aprobación explícita del propietario para iniciar el Gate técnico)*.
6. **Corrección de `simbolos()`:** Servicio compartido `NumberToWordsService` en `shared` con ortografía española correcta.

### 3.3 Reglas Comerciales Pendientes de Confirmación *(Aún NO definidas por el propietario)*
*(Detalle en [legacy-vs-target-rules-matrix.md](legacy-vs-target-rules-matrix.md).)*
1. **Para el Piloto (Ola 1):** **Todas las reglas comerciales del Piloto (Caja Menor) han sido confirmadas.** Únicamente queda pendiente la aprobación explícita para iniciar el Gate técnico de Fase 2 y los insumos visuales de `rpt_egreso` (sección 3.4).
2. **Para Maestros (Ola 2):**
   - Permisos de `03 Vendedor` sobre maestros (`clientes`, `proveedores`, `productos`, `transportadoras`): ¿solo consulta o puede crear/editar clientes al facturar?
   - Confirmación de CRUD ligero de `transportadoras` (dependencia activa real en `frm_ingresos`) y significado de `'003'` en ventas.
   - Decisión comercial sobre `Vendedores` (sin uso activo) y `ciudades` (sin uso activo; texto libre vs catálogo normalizado).
   - Catálogo oficial de unidades de medida y equivalencias (aclarando `"/32 Kg"` vs `250g`).
3. **Para Facturación (Ola 3):**
   - Comportamiento de facturas `CONTADO`: ¿se registran automáticamente pagadas al 100% (`saldo = 0`) al emitirlas?
   - Monto mínimo por línea de factura: confirmar si se mantiene `\$1.000` COP por línea (como en el legado) o se permite cualquier monto `> 0`. *(Solo se confirmó el mínimo `\$1.000` en Caja Menor.)*
   - Edición del precio unitario sugerido durante la facturación: ¿permitida solo a `01 Administrador` o también a `03 Vendedor`?
   - Sufijo del valor en letras (`"PESOS M/L"`): confirmar si se mantiene igual o se actualiza junto con los textos legales.

### 3.4 Insumos que Debe Proporcionar el Propietario
1. **Muestras PDF o escaneadas reales** de `rpt_egreso.rpt` (*Recibo de Caja* — Ola 1) y `rpt_factura.rpt` (*Cuenta de Cobro* — Ola 3).
2. **Logo oficial vigente** en alta resolución (PNG o SVG).
3. **Confirmación de la firma manuscrita `"Autorizado"`** (Ola 3).
4. **Datos tributarios y textos legales vigentes del emisor:** razón social/nombre, NIT, régimen (`No responsable de IVA` vs `Régimen Simplificado`), dirección(es), teléfonos, correo, título (`CUENTA DE COBRO`) y vigencia de la leyenda Art. 774.
5. **Tamaño físico real del papel** (Carta completa vs Media Carta precortada) y número de copias para cada reporte.
6. **Números iniciales definitivos de consecutivos** (`control_consecutivos`) — *a proporcionar por el propietario cuando la nueva aplicación esté completamente funcional, antes de su puesta en producción*.

---

## 4. Matriz Actualizada de Decisiones Confirmadas y Pendientes

### 4.1 Decisiones Confirmadas (Cerradas)

| ID | Área | Decisión Confirmada | Documento de referencia |
|---|---|---|---|
| **DC-01** | Datos | NO migrar registros históricos de `jafeth.mdb`; replicar solo estructura y comportamiento en PostgreSQL. | `ADR-002`, `data-reconciliation-plan.md` |
| **DC-02** | Consecutivos | Número provisional al abrir (no reservado); asignación atómica al guardar vía `control_consecutivos` + `SELECT FOR UPDATE` en misma transacción + `UNIQUE`; continuidad del sistema anterior con números iniciales provistos por el propietario antes de producción. | `ADR-007`, `target-architecture.md` |
| **DC-03** | Roles / RBAC | 3 roles (`01 Administrador`, `02 Contador` solo consulta, `03 Vendedor` consulta + crear facturas/egresos/abonos); anulación de facturas, egresos y abonos exclusiva de `Administrador`; aplicado en backend y frontend. | `ADR-003`, `target-architecture.md` |
| **DC-04** | Inmutabilidad | Facturas, egresos y abonos guardados son inmutables (no se editan ni eliminan; solo se anulan por Administrador conservando registro original + usuario, fecha, hora y motivo). | `ADR-003`, `legacy-vs-target-rules-matrix.md` |
| **DC-05** | Caja Menor | Monto mínimo de `\$1.000` COP por egreso (backend, BD y frontend). | `ADR-008`, `pilot-proposal.md` |
| **DC-06** | Facturación | Sin IVA y sin descuentos (validado en backend, frontend y reportes). | `ADR-008`, `target-architecture.md` |
| **DC-07** | Moneda / Fechas | COP, `America/Bogota`; almacenamiento `NUMERIC(14,2)` / `BigDecimal`; presentación en UI y PDF **sin decimales**, redondeando al peso más cercano (`HALF_UP`) sin modificar el valor almacenado. | `ADR-008`, `target-architecture.md` |
| **DC-08** | Anulados UI/PDF | Aviso superior **`DOCUMENTO ANULADO`**, marca de agua diagonal **`ANULADO`/`ANULADA`** según corresponda, y datos de auditoría (**usuario, fecha, hora y motivo**). | `ADR-004`, `crystal-reports-inventory.md` |
| **DC-09** | Reportes | Reconstruir únicamente `rpt_factura.rpt` y `rpt_egreso.rpt`; `rpt_factura_cont.rpt` queda como referencia histórica. | `ADR-004`, `crystal-reports-inventory.md` |
| **DC-10** | Facturas y Abonos | Una factura no puede anularse mientras tenga abonos activos; el Administrador debe anular primero individualmente todos los abonos activos asociados; los abonos anulados conservan trazabilidad y no afectan saldos. | `ADR-009`, `target-architecture.md` |
| **DC-11** | Kardex — Anulación | Al anular una factura, devolución automática e inmediata al stock en la misma transacción (sin segunda autorización), movimientos compensatorios en kardex, preservación del historial original, prevención de duplicados y disponibilidad inmediata incluso si hubo ventas posteriores. | `ADR-009`, `data-reconciliation-plan.md` |
| **DC-12** | Kardex — Stock | Las ventas con inventario insuficiente NO se bloquean; se permite guardar con advertencia visual, inventario negativo permitido y registro obligatorio de salida en kardex. | `ADR-009`, `legacy-vs-target-rules-matrix.md` |

### 4.2 Matriz Final de Pendientes Priorizados (Abiertos)

| Prioridad | ID | Categoría | Pendiente / Decisión Requerida | Ola Impactada | ¿Bloquea Gate Técnico / Piloto? |
|---|---|---|---|---|:---:|
| **P0 — Crítico** | **PD-01** | Aprobación Propietario | Aprobación explícita para iniciar el **Gate técnico de Fase 2** (validación de versiones/licencias) y, posteriormente, la implementación del **Piloto (Ola 1)**. | Ola 1 (Piloto) | **Sí** |
| **P0 — Crítico** | **PD-02** | Técnico (Equipo) | Ejecutar Gate técnico previo al primer código: validar versiones exactas, compatibilidad y licencias (Java 21, Spring Boot 3.x, PostgreSQL/Flyway, JasperReports/OpenPDF, React/Vite/TS/Bootstrap 5) y elegir transporte de sesión (`HttpOnly Cookie` vs `JWT`). | Ola 1 (Piloto) | **Sí** *(previo al código)* |
| **P1 — Alto** | **PD-03** | Insumos Propietario | Entregar **muestra PDF/escaneada de `rpt_egreso`**, **logo oficial (PNG/SVG)**, **tamaño físico de papel** del recibo y **datos vigentes del emisor** (no bloquea el Gate técnico ni el backend/UI del Piloto, pero bloquea el cierre visual de `recibo_egreso.jrxml`). | Ola 1 (Piloto) | **Parcial** *(solo cierre visual PDF)* |
| **P1 — Alto** | **PD-04** | Comercial | Definir para Maestros: **(a)** permisos de `03 Vendedor` sobre clientes/proveedores/productos/transportadoras, **(b)** incorporación de CRUD de `transportadoras`, **(c)** decisión sobre `Vendedores` y `ciudades`, y **(d)** catálogo oficial de unidades de medida (aclarando `"/32 Kg"` vs `250g`). | Ola 2 (Maestros) | **No** |
| **P2 — Medio** | **PD-05** | Comercial | Definir para Facturación: **(a)** pago automático 100% en `CONTADO`, **(b)** si aplica mínimo `\$1.000` por línea de factura o cualquier valor `> 0`, **(c)** quién puede editar el precio unitario en venta (`Admin` vs `Vendedor`), y **(d)** sufijo de valor en letras (`PESOS M/L`). | Ola 3 (Ventas) | **No** |
| **P2 — Medio** | **PD-06** | Insumos Propietario | Entregar **muestras PDF/escaneadas de `rpt_factura`**, confirmación de **firma `"Autorizado"`**, tamaño físico de papel (Media Carta vs Carta), copias y textos legales vigentes (`CUENTA DE COBRO`, régimen, Art. 774). | Ola 3 (Ventas) | **No** |
| **P2 — Medio** | **PD-07** | Insumos Propietario *(Pre-producción)* | Entregar los **números iniciales definitivos** para `control_consecutivos` cuando la aplicación esté completamente funcional, antes de producción *(confirmado: no establecer todavía)*. | Salida a Producción | **No** |

*(Nota: Los antiguos pendientes de reglas comerciales de Caja Menor, presentación COP, política visual de anulados, anulación de factura con abonos activos, stock negativo y devoluciones compensatorias en kardex quedaron cerrados e incorporados en `DC-05`, `DC-07`, `DC-08`, `DC-10`, `DC-11` y `DC-12`.)*

---

## 5. Línea Base de Matriz de Trazabilidad Actualizada

| ID | Módulo | Funcionalidad Original | Implementación Nueva Propuesta | Estado |
|---|---|---|---|---|
| TRZ-01 | Seguridad *(Piloto)* | `frm_controlacceso`, `frm_esc`, `tbl_perfiles` | `auth` (BCrypt/Argon2 + Spring Security RBAC 3 roles) + Shell React/TS/Bootstrap 5 | Analizado — Reglas cerradas; pendiente aprobación Gate Fase 2 |
| TRZ-02 | Tesorería *(Piloto)* | `frm_cajamenor` + `cajamenor` + `rpt_egreso.rpt` | `treasury/petty-cash` (`control_consecutivos` `FOR UPDATE`, mín. `\$1.000`, COP sin decimales en UI/PDF, inmutable, anulación auditada solo Admin con `DOCUMENTO ANULADO` + marca `ANULADO`) + `recibo_egreso.jrxml` | Analizado — Reglas cerradas; pendiente aprobación Gate Fase 2 e insumos PDF |
| TRZ-03 | Seguridad *(Ola 2)* | `frm_usuario` (corrigiendo edición rota `ok=False`) | `auth/users` CRUD exclusivo `ADMIN` + no auto-eliminación | Analizado |
| TRZ-04 | Maestros *(Ola 2)* | `frm_clientes`, `frm_proveedores`, `frm_productos`, `frm_consultas` (+ `transportadoras`) | `catalog` CRUD + búsqueda paginada + catálogo normalizado de medidas | Analizado — Pendientes comerciales `PD-04` |
| TRZ-05 | Ventas *(Ola 3)* | `frm_facturacion` + `rpt_factura.rpt` *(sin `rpt_factura_cont.rpt`)* | `billing/invoices` (sin IVA, sin descuentos, `FOR UPDATE`, stock negativo con advertencia, inmutable, anulación solo Admin condicionada a 0 abonos activos + devolución kardex en misma transacción, `DOCUMENTO ANULADO` + marca `ANULADA`) + `cuenta_cobro.jrxml` | Analizado — Pendientes comerciales/insumos `PD-05`, `PD-06` |
| TRZ-06 | Cartera *(Ola 3–4)* | `frm_abonos`, `frm_saldos`, `frm_ventascliente` | `receivables` (abonos inmutables con anulación individual auditada solo Admin, saldos `LEFT JOIN` sobre abonos activos, ventas/cliente) | Analizado — Reglas de anulación cerradas |
| TRZ-07 | Inventario *(Ola 4)* | `frm_ingresos` + `movimientos`, `grid_ingresos`, `con_existencia` | `inventory` (kardex unificado, stock negativo permitido, movimientos compensatorios automáticos sin duplicados en anulación de facturas) | Analizado — Pendiente catálogo de medidas (`PD-04`) |
| TRZ-08 | Tesorería *(Ola 4)* | `frm_diario` + `con_adia`, `cajamenor` | `treasury/daily-close` (ingresos de abonos activos vs egresos activos en `America/Bogota`, presentación COP sin decimales) | Analizado |
