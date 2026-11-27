# Registro de Decisiones Arquitectónicas (ADRs) — Migración JafethSoft

> Registro actualizado el **2026-11-27** con las decisiones del propietario previas a Fase 2. Cada ADR distingue claramente su estado: **`Confirmada`**, **`Aprobada como dirección técnica`** (sujeta a validación de versiones/licencias o diseño detallado) o **`Pendiente`**.

---

## ADR-001: Estilo Arquitectónico — Monolito Modular frente a Microservicios
- **Estado:** **Aprobada como dirección técnica** *(sujeta a validación de versiones/licencias en inicio de Fase 2)*
- **Contexto:** `JafethSoft1.0` tiene 18 formularios, 14 tablas en Access, 2 reportes activos y operaciones transaccionales fuertemente acopladas (consecutivos atómicos, facturación, abonos, caja menor, inventario).
- **Opciones consideradas:** (1) Monolito modular en Spring Boot 3.x + Java 21 + Maven; (2) Microservicios separados.
- **Decisión:** **Opción 1 — Monolito modular** (`auth`, `catalog`, `inventory`, `billing`, `receivables`, `treasury`, `reporting`, `shared`).
- **Consecuencias y riesgos:** Transacciones ACID locales simples y bajo costo operativo. Riesgo de acoplamiento interno mitigado mediante paquetes delimitados y revisiones de arquitectura.

---

## ADR-002: Base de Datos Destino — PostgreSQL + Flyway (Sin Migración de Datos Históricos)
- **Estado:** **Confirmada (exclusión de datos históricos y replicación de esquema)** / **Aprobada como dirección técnica (PostgreSQL + Flyway)**
- **Contexto:** El propietario confirmó que `jafeth.mdb` contiene la estructura real del sistema, pero la mayoría de registros fueron eliminados intencionalmente por privacidad y los restantes son solo ejemplos.
- **Opciones consideradas:** (1) Replicar estructura y comportamiento normalizado en PostgreSQL con Flyway sin migrar registros históricos de Access; (2) Ejecutar ETL de registros históricos con reconstrucción de huérfanos.
- **Decisión:** **Opción 1 (Definitiva).** **NO migrar registros de Access** ni reconstruir registros eliminados. Replicar en PostgreSQL tablas, tipos adaptados (`NUMERIC(14,2)` COP, `NUMERIC(14,3)` inventario, `TIMESTAMPTZ` `America/Bogota`, `DATE`), PKs `IDENTITY`, FKs con `ON DELETE RESTRICT`, índices, restricciones `CHECK`/`UNIQUE` y semillas iniciales controladas.
- **Consecuencias y riesgos:** Elimina completamente el riesgo de contaminación por huérfanos legados (`S1–S3`) y acelera el piloto. Se deberá definir el número inicial de cada consecutivo en `control_consecutivos` antes de producción.

---

## ADR-003: Seguridad, Roles Definitivos e Inmutabilidad Operativa
- **Estado:** **Confirmada (Matriz RBAC e Inmutabilidad)** / **Aprobada como dirección técnica (Spring Security + BCrypt/Argon2)**
- **Contexto:** El sistema legado carece de autorización por rol en el 95% de funciones, usa cifrado reversible `+127` y concatena SQL en el 100% de consultas.
- **Decisión:**
  1. Mantener los 3 roles confirmados: `01 Administrador` (consultar todo; crear facturas, egresos y abonos; **anular facturas, egresos y abonos**; administrar usuarios y roles), `02 Contador` (exclusivamente consulta de todas las operaciones y reportes) y `03 Vendedor` (consultar todo; crear facturas, egresos y abonos; sin anulación ni administración de usuarios).
  2. Aplicar la **matriz definitiva de permisos** y la inmutabilidad operativa en **backend y frontend** (enforcement obligatorio en backend mediante Spring Security `@PreAuthorize` y reglas de negocio, y controles coherentes en React).
  3. Garantizar **inmutabilidad total** de operaciones guardadas: una vez guardadas, las facturas, los egresos y los abonos **no se pueden editar ni eliminar** (sin endpoints de edición ni borrado) y **únicamente se pueden anular** (exclusivamente por `Administrador`), conservando el registro original y registrando `usuario`, `fecha`, `hora` y `motivo`.
  4. Usar **BCrypt/Argon2id**, protección contra fuerza bruta sin enumeración de usuarios y 100% consultas parametrizadas.
- **Pendiente técnico a definir al iniciar Fase 2:** Elección final entre cookie de sesión `HttpOnly + Secure + SameSite=Strict` vs. JWT Bearer de vida corta según topología de despliegue.

---

## ADR-004: Estrategia de Reportes — JasperReports/JRXML + PDF (2 Reportes Activos)
- **Estado:** **Confirmada (alcance de 2 reportes)** / **Aprobada como dirección técnica (JasperReports)**
- **Contexto:** Crystal Reports 10.5 (x86) tiene 2 reportes activos (`rpt_factura.rpt`, `rpt_egreso.rpt`) y 1 inactivo con esquema roto (`rpt_factura_cont.rpt`).
- **Decisión:**
  1. Reconstruir manualmente en **JasperReports / JRXML** únicamente `rpt_egreso.rpt` (`recibo_egreso.jrxml`) y `rpt_factura.rpt` (`cuenta_cobro.jrxml`), empaquetando Font Extensions libres y parametrizando datos del emisor en `configuracion_empresa`.
  2. Dejar `rpt_factura_cont.rpt` fuera de la implementación inicial, conservándolo únicamente como referencia histórica.
  3. Identificar documentos anulados en reportes (propuesta: marca de agua diagonal visible + trazabilidad).
