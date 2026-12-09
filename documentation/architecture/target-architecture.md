# Propuesta de Arquitectura Destino — Modernización JafethSoft (VB.NET → Java Web)

**Autor:** Arquitecto Principal (`migration-architect`)  
**Fecha de actualización:** 2026-12-09 *(Etapas `E0`–`E3` cerradas e integradas en `main` `37fedb6`; Etapa `E4` `treasury` completada y aprobada por auditoría independiente QA `GO` §17 — `DEC-IMPL-17`)*
**Estado:** **ARQUITECTURA EN EJECUCIÓN SUPERVISADA (`E0`–`E3` EN `main` `37fedb6`; `E4` COMPLETADA Y APROBADA POR QA `GO` §17 EN `feat/wave1-e4-backend-treasury` [`322/322` OK], PENDIENTE COMMIT `E4.4` Y MERGE A `main`; `E5`–`E8` AÚN NO INICIADAS)**

> **Nota sobre versiones y licencias (Gate `E0` cerrado / `DEC-IMPL-13` aprobado `2026-12-02`):** Stack aprobado: `Java 21.0.6 LTS`, **`Spring Boot 4.1.x` (`4.1.3`)** (`ADR-011`, `DEC-GATE-01: Opción B`), `Maven 3.9.9`, `React 19 + Vite + TypeScript + Bootstrap 5.3`, `PostgreSQL 16.3 + Flyway 12.x` (gestionada por BOM de Spring Boot `4.1.3`, `v12.4.0`, Apache 2.0; `database/migrations/` como fuente única, `DEC-GATE-04: Opción A`), **`JasperReports 7.1.1 + jasperreports-openpdf:7.1.1`** (OpenPDF 3.x `MPL-2.0 OR LGPL-2.1+`, 0 AGPL, `DEC-GATE-02: Opción A`) y sesión HTTP `HttpOnly + Secure + SameSite=Lax` + CSRF + `Argon2id` (`ADR-010`, `DEC-GATE-03: Opción A`). Ver detalle en [phase-2-technical-gate.md](../implementation/phase-2-technical-gate.md).

---

## 1. Principios Arquitectónicos y Decisiones Confirmadas

1. **Monolito modular primero *(Dirección técnica aprobada)*:** Dominio cohesivo con fuertes invariantes transaccionales (consecutivos, facturación, abonos, caja menor, anulación con devolución automática de inventario). Un monolito modular en Spring Boot garantiza transacciones ACID locales sin complejidad distribuida.
2. **Sin migración de datos históricos de Access *(Decisión confirmada)*:** Los registros de `jafeth.mdb` son ejemplos residuales tras limpieza intencional; **no se migran datos históricos ni se reconstruyen registros eliminados**. PostgreSQL se construye replicando la estructura normalizada, restricciones, consultas, semillas iniciales y reglas de negocio necesarias.
3. **Inmutabilidad y trazabilidad de operaciones *(Decisión confirmada)*:**
   - Una vez guardadas, las facturas, los egresos y los abonos son **estrictamente inmutables**: no se pueden editar ni modificar, no se pueden eliminar y **únicamente se pueden anular** (exclusivamente por el Administrador).
   - **No existirán endpoints** para editar ni eliminar facturas, egresos ni abonos.
   - La anulación conserva el registro original e incluye obligatoriamente **usuario, fecha, hora y motivo**.
   - Todos los documentos anulados (en interfaz y PDF) mostrarán: aviso superior **`DOCUMENTO ANULADO`**, marca de agua diagonal **`ANULADO`** o **`ANULADA`** según corresponda, y los datos de auditoría (**usuario, fecha, hora y motivo**).
   - Estas restricciones se aplican en **backend y frontend** (Spring Security y reglas de negocio en backend, más controles coherentes en React).
