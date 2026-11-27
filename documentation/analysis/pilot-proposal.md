# Alcance Definitivo Propuesto del Primer Módulo Piloto y Hoja de Ruta

**Responsable:** Arquitecto Principal (`migration-architect`)  
**Fecha de actualización:** 2026-11-27 *(incorporando decisiones del propietario previas a Fase 2)*  
**Estado:** **ALCANCE FINAL PROPUESTO PARA REVISIÓN Y APROBACIÓN EXPLÍCITA (SIN IMPLEMENTACIÓN INICIADA)**

---

## 1. Marco de Aprobación Actual

- **Dirección técnica aprobada (sujeta a validación técnica de versiones, dependencias y licencias):** Java 21 + Spring Boot 3.x + Maven (monolito modular), React + Vite + TypeScript + Bootstrap 5 + sistema visual corporativo propio, PostgreSQL + Flyway, JasperReports PDF.
- **Piloto aprobado como dirección:** **Autenticación + Layout Web + Caja Menor (Egresos + Recibo PDF)**, sujeto a validación técnica previa y a tu aprobación explícita del alcance final y de las reglas comerciales pendientes.
- **Decisiones confirmadas que ya rigen el Piloto:**
  1. **NO se migran registros históricos de Access (`jafeth.mdb`)**; se crea un esquema limpio en PostgreSQL con semillas iniciales controladas.
  2. **Consecutivos atómicos con tabla de control (`control_consecutivos`) + `SELECT ... FOR UPDATE`** en la misma transacción + `UNIQUE`; número provisional al abrir (no reservado) y número definitivo asignado al guardar.
  3. **Matriz definitiva de permisos** (`01 Administrador`: consultar todo, crear facturas/egresos/abonos, **anular facturas, egresos y abonos**, administrar usuarios/roles; `02 Contador`: exclusivamente consulta; `03 Vendedor`: consultar todo y crear facturas/egresos/abonos, sin anular ni administrar usuarios) aplicada en **backend y frontend** (enforcement obligatorio en Spring Security).
  4. **Inmutabilidad total de operaciones guardadas:** una vez guardadas, las facturas, los egresos y los abonos no se pueden editar ni eliminar (sin endpoints de edición/borrado) y **únicamente se pueden anular** (exclusivamente por `Administrador`), conservando el registro original con `usuario`, `fecha`, `hora` y `motivo`, aplicado en backend y frontend.
  5. **Moneda COP con 2 decimales de almacenamiento (`NUMERIC(14,2)`) y zona horaria `America/Bogota`.**
  6. **Reporte activo del piloto:** `rpt_egreso.rpt` reconstruido manualmente como `recibo_egreso.jrxml`.

---

## 2. Paso Previo Obligatorio al Código (Gate Técnico de Fase 2)

Antes de generar el primer archivo Java, React, SQL o JRXML del piloto (una vez recibida tu aprobación explícita), se ejecutará el **Gate Técnico de Versiones y Licencias**:
1. Validar versiones exactas compatibles de Java 21, Spring Boot 3.x, Flyway, PostgreSQL JDBC, `springdoc-openapi`, React, Vite, TypeScript y Bootstrap 5.
2. Validar compatibilidad y licencia de **JasperReports** (evaluando `6.21.x` LGPL vs `7.x` con Java 21 / Jakarta / OpenPDF) y de las fuentes tipográficas libres para Font Extensions.
3. Definir transporte de autenticación web (`HttpOnly Cookie` vs `JWT Bearer` de vida corta) y mecanismo seguro de usuario Administrador inicial (bootstrap por variables de entorno, sin secretos en Git).
4. Publicar el contrato OpenAPI inicial del piloto y el esquema Flyway propuesto para revisión antes de la codificación paralela (`backend-java`, `frontend-uiux`, `reports-specialist`, `devops`, `qa-security`).

---

## 3. Alcance Definitivo del Piloto (Ola 1)

### 3.1 Bloque A — Plataforma Base y Seguridad (`auth` + `shared` + Shell Frontend)
- **Backend (`backend/`):**
  - Estructura de monolito modular Maven (`shared`, `auth`, `treasury`, `reporting`) con manejo global de errores RFC 7807 (`ProblemDetail`) y reloj estandarizado en `America/Bogota`.
  - Migraciones Flyway iniciales (en PostgreSQL limpio, sin ETL de Access): `perfiles` (`01`, `02`, `03`), `usuarios` (con `BCrypt`/`Argon2id`), `configuracion_empresa` y `control_consecutivos`.
  - Endpoints de autenticación: `POST /api/v1/auth/login`, `POST /api/v1/auth/logout`, `GET /api/v1/auth/me` (sin enumeración de usuarios y con protección contra intentos fallidos).
  - Servicio transversal `ConsecutiveService` (`SELECT ... FOR UPDATE` en misma transacción) y `NumberToWordsService` (conversión corregida a letras en español para COP, eliminando los defectos de `simbolos()`).