- **Condición previa a Fase 2:** Validar versión exacta y licencia de JasperReports / OpenPDF compatible con Java 21 + Spring Boot 3.x, y recibir del propietario las muestras PDF/escaneadas, logo oficial, confirmación de firma `"Autorizado"`, tamaño físico de papel y datos tributarios/textos legales vigentes.

---

## ADR-005: Frontend SPA — React + Vite + TypeScript + Bootstrap 5
- **Estado:** **Aprobada como dirección técnica** *(sujeta a validación de versiones/licencias en inicio de Fase 2)*
- **Contexto:** Reemplazo de 18 formularios WinForms modales por una aplicación web corporativa accesible y mantenible.
- **Decisión:** **React + Vite + TypeScript + Bootstrap 5 + sistema visual corporativo CSS propio**, organizado por dominio funcional.
- **Consecuencias y riesgos:** Tipado estricto en contratos REST/financieros y desacoplamiento total respecto al escritorio Windows/x86.

---

## ADR-006: Estrategia Incremental — Piloto Vertical en Auth + Layout + Caja Menor
- **Estado:** **Aprobada como dirección técnica** *(sujeta a validación de versiones/licencias y aprobación del alcance definitivo del piloto)*
- **Contexto:** Validar arquitectura completa de extremo a extremo antes de abordar Maestros, Facturación/Abonos e Inventario.
- **Decisión:** Ejecutar **Ola 1 (Piloto)** con **Autenticación/RBAC + Layout Web + Caja Menor (Egresos + Recibo PDF)**, validando tabla de control de consecutivos (`SELECT FOR UPDATE`), inmutabilidad, anulación auditada por Administrador y pipeline JasperReports PDF sin depender de reglas aún abiertas de Facturación/Kardex.

---

## ADR-007: Control de Consecutivos — Tabla de Control con `SELECT FOR UPDATE` en la Misma Transacción
- **Estado:** **Confirmada**
- **Contexto:** El propietario definió el comportamiento funcional exacto: al abrir el documento se muestra `ultimo + 1` como número **provisional sin reservar**; al guardar se reconsulta y asigna atómicamente el siguiente disponible (que puede diferir si otro usuario guardó antes). Se prohíbe `MAX(numero) + 1` sin protección transaccional.
- **Opciones consideradas:**
  1. **Tabla de control de consecutivos (`control_consecutivos`) + bloqueo de fila `SELECT ... FOR UPDATE` en la misma transacción + restricción `UNIQUE` en el documento.**
  2. `SEQUENCE` nativa de PostgreSQL (`nextval`).
- **Decisión:** **Opción 1 (Confirmada).** Una `SEQUENCE` de PostgreSQL avanza fuera de transacción y genera saltos si ocurre rollback; en cambio, una tabla de control bloqueada con `SELECT ... FOR UPDATE` dentro de la misma transacción del `INSERT` garantiza atomicidad, ausencia de duplicados (respaldada por `UNIQUE`), ausencia de saltos por rollback y lectura directa de `ultimo_numero + 1` para el número provisional sin consumir el contador.
- **Consecuencias y riesgos:**
  - *Ventajas:* Paridad exacta con el comportamiento funcional solicitado y seguridad total bajo concurrencia.
  - *Riesgo:* Posible contención si hay cientos de inserciones por segundo sobre el mismo tipo de documento (riesgo muy bajo para el volumen del negocio); mantener transacciones lo más cortas posible y adquirir el bloqueo `FOR UPDATE` al final de las validaciones previas al `INSERT`.

---

## ADR-008: Reglas Comerciales Confirmadas de Facturación y Moneda
- **Estado:** **Confirmada**
- **Contexto:** El código legado carecía de validaciones en servidor y mezclaba `Long (32-bit)`, `Currency` y texto formateado con locale Windows.
- **Decisión:**
  1. **Facturación sin IVA y sin descuentos:** prohibido implementar cálculos de IVA o descuentos en backend, frontend o reportes; el backend valida que toda línea cumpla `precio_tot = cantidad * precio_unit` y `total = SUM(precio_tot)`.
  2. **Moneda y fechas:** moneda `COP`, almacenamiento monetario con 2 decimales (`NUMERIC(14,2)` / `BigDecimal`), zona horaria `America/Bogota`. La presentación visual de 0 o 2 decimales se configurará según documento e interfaz.
- **Consecuencias y riesgos:** Elimina ambigüedades contables y errores de redondeo flotante. Quedan pendientes de confirmación otras reglas comerciales secundarias (mínimo `\$1.000`, `CONTADO`, kardex/unidades, permisos de `Vendedor` sobre maestros) listadas en `legacy-vs-target-rules-matrix.md`.