4. **Seguridad y autorización aplicadas en backend y frontend *(Decisión confirmada)*:** Spring Security 7 (`7.1.3` en BOM Spring Boot `4.1.3`) + reglas de negocio en capa `application` hacen cumplir la matriz definitiva de permisos (`01 Administrador`, `02 Contador`, `03 Vendedor`) y las reglas comerciales confirmadas (sin IVA, sin descuentos, monto mínimo `\$1.000` COP en caja menor, prohibición de anular facturas con abonos activos), acompañadas de controles coherentes en React (jamás confiando solo en el frontend).
5. **Asignación atómica y continuidad de consecutivos *(Decisión confirmada)*:** Tabla de control de consecutivos + `SELECT ... FOR UPDATE` dentro de la misma transacción del guardado del documento + restricción `UNIQUE`. Se conservará la continuidad de la numeración del sistema anterior; los números iniciales definitivos serán provistos por el propietario antes de la puesta en producción (no se fijan todavía valores definitivos). Prohibido `MAX(numero) + 1` sin bloqueo transaccional.
6. **Precisión financiera, presentación monetaria y zona horaria *(Decisión confirmada)*:**
   - Moneda **COP**, zona horaria **`America/Bogota`** (`TIMESTAMPTZ` para eventos con hora y `DATE` para fechas calendario como `vencimiento`).
   - **Almacenamiento y cálculo:** `NUMERIC(14,2)` en PostgreSQL y `BigDecimal` en Java (manteniendo 2 decimales exactos).
   - **Presentación (UI y PDF):** mostrar **todos los valores monetarios sin decimales**, redondeando al peso más cercano (`RoundingMode.HALF_UP`, escala `0`) **sin modificar el valor almacenado**.
7. **Reglas transaccionales de Facturación, Abonos e Inventario/Kardex *(Decisión confirmada)*:**
   - Una factura **no puede anularse mientras tenga abonos activos**; el Administrador debe anular primero individualmente cada abono activo asociado.
   - Al confirmarse la anulación de una factura, la anulación y la **devolución automática de inventario** se ejecutan en la **misma transacción** (inmediata, sin segunda autorización), registrando **movimientos compensatorios en el kardex**, conservando el historial original, impidiendo devoluciones duplicadas y dejando el stock disponible de inmediato incluso si existieron ventas posteriores.
   - Las ventas con inventario insuficiente **NO se bloquean**: el sistema permite guardar la factura, muestra una **advertencia visual** de existencias insuficientes, permite stock negativo y registra la salida en el kardex.
8. **Separación estricta de capas:** Prohibido colocar reglas de negocio en controladores REST o componentes React; las entidades JPA nunca se exponen directamente en contratos REST (uso obligatorio de DTOs).

---

## 2. Vista de Contenedores y Flujo General

```mermaid
flowchart TB
    User["Usuario (Navegador Web\nDesktop / Tablet)"] -->|"HTTPS"| FE["Frontend SPA\nReact + Vite + TypeScript + Bootstrap 5\n(frontend/)"]
    FE -->|"REST JSON / PDF\n/api/v1/* (HTTPS + Spring Security)"| BE["Backend Monolito Modular\nJava 21 + Spring Boot 4.1.x + Maven\n(backend/)"]
    BE -->|"JDBC / JPA (HikariCP)\nTransacciones ACID + SELECT FOR UPDATE"| DB[("PostgreSQL\nFlyway Migrations + Semillas\n(database/)")]
    BE -->|"JasperReports Engine\nJRXML + Font Extensions"| PDF["Generador PDF\n(reports/templates/*.jrxml)"]
```

*(Nota: Se retira el pipeline ETL histórico desde `jafeth.mdb` conforme a la decisión confirmada de no migrar registros de Access.)*

---

## 3. Arquitectura del Backend (`backend/`)

### 3.1 Módulos Internos (Monolito Modular)

```text
com.jafethsoft
├── shared/               # Excepciones RFC 7807, auditoría, NumberToWordsService, ConsecutiveService (SELECT FOR UPDATE), MoneyFormatter (redondeo HALF_UP), reloj America/Bogota
├── auth/                 # Sesión HTTP stateful + CSRF SPA, RBAC, usuarios, perfiles (01/02/03), Argon2id (DelegatingPasswordEncoder)
├── catalog/              # Clientes, proveedores, productos, unidades de medida, transportadoras, configuración de empresa
├── inventory/            # Ingresos (EDA), salidas (SDA), movimientos compensatorios por anulación, kardex (permite negativo) y existencias
├── billing/              # Facturas / Cuentas de Cobro (sin IVA, sin descuentos, inmutables), anulación transaccional con validación de abonos y devolución kardex
├── receivables/          # Abonos (inmutables, anulación auditada solo Admin), cartera pendiente (con_deben), ventas por cliente (con_saldos)
├── treasury/             # Caja menor / recibos de egreso (mín. $1.000 COP, inmutables, anulación auditada solo Admin), cierre diario (frm_diario)
└── reporting/            # Servicio JasperReports, plantillas JRXML (rpt_egreso, rpt_factura), Font Extensions, PDF con aviso/marca de agua en anulados
```

