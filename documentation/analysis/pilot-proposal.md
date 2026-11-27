# Alcance Definitivo Propuesto del Primer Módulo Piloto y Hoja de Ruta

**Responsable:** Arquitecto Principal (`migration-architect`)  
**Fecha de actualización:** 2026-11-27 *(Ronda 2 — incorporando reglas comerciales confirmadas para Caja Menor, presentación monetaria, documentos anulados, consecutivos, facturación/abonos y kardex)*  
**Estado:** **ALCANCE FINAL PROPUESTO PARA REVISIÓN — SIN GATE TÉCNICO NI IMPLEMENTACIÓN INICIADA (ESPERANDO APROBACIÓN EXPLÍCITA)**

---

## 1. Marco de Decisiones Confirmadas que Rigen el Piloto

- **Dirección técnica aprobada (sujeta al Gate técnico de validación de versiones, dependencias y licencias):** Java 21 + Spring Boot 3.x + Maven (monolito modular), React + Vite + TypeScript + Bootstrap 5 + sistema visual corporativo propio, PostgreSQL + Flyway, JasperReports PDF.
- **Piloto aprobado como dirección:** **Autenticación + Layout Web + Caja Menor (Egresos + Recibo PDF)** *(pendiente de autorización explícita para iniciar el Gate técnico de Fase 2)*.
- **Reglas confirmadas cerradas al 100% para el Piloto:**
  1. **NO se migran registros históricos de Access (`jafeth.mdb`)**; PostgreSQL arranca con esquema limpio y semillas iniciales controladas.
  2. **Consecutivos atómicos con `control_consecutivos` + `SELECT ... FOR UPDATE`** en la misma transacción + `UNIQUE`; número provisional al abrir (no reservado) y número definitivo asignado al guardar. Se conservará la continuidad del sistema anterior, pero **no se fijan todavía los números iniciales definitivos** (el propietario los entregará antes de la puesta en producción; en desarrollo/pruebas se usan valores semilla temporales configurables).
  3. **Matriz definitiva de permisos** (`01 Administrador`: consultar todo, crear facturas/egresos/abonos, **anular facturas, egresos y abonos**, administrar usuarios/roles; `02 Contador`: exclusivamente consulta; `03 Vendedor`: consultar todo y crear facturas/egresos/abonos, sin anular ni administrar usuarios) aplicada en **backend y frontend**.
  4. **Inmutabilidad total de operaciones guardadas:** una vez guardadas, las facturas, los egresos y los abonos no se pueden editar ni eliminar (sin endpoints de edición/borrado) y **únicamente se pueden anular** (exclusivamente por `Administrador`), conservando el registro original con `usuario`, `fecha`, `hora` y `motivo`, aplicado en backend y frontend.
  5. **Caja Menor — Monto mínimo confirmado:** **`\$1.000` COP** por egreso (`CHECK (valor >= 1000.00)` + validación en backend y frontend).
  6. **Moneda y presentación confirmadas:** `COP`, zona horaria `America/Bogota`, almacenamiento `NUMERIC(14,2)` en PostgreSQL y `BigDecimal` en Java; **presentación en interfaz y PDF sin decimales**, redondeando al peso más cercano (`HALF_UP`) **sin modificar el valor almacenado**.
  7. **Documentos anulados (UI y PDF) confirmados:** aviso superior **`DOCUMENTO ANULADO`**, marca de agua diagonal **`ANULADO`** (en Recibo de Caja) / **`ANULADA`** (en Cuenta de Cobro), e información de auditoría visible (**usuario, fecha, hora y motivo**).
  8. **Reporte activo del piloto:** `rpt_egreso.rpt` reconstruido manualmente como `recibo_egreso.jrxml`.

---

## 2. Paso Previo Obligatorio al Código (Gate Técnico de Fase 2)