- **Frontend (`frontend/`):**
  - Proyecto React + Vite + TypeScript + Bootstrap 5 + tokens CSS y sistema visual corporativo propio.
  - Pantalla de login, gestión segura de sesión, layout responsivo con barra lateral filtrada por rol, componentes reutilizables (tabla paginada, badges de estado, modal de anulación con motivo obligatorio, formateador COP y fechas `es-CO`, visor/descarga PDF).
- **Entorno local (`devops`):**
  - `docker-compose.yml` para PostgreSQL local + perfiles seguros (`dev`, `test`) sin credenciales en repositorio.

### 3.2 Bloque B — Módulo Vertical: Caja Menor / Egresos (`frm_cajamenor` + `rpt_egreso.rpt`)
- **Modelo PostgreSQL (`caja_menor`):**
  - `id BIGINT IDENTITY PK`, `numero BIGINT UNIQUE NOT NULL`, `nombre VARCHAR(255) NOT NULL`, `valor NUMERIC(14,2) NOT NULL CHECK (valor > 0)`, `concepto VARCHAR(255) NOT NULL`, `fecha TIMESTAMPTZ NOT NULL`, `letras VARCHAR(255) NOT NULL`, `estado VARCHAR(20) NOT NULL CHECK (estado IN ('ACTIVO','ANULADO'))`, `created_by BIGINT NOT NULL FK`, `created_at TIMESTAMPTZ NOT NULL`, `anulado_por BIGINT FK`, `anulado_en TIMESTAMPTZ`, `motivo_anulacion VARCHAR(500)`, más `CHECK` que exige auditoría completa cuando `estado = 'ANULADO'`.
- **Reglas de negocio en backend:**
  - **Sin endpoints de edición ni eliminación** (`PUT`/`PATCH`/`DELETE` inexistentes).
  - **Consecutivo provisional vs definitivo:** `GET /api/v1/egresos/siguiente-numero-provisional` devuelve `ultimo_numero + 1` sin reservar; `POST /api/v1/egresos` adquiere bloqueo `FOR UPDATE` en `control_consecutivos`, asigna el número definitivo en la misma transacción y lo retorna en la respuesta (la UI avisa claramente si cambió respecto al provisional).
  - **Permisos exactos en Spring Security:**
    - `GET /api/v1/egresos`, `GET /api/v1/egresos/{numero}`, `GET /api/v1/egresos/siguiente-numero-provisional`, `GET /api/v1/egresos/{numero}/pdf`: `ADMIN`, `ACCOUNTANT`, `SELLER`.
    - `POST /api/v1/egresos`: `ADMIN`, `SELLER` (`ACCOUNTANT` recibe `403 Forbidden`).
    - `POST /api/v1/egresos/{numero}/anular`: **solo `ADMIN`** (`ACCOUNTANT` y `SELLER` reciben `403 Forbidden`); exige `motivo` obligatorio, impide re-anular un egreso ya `ANULADO`, conserva el registro original y guarda usuario, fecha/hora y motivo.
  - **Validación de monto mínimo:** aplicar regla que confirme el propietario (`>= \$1.000` legado vs `> 0`, pendiente de confirmación en matriz de pendientes).
- **Reporte PDF (`reports/templates/recibo_egreso.jrxml`):**
  - Reconstrucción manual en JasperReports/JRXML basada en `rpt_egreso.rpt` con Font Extensions portables y datos del emisor desde `configuracion_empresa`.
  - Identificación clara de recibos `ANULADO` mediante marca de agua visible y bloque de auditoría (sujeto a confirmación final de política visual).
  - *Nota:* El diseño visual definitivo de `recibo_egreso.jrxml` requiere recibir la muestra PDF/escaneada, logo oficial y tamaño físico de papel del propietario; puede avanzarse con plantilla técnica preliminar durante desarrollo y cerrarse visualmente al recibir los insumos.

### 3.3 Exclusiones Explícitas del Piloto (Quedan para Olas 2–4)
- **NO** incluye migración ni ETL de registros de `jafeth.mdb`.
- **NO** incluye CRUD de usuarios/maestros (`clientes`, `proveedores`, `productos`, `transportadoras`) ni Facturación, Abonos, Ingresos/Kardex o Cierre Diario.
- **NO** incluye `rpt_factura.rpt` (Ola 3) ni `rpt_factura_cont.rpt` (archivado como referencia histórica).