### 3.2 Reglas de Dependencia y Capas
- **Capas por módulo:** `web/` (`@RestController`, DTOs `record`, `@Valid`, `@PreAuthorize`, filtros de seguridad) → `application/` (`@Service`, `@Transactional`, reglas de negocio e invariantes) → `domain/` (modelos puros, puertos, enums y excepciones de dominio **sin dependencias de Spring ni JPA**, verificado por ArchUnit `domainLayerShouldNotDependOnSpringOrJpa`) ← `infrastructure/` (entidades JPA `@Entity`, `JpaRepository`/`JdbcClient`, adaptadores y consultas parametrizadas).
- **Fronteras:** `shared`, `auth` y `catalog` no dependen de módulos transaccionales. `billing` coordina con `receivables` (verificar 0 abonos activos antes de anular) y con `inventory` (registrar salida en venta y movimiento compensatorio en anulación dentro de la misma transacción `@Transactional`). `reporting` recibe proyecciones/DTOs desacoplados del modelo físico.

### 3.3 Diseño de Control Atómico de Consecutivos *(Decisión confirmada)*
- **Tabla de control:** `control_consecutivos` (`tipo_documento VARCHAR(30) PK`, `ultimo_numero BIGINT NOT NULL`, `prefijo VARCHAR(10)`, `updated_at TIMESTAMPTZ NOT NULL`).
- **Continuidad productiva:** No se fijan todavía los números iniciales definitivos; en desarrollo y pruebas se utilizarán valores semilla temporales/configurables y, cuando la aplicación esté completamente funcional y lista para salir a producción, se cargarán los números iniciales exactos provistos por el propietario para conservar la continuidad del sistema anterior.
- **Flujo operativo confirmado:**
  1. **Consulta provisional (al abrir formulario):** `GET /api/v1/{recurso}/siguiente-numero-provisional` lee `ultimo_numero + 1` **sin bloquear ni reservar**. La UI muestra este valor etiquetado como *provisional*.
  2. **Asignación definitiva (al guardar):** Dentro del método `@Transactional` que persiste el documento, `ConsecutiveService` ejecuta `SELECT ultimo_numero FROM control_consecutivos WHERE tipo_documento = :tipo FOR UPDATE`, incrementa `nuevo_numero = ultimo_numero + 1`, actualiza `control_consecutivos` e inserta el documento con `numero = nuevo_numero` (respaldado por `UNIQUE (numero)`).
  3. **Concurrencia transparente:** Si otro usuario guardó antes, el bloqueado espera el `COMMIT` del primero, asigna el siguiente número disponible y el backend devuelve el número definitivo en `201 Created`, informándolo claramente en la UI.
  4. **Rollback limpio:** Si la transacción falla, el bloqueo se libera y `ultimo_numero` no avanza (sin saltos fantasma).

### 3.4 Flujo Transaccional de Anulación de Factura y Kardex *(Decisión confirmada)*
Dentro de una única transacción `@Transactional` en `billing` (`POST /api/v1/facturas/{numero}/anular`):
1. Verificar rol `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")`) y `motivo` no vacío.
2. Bloquear la fila de la factura (`SELECT ... FOR UPDATE`) y validar que `estado = 'ACTIVA'` (rechazar con `409 Conflict` si ya está `ANULADA`, evitando devoluciones duplicadas).
3. Consultar `receivables`: validar que existen **0 abonos en estado `'ACTIVO'`** asociados a la factura; si existe al menos uno, abortar con `409 Conflict` indicando que el Administrador debe anular primero individualmente todos los abonos activos.
4. Marcar la factura como `estado = 'ANULADA'` registrando `anulado_por`, `anulado_en` (`America/Bogota`) y `motivo_anulacion` (conservando el registro original).
5. Invocar `inventory` en la **misma transacción** (inmediata, sin segunda autorización) para insertar los **movimientos compensatorios positivos** en el kardex por cada línea de la factura, vinculados a `(factura_id, factura_detalle_id)` con restricción `UNIQUE` en BD para garantizar matemáticamente cero devoluciones duplicadas. Los movimientos originales (`SALIDA`) se preservan intactos y el stock queda disponible de inmediato incluso si existieron ventas posteriores.

---