Una vez recibida tu autorización explícita para iniciar el Gate técnico (todavía **no iniciado**), antes de generar el primer archivo Java, React, SQL o JRXML se ejecutará:
1. Validación técnica de versiones exactas, compatibilidad y licencias de Java 21, Spring Boot 3.x, Flyway, PostgreSQL JDBC, `springdoc-openapi`, React, Vite, TypeScript, Bootstrap 5 y **JasperReports / OpenPDF** + fuentes libres para Font Extensions.
2. Definición técnica del transporte de sesión (`HttpOnly Cookie` vs `JWT Bearer` de vida corta) y bootstrap seguro del usuario Administrador inicial (variables de entorno, sin secretos en Git).
3. Publicación del contrato OpenAPI del Piloto y diseño Flyway para revisión antes de delegar codificación paralela (`backend-java`, `frontend-uiux`, `reports-specialist`, `devops`, `qa-security`).

---

## 3. Alcance Definitivo del Piloto (Ola 1)

### 3.1 Bloque A — Plataforma Base y Seguridad (`auth` + `shared` + Shell Frontend)
- **Backend (`backend/`):**
  - Estructura de monolito modular Maven (`shared`, `auth`, `treasury`, `reporting`) con manejo global de errores RFC 7807 (`ProblemDetail`) y reloj estandarizado en `America/Bogota`.
  - Migraciones Flyway iniciales (PostgreSQL limpio, sin ETL de Access): `perfiles` (`01`, `02`, `03`), `usuarios` (`BCrypt`/`Argon2id`), `configuracion_empresa` y `control_consecutivos` (con valores semilla temporales configurables en dev/test; sin fijar consecutivos definitivos de producción).
  - Endpoints de autenticación: `POST /api/v1/auth/login`, `POST /api/v1/auth/logout`, `GET /api/v1/auth/me` (sin enumeración de usuarios y con protección contra intentos fallidos).
  - Servicios transversales: `ConsecutiveService` (`SELECT ... FOR UPDATE` en misma transacción), `MoneyFormatter` (redondeo al peso más cercano `HALF_UP` para presentación sin alterar `BigDecimal` almacenado) y `NumberToWordsService` (conversión corregida a letras en español para COP).
- **Frontend (`frontend/`):**
  - Proyecto React + Vite + TypeScript + Bootstrap 5 + tokens CSS y sistema visual corporativo propio.
  - Pantalla de login, gestión segura de sesión, layout responsivo con barra lateral filtrada por rol, componentes reutilizables (tabla paginada, banner **`DOCUMENTO ANULADO`** + marca de agua/badge `ANULADO` + bloque de auditoría, modal de anulación con motivo obligatorio, formateador COP **sin decimales** con redondeo al peso más cercano, fechas `America/Bogota`, visor/descarga PDF).
- **Entorno local (`devops`):**
  - `docker-compose.yml` para PostgreSQL local + perfiles seguros (`dev`, `test`) sin credenciales en repositorio.

### 3.2 Bloque B — Módulo Vertical: Caja Menor / Egresos (`frm_cajamenor` + `rpt_egreso.rpt`)
- **Modelo PostgreSQL (`caja_menor`):**
  - `id BIGINT IDENTITY PK`, `numero BIGINT UNIQUE NOT NULL`, `nombre VARCHAR(255) NOT NULL`, `valor NUMERIC(14,2) NOT NULL CHECK (valor >= 1000.00)`, `concepto VARCHAR(255) NOT NULL`, `fecha TIMESTAMPTZ NOT NULL`, `letras VARCHAR(255) NOT NULL`, `estado VARCHAR(20) NOT NULL CHECK (estado IN ('ACTIVO','ANULADO'))`, `created_by BIGINT NOT NULL FK`, `created_at TIMESTAMPTZ NOT NULL`, `anulado_por BIGINT FK`, `anulado_en TIMESTAMPTZ`, `motivo_anulacion VARCHAR(500)`, más `CHECK` que exige auditoría completa cuando `estado = 'ANULADO'`.