---

## 4. Criterios Objetivos de Aceptación del Piloto (Verificados por `qa-security`)

- [ ] Gate técnico de versiones y licencias documentado y aprobado antes de fijar `pom.xml` y `package.json`.
- [ ] Build Maven (`backend`) y Vite/TypeScript (`frontend`) reproducibles sin errores ni secretos en Git.
- [ ] Migraciones Flyway ejecutadas desde cero sobre PostgreSQL limpio con 100% de restricciones `PK`/`FK`/`UNIQUE`/`CHECK` validadas.
- [ ] Pruebas automatizadas de **Spring Security** confirmando la matriz exacta de los 3 roles (`401`/`403` reales en backend, no solo UI).
- [ ] Pruebas de **inmutabilidad** confirmando ausencia total de edición/borrado de egresos y exigencia de motivo/auditoría al anular.
- [ ] Prueba de **concurrencia** (`SELECT FOR UPDATE`) con múltiples creaciones simultáneas: 0 duplicados, consecutivos estrictamente secuenciales y sin huecos en rollback inducido.
- [ ] Pruebas unitarias de `NumberToWordsService` (incluyendo montos `< 1000`, millones y ortografía exacta) y precisión `COP` 2 decimales en `America/Bogota`.
- [ ] PDF `Recibo de Caja` generado desde `GET /api/v1/egresos/{numero}/pdf` validado en contenido, cálculos, fuentes y marca visual de `ANULADO` por `qa-security` y aprobado visualmente por el propietario.

---

## 5. Hoja de Ruta Actualizada por Olas (Sin Migración Histórica)

```mermaid
flowchart LR
    G0["Gate Pre-Fase 2\nAprobación comercial\n+ Versiones/Licencias"] --> W1["Ola 1 (Piloto)\nAuth/RBAC + Layout\n+ Caja Menor\n+ Recibo PDF"]
    W1 --> W2["Ola 2 (Maestros)\nUsuarios/Roles\nClientes, Proveedores\nProductos, Transportadoras"]
    W2 --> W3["Ola 3 (Core Ventas)\nFacturación (sin IVA/desc.)\n+ Cuenta de Cobro PDF\n+ Abonos (anulación Admin)"]
    W3 --> W4["Ola 4 (Inventario y Control)\nIngresos EDA / Kardex\nSaldos, Ventas/Cliente\nCierre Diario + Puesta en marcha"]
```

| Ola | Alcance funcional | Pendientes que deben cerrarse antes de iniciar cada ola |
|---|---|---|
| **Ola 1 (Piloto)** | Auth/RBAC, Layout React+TS+Bootstrap 5, `control_consecutivos`, **Caja Menor + `recibo_egreso.jrxml`**. | Confirmar monto mínimo en egresos, consecutivo inicial, formato visual 0 vs 2 decimales, política de marca de agua en anulados; entregar muestra PDF y logo para cierre visual de `recibo_egreso.jrxml`. |
| **Ola 2 (Maestros)** | CRUD Usuarios (corrigiendo edición rota), Clientes, Proveedores, Productos (medidas normalizadas) y Transportadoras (si se aprueba CRUD); configuración de empresa. | Confirmar permisos de `Vendedor` sobre maestros, catálogo oficial de unidades de medida, decisión comercial sobre `transportadoras`, `Vendedores` y `ciudades`. |
| **Ola 3 (Core Ventas)** | Facturación / Cuentas de Cobro (sin IVA, sin descuentos, consecutivos `SELECT FOR UPDATE`, inmutable, anulación auditada solo Admin), **`cuenta_cobro.jrxml`** y **Abonos** (inmutables, sin edición/borrado, con anulación auditada exclusiva de Admin). | Confirmar regla `CONTADO`, mínimo `\$1.000` por línea, edición de precio unitario por rol, flujo al anular factura con abonos activos; entregar muestra PDF de `rpt_factura`, papel físico, datos tributarios/legales vigentes y firma `"Autorizado"`. |
| **Ola 4 (Inventario y Consultas)** | Ingresos (`EDA`) + Kardex real + movimientos compensatorios por anulación, Cartera/Saldos (`con_deben`), Ventas por Cliente (`con_saldos`), Cierre Diario (`frm_diario`) y despliegue controlado (sin ETL histórico). | Confirmar si control de stock en venta es bloqueante o advertencia, si `movimientos` compensatorios aplican en anulación de factura, y definir consecutivos iniciales de salida a producción. |