## 4. Especificación de Seguridad y Matriz Definitiva de Permisos *(Confirmada)*

### 4.1 Roles Confirmados
- `01` — `ADMINISTRADOR` (`ROLE_ADMIN`)
- `02` — `CONTADOR` (`ROLE_ACCOUNTANT`)
- `03` — `VENDEDOR` (`ROLE_SELLER`)

### 4.2 Matriz Definitiva de Permisos Operativos *(Especificación funcional confirmada — vinculante)*

| Acción | `01` Administrador | `02` Contador | `03` Vendedor | Enforcement Backend |
|---|:---:|:---:|:---:|---|
| Consultar todas las operaciones y reportes | **Sí** | **Sí** | **Sí** | `@PreAuthorize("hasAnyRole('ADMIN','ACCOUNTANT','SELLER')")` |
| Crear facturas | **Sí** | **No** | **Sí** | `@PreAuthorize("hasAnyRole('ADMIN','SELLER')")` |
| Crear egresos (caja menor) | **Sí** | **No** | **Sí** | `@PreAuthorize("hasAnyRole('ADMIN','SELLER')")` |
| Registrar abonos | **Sí** | **No** | **Sí** | `@PreAuthorize("hasAnyRole('ADMIN','SELLER')")` |
| Editar operaciones guardadas (facturas, egresos, abonos) | **No** | **No** | **No** | **Sin endpoints `PUT`/`PATCH` de edición operativa** |
| Eliminar operaciones guardadas (facturas, egresos, abonos) | **No** | **No** | **No** | **Sin endpoints `DELETE` operativos** |
| Anular facturas | **Sí** | **No** | **No** | `@PreAuthorize("hasRole('ADMIN')")` + 0 abonos activos + motivo obligatorio |
| Anular egresos | **Sí** | **No** | **No** | `@PreAuthorize("hasRole('ADMIN')")` + motivo obligatorio |
| Anular abonos | **Sí** | **No** | **No** | `@PreAuthorize("hasRole('ADMIN')")` + motivo obligatorio |
| Administrar usuarios y roles | **Sí** | **No** | **No** | `@PreAuthorize("hasRole('ADMIN')")` + no auto-eliminación |

> **Pendiente comercial para Ola 2 (Maestros):** Confirmar si `03 Vendedor` solo consulta maestros (`clientes`, `proveedores`, `productos`, `transportadoras`) o puede crear/editar `clientes` durante la venta (`02 Contador` permanece estrictamente solo lectura; `01 Administrador` tiene acceso administrativo).

### 4.3 Reglas Técnicas Obligatorias de Seguridad e Inmutabilidad
1. Una vez guardadas, las facturas, los egresos y los abonos son inmutables: no se pueden editar ni eliminar (sin `PUT`/`PATCH`/`DELETE` operativos) y **únicamente se pueden anular** por el Administrador.
2. Toda anulación (de factura, egreso o abono) conserva el registro original y registra `anulado_por` (FK usuario), `anulado_en` (`TIMESTAMPTZ`), y `motivo_anulacion` (obligatorio, no vacío).
3. Los documentos anulados se identifican obligatoriamente en consultas y reportes con aviso superior **`DOCUMENTO ANULADO`**, marca de agua diagonal **`ANULADO`** / **`ANULADA`** y bloque de auditoría (**usuario, fecha, hora y motivo**); los abonos anulados se excluyen de totales activos (saldos y cierre diario).
4. Toda restricción de inmutabilidad, roles y reglas comerciales (sin IVA, sin descuentos, mínimo `\$1.000` COP en egresos, validación de abonos activos antes de anular factura) se aplica en **backend y frontend** (enforcement real con Spring Security + capa de servicio, y controles coherentes en React).
5. Contraseñas hasheadas con **`Argon2id`** primario bajo `DelegatingPasswordEncoder` (`m=19456 KiB`, `t=2`, `p=1`, `salt=16`, `hash=32`, + soporte de verificación `{bcrypt}` coste `12`, `0` `{noop}`, `ADR-010`); login sin enumeración de usuarios y con protección contra fuerza bruta/rate limit por IP; 100% consultas parametrizadas.

---

## 5. Diseño de API REST (Lineamientos de Contratos)