- **Reglas de negocio en backend y frontend:**
  - **Inmutabilidad:** sin endpoints `PUT`/`PATCH`/`DELETE`; sin vistas de edición ni botones de borrado en React.
  - **Monto mínimo confirmado:** rechazar egresos `< \$1.000` COP tanto en UI como en backend (`400 Bad Request`) y BD (`CHECK`).
  - **Consecutivo provisional vs definitivo:** `GET /api/v1/egresos/siguiente-numero-provisional` devuelve `ultimo_numero + 1` sin reservar; `POST /api/v1/egresos` bloquea `control_consecutivos` con `SELECT ... FOR UPDATE` en la misma transacción, asigna el número definitivo y lo devuelve en `201 Created` (avisando en UI si difiere del provisional).
  - **Permisos exactos en Spring Security y UI:**
    - Consulta y PDF (`GET /api/v1/egresos`, `/{numero}`, `/siguiente-numero-provisional`, `/{numero}/pdf`): `ADMIN`, `ACCOUNTANT`, `SELLER`.
    - Creación (`POST /api/v1/egresos`): `ADMIN`, `SELLER` (`ACCOUNTANT` recibe `403 Forbidden`).
    - Anulación (`POST /api/v1/egresos/{numero}/anular`): **solo `ADMIN`** (`ACCOUNTANT` y `SELLER` reciben `403 Forbidden`); exige `motivo` obligatorio, impide re-anular un egreso ya `ANULADO`, conserva el registro original y guarda usuario, fecha, hora y motivo.
- **Reporte PDF (`reports/templates/recibo_egreso.jrxml`):**
  - Reconstrucción manual en JasperReports/JRXML basada en `rpt_egreso.rpt` con Font Extensions portables y datos del emisor desde `configuracion_empresa`.
  - Valores monetarios presentados **sin decimales** (redondeo al peso más cercano).
  - En egresos anulados: aviso superior **`DOCUMENTO ANULADO`**, marca de agua diagonal **`ANULADO`** y bloque visible de auditoría (**usuario, fecha, hora y motivo**).
  - *Nota sobre insumos:* Se puede construir la plantilla técnica preliminar durante el Piloto, pero el **cierre visual definitivo** de `recibo_egreso.jrxml` requiere recibir la muestra PDF/escaneada de `rpt_egreso`, logo oficial, tamaño físico de papel y datos vigentes del emisor.

### 3.3 Exclusiones Explícitas del Piloto (Quedan para Olas 2–4)
- **NO** incluye migración ni ETL de registros de `jafeth.mdb`.
- **NO** fija números iniciales definitivos de consecutivos para producción (se configurarán antes del despliegue productivo con los valores provistos por el propietario).
- **NO** incluye CRUD de usuarios/maestros, Facturación, Abonos, Ingresos/Kardex ni Cierre Diario.
- **NO** incluye `rpt_factura.rpt` (Ola 3) ni `rpt_factura_cont.rpt` (archivado como referencia histórica).

---

## 4. Criterios Objetivos de Aceptación del Piloto (Verificados por `qa-security`)

- [ ] Gate técnico de versiones y licencias aprobado y documentado antes de fijar `pom.xml` y `package.json`.
- [ ] Build Maven (`backend`) y Vite/TypeScript (`frontend`) reproducibles sin errores ni secretos en Git.
- [ ] Migraciones Flyway ejecutadas desde cero sobre PostgreSQL limpio con 100% de restricciones `PK`/`FK`/`UNIQUE`/`CHECK` validadas (incluyendo `valor >= 1000.00` y auditoría de anulación).
- [ ] Pruebas automatizadas de **Spring Security** confirmando la matriz exacta de los 3 roles (`401`/`403` reales en backend) y pruebas UI confirmando ausencia de edición/borrado y visibilidad correcta por rol.
- [ ] Pruebas de **inmutabilidad** confirmando ausencia total de endpoints/acciones de edición y eliminación de egresos, conservación del registro anulado y obligatoriedad de `usuario`, `fecha`, `hora` y `motivo`.
- [ ] Prueba de **concurrencia** (`SELECT FOR UPDATE`) con múltiples creaciones simultáneas: 0 duplicados, consecutivos estrictamente secuenciales y sin huecos en rollback inducido.
- [ ] Pruebas de **almacenamiento y presentación monetaria**: `NUMERIC(14,2)` / `BigDecimal` intacto en BD, y presentación en UI y PDF **sin decimales** con redondeo `HALF_UP` al peso más cercano; fechas exactas en `America/Bogota`.
- [ ] Pruebas unitarias de `NumberToWordsService` (montos `>= 1000`, millones y ortografía española exacta).
- [ ] PDF `Recibo de Caja` generado desde `GET /api/v1/egresos/{numero}/pdf` validado por `qa-security` (incluyendo para anulados: aviso superior `DOCUMENTO ANULADO`, marca de agua diagonal `ANULADO` y auditoría completa) y aprobado visualmente por el propietario una vez entregados los insumos.

---

## 5. Hoja de Ruta Actualizada por Olas (Sin Migración Histórica)

```mermaid
flowchart LR
    G0["Gate Pre-Fase 2\nAprobación explícita\n+ Versiones/Licencias"] --> W1["Ola 1 (Piloto)\nAuth/RBAC + Layout\n+ Caja Menor (>= $1.000)\n+ Recibo PDF"]
    W1 --> W2["Ola 2 (Maestros)\nUsuarios/Roles\nClientes, Proveedores\nProductos, Transportadoras"]
    W2 --> W3["Ola 3 (Core Ventas)\nFacturación (sin IVA/desc.)\n+ Cuenta de Cobro PDF\n+ Abonos (anulación Admin)"]
    W3 --> W4["Ola 4 (Kardex y Control)\nIngresos EDA / Kardex\nDevolución auto + Stock neg.\nSaldos, Diario + Corte"]
```

| Ola | Alcance funcional | Pendientes que deben cerrarse antes de iniciar/cerrar cada ola |
|---|---|---|
| **Ola 1 (Piloto)** | Auth/RBAC, Layout React+TS+Bootstrap 5, `control_consecutivos` (`FOR UPDATE`), **Caja Menor (`>= \$1.000` COP, presentación sin decimales, anulados con `DOCUMENTO ANULADO` + marca `ANULADO`) + `recibo_egreso.jrxml`**. | **Reglas comerciales 100% cerradas.** Requiere aprobación explícita para iniciar Gate técnico (`PD-01`/`PD-02`), e insumos visuales (`PD-03`: muestra `rpt_egreso`, logo, papel, datos emisor) para cierre visual del PDF. |
| **Ola 2 (Maestros)** | CRUD Usuarios (corrigiendo edición rota), Clientes, Proveedores, Productos (medidas normalizadas) y Transportadoras (si se aprueba CRUD); configuración de empresa. | Cerrar `PD-04`: permisos de `Vendedor` sobre maestros, CRUD `transportadoras`, decisión sobre `Vendedores`/`ciudades` y catálogo oficial de unidades de medida. |
| **Ola 3 (Core Ventas)** | Facturación / Cuentas de Cobro (sin IVA, sin descuentos, `FOR UPDATE`, stock insuficiente permitido con advertencia visual, inmutable, anulación solo Admin condicionada a **0 abonos activos** + devolución inmediata de inventario en misma transacción), **`cuenta_cobro.jrxml`** (anulados con `DOCUMENTO ANULADO` + marca `ANULADA`) y **Abonos** (inmutables, anulación individual solo Admin). | Cerrar `PD-05` (`CONTADO`, mínimo `\$1.000`/línea, edición de precio por rol, sufijo letras) y `PD-06` (muestras PDF de `rpt_factura`, papel, firma `"Autorizado"`, textos legales vigentes). |
| **Ola 4 (Kardex, Consultas y Puesta en Producción)** | Ingresos (`EDA`) + Kardex real completo (stock negativo permitido + movimientos compensatorios sin duplicados + historial inmutable), Cartera/Saldos (`con_deben`), Ventas por Cliente (`con_saldos`), Cierre Diario (`frm_diario`) y configuración final de consecutivos productivos. | Recibir `PD-07`: números iniciales definitivos de `control_consecutivos` proporcionados por el propietario cuando la aplicación esté completamente funcional, antes de salir a producción. |