- **Versionado:** `/api/v1/...` con OpenAPI 3 (`springdoc-openapi`, deshabilitable en producción).
- **Errores:** RFC 7807 (`application/problem+json` vía `ProblemDetail`), sin filtrar SQL ni stack traces.
- **Restricción estructural de inmutabilidad:** Los recursos `/api/v1/facturas`, `/api/v1/egresos` y `/api/v1/facturas/{numero}/abonos` **no expondrán** verbos `PUT`, `PATCH` ni `DELETE`.

| Módulo | Endpoints proyectados | Roles permitidos |
|---|---|---|
| `auth` *(Piloto)* | `GET /api/v1/auth/csrf`, `POST /api/v1/auth/login`, `POST /api/v1/auth/logout`, `GET /api/v1/auth/me`, `POST /api/v1/auth/change-password` | Público (`csrf`, `login` con CSRF) / Autenticado (`ADR-010`, `DEC-IMPL-14..16`) |
| `auth` *(Ola 2)* | `GET/POST/PUT/PATCH /api/v1/usuarios`, `GET /api/v1/perfiles` | Solo `ADMIN` |
| `treasury` *(Piloto)* | `GET /api/v1/egresos`, `GET /api/v1/egresos/siguiente-numero-provisional`, `GET /api/v1/egresos/{numero}`, `GET /api/v1/egresos/{numero}/pdf` | `ADMIN`, `ACCOUNTANT`, `SELLER` |
| `treasury` *(Piloto)* | `POST /api/v1/egresos` *(valida mínimo `\$1.000` COP en backend)* | `ADMIN`, `SELLER` |
| `treasury` *(Piloto)* | `POST /api/v1/egresos/{numero}/anular` *(requiere `{ motivo }`)* | Solo `ADMIN` |
| `catalog` *(Ola 2)* | `CRUD /api/v1/clientes`, `/api/v1/proveedores`, `/api/v1/productos`, `/api/v1/transportadoras`, `GET/PUT /api/v1/configuracion-empresa` | `ADMIN` *(consulta `ACCOUNTANT`/`SELLER`; escritura `SELLER` por confirmar)* |
| `billing` *(Ola 3)* | `GET /api/v1/facturas`, `GET /api/v1/facturas/siguiente-numero-provisional`, `GET /api/v1/facturas/{numero}`, `GET /api/v1/facturas/{numero}/pdf` | `ADMIN`, `ACCOUNTANT`, `SELLER` |
| `billing` *(Ola 3)* | `POST /api/v1/facturas` *(sin IVA, sin descuentos; permite stock negativo y devuelve alerta de stock insuficiente)* | `ADMIN`, `SELLER` |
| `billing` *(Ola 3)* | `POST /api/v1/facturas/{numero}/anular` *(requiere `{ motivo }`, 0 abonos activos y dispara devolución kardex en misma transacción)* | Solo `ADMIN` |
| `receivables` *(Ola 3–4)* | `GET /api/v1/facturas/{numero}/abonos`, `GET /api/v1/cartera/saldos`, `GET /api/v1/reportes/ventas-cliente` | `ADMIN`, `ACCOUNTANT`, `SELLER` |
| `receivables` *(Ola 3)* | `POST /api/v1/facturas/{numero}/abonos` *(inmutable; sin edición ni borrado)* | `ADMIN`, `SELLER` |
| `receivables` *(Ola 3)* | `POST /api/v1/facturas/{numero}/abonos/{abonoId}/anular` *(requiere `{ motivo }`)* | Solo `ADMIN` |
| `inventory` *(Ola 4)* | `GET /api/v1/ingresos`, `GET /api/v1/ingresos/{consecutivo}`, `GET /api/v1/inventario/existencias`, `GET /api/v1/inventario/kardex`, `POST /api/v1/ingresos` | Según matriz final de inventario |
| `treasury` *(Ola 4)* | `GET /api/v1/cierre-diario?desde=...&hasta=...` | `ADMIN`, `ACCOUNTANT`, `SELLER` |

---

## 6. Modelo de Datos Destino (PostgreSQL + Flyway)

Se replica la estructura necesaria de Access en PostgreSQL limpio (sin datos históricos legados):
- **Claves primarias** `BIGINT GENERATED ALWAYS AS IDENTITY` en todas las tablas + restricciones `UNIQUE` sobre códigos/números de negocio.
- **Tabla `control_consecutivos`** con valores temporales en desarrollo/pruebas; los valores iniciales productivos serán proporcionados por el propietario antes del despliegue a producción para conservar la continuidad del sistema anterior.
- **Tipos exactos:** `NUMERIC(14,2)` para todo valor monetario en COP (Java `BigDecimal`), `NUMERIC(14,3)` para inventario/kardex (admitiendo saldo negativo), `TIMESTAMPTZ` (`America/Bogota`) para fechas con hora y `DATE` para vencimientos.
- **Integridad estricta:** FKs con `ON DELETE RESTRICT` (cero `ON DELETE CASCADE` destructivo sobre documentos financieros), restricciones `CHECK` para `caja_menor.valor >= 1000.00`, estados válidos, consistencia `precio_tot = cantidad * precio_unit` (reforzando ausencia de IVA y descuentos), auditoría obligatoria de anulación y restricción `UNIQUE` en movimientos compensatorios (`(factura_detalle_id, tipo_mov)` donde `tipo_mov = 'ANULACION_VENTA'`) para garantizar cero devoluciones duplicadas.
- **Auditoría integrada:** columnas `created_at`, `created_by` en operaciones, más `estado`, `anulado_por`, `anulado_en`, `motivo_anulacion` en `facturas`, `caja_menor` y **`abonos`** (las consultas de saldos, cartera y cierre diario agregan únicamente abonos en estado `'ACTIVO'`).
- **Semillas Flyway controladas:** perfiles (`01`, `02`, `03`), configuración inicial de empresa, estructura base de `control_consecutivos` y bootstrap seguro de usuario administrador inicial (vía variables de entorno sin secretos en Git).

---

## 7. Arquitectura de Reportes (`reports/` + `reporting`)

- **Reportes activos confirmados:**
  1. `reports/templates/recibo_egreso.jrxml` (equivalente a `rpt_egreso.rpt`) — **incluido en el Piloto**.
  2. `reports/templates/cuenta_cobro.jrxml` (equivalente a `rpt_factura.rpt`) — **incluido en Ola 3**.
  - *`rpt_factura_cont.rpt` queda fuera de la implementación inicial y se conserva solo como referencia histórica.*
- **Presentación monetaria en PDF *(Decisión confirmada)*:** Todos los valores monetarios se muestran **sin decimales**, redondeando al peso más cercano (`RoundingMode.HALF_UP`) sin alterar el valor almacenado en `NUMERIC(14,2)`.
- **Documentos anulados en PDF *(Decisión confirmada)*:**
  - Aviso superior prominente con el texto **`DOCUMENTO ANULADO`**.
  - Marca de agua diagonal con **`ANULADO`** (Recibo de Caja) o **`ANULADA`** (Cuenta de Cobro).
  - Bloque visible de auditoría con **usuario, fecha, hora (`America/Bogota`) y motivo**.
- **Fuentes y parametrización:** JasperReports Font Extensions empaquetadas (fuentes libres compatibles en Linux/Windows) y datos del emisor leídos desde `configuracion_empresa` (sin hardcodear en JRXML).

---

## 8. Arquitectura del Frontend (`frontend/`)

- **Stack aprobado como dirección:** React + Vite + **TypeScript** + Bootstrap 5 + tokens CSS y sistema visual corporativo propio.
- **Organización:** `src/app/` (router, auth context, cliente HTTP con manejo de `401`/`403` y ProblemDetail, layout responsivo), `src/shared/` (design tokens, tablas paginadas, selectores buscables, modales de anulación con motivo obligatorio, formateador COP sin decimales con redondeo al peso más cercano, banner `DOCUMENTO ANULADO` + auditoría, visor/descarga PDF), `src/features/` (`auth`, `treasury`, `catalog`, `billing`, `receivables`, `inventory`).
- **Principio de UI, seguridad y UX operativa:**
  - Las restricciones de inmutabilidad y permisos se aplican en **backend y frontend**: no existen vistas de edición ni botones de borrado para operaciones guardadas; las facturas, egresos y abonos solo permiten consulta, PDF (cuando aplique) y, exclusivamente para `ADMIN`, acción de anulación con motivo obligatorio.
  - En facturación, si un producto tiene stock insuficiente, la interfaz muestra una **advertencia visual clara** sin bloquear el guardado de la factura.
  - En consultas y vistas de detalle de documentos anulados, se muestra el banner superior **`DOCUMENTO ANULADO`**, marca visual de estado **`ANULADO`/`ANULADA`** y la trazabilidad completa (**usuario, fecha, hora y motivo**).
