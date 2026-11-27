# Propuesta de Arquitectura Destino — Modernización JafethSoft (VB.NET → Java Web)

**Autor:** Arquitecto Principal (`migration-architect`)  
**Fecha de actualización:** 2026-11-27 *(incorporando decisiones del propietario previas a Fase 2)*  
**Estado:** **DIRECCIÓN TÉCNICA APROBADA — SUJETA A VALIDACIÓN DE VERSIONES/LICENCIAS Y CIERRE DE REGLAS COMERCIALES ANTES DE IMPLEMENTACIÓN**

> **Nota sobre versiones y licencias:** La dirección tecnológica está aprobada (`Java 21`, `Spring Boot 3.x`, `Maven`, `React + Vite + TypeScript`, `Bootstrap 5`, `PostgreSQL + Flyway`, `JasperReports`, monolito modular). Antes de escribir código en Fase 2 se validarán y fijarán las versiones menores exactas y licencias (especialmente JasperReports / OpenPDF y dependencias Maven/npm).

---

## 1. Principios Arquitectónicos y Decisiones Confirmadas

1. **Monolito modular primero *(Dirección técnica aprobada)*:** Dominio cohesivo con fuertes invariantes transaccionales (consecutivos, facturación, abonos, caja menor, inventario). Un monolito modular en Spring Boot garantiza transacciones ACID locales sin complejidad distribuida.
2. **Sin migración de datos históricos de Access *(Decisión confirmada)*:** Los registros de `jafeth.mdb` son ejemplos residuales tras limpieza intencional; **no se migran datos históricos ni se reconstruyen registros eliminados**. PostgreSQL se construye replicando la estructura normalizada, restricciones, consultas, semillas iniciales y reglas de negocio necesarias.
3. **Inmutabilidad y trazabilidad de operaciones *(Decisión confirmada)*:**
   - Una vez guardadas, las facturas, los egresos y los abonos son **estrictamente inmutables**: no se pueden editar ni modificar, no se pueden eliminar y **únicamente se pueden anular** (exclusivamente por el Administrador).
   - **No existirán endpoints** para editar ni eliminar facturas, egresos ni abonos.
   - La anulación conserva el registro original e incluye obligatoriamente **usuario, fecha, hora y motivo**.
   - Los documentos y abonos anulados se identifican claramente en consultas y reportes.
   - Estas restricciones se aplican en **backend y frontend** (mediante Spring Security y reglas de negocio en backend, y controles coherentes en React).
4. **Seguridad y autorización aplicadas en backend y frontend *(Decisión confirmada)*:** Spring Security 6 + reglas de negocio en capa `application` hacen cumplir la matriz definitiva de permisos (`01 Administrador`, `02 Contador`, `03 Vendedor`) y las reglas comerciales (sin IVA, sin descuentos), acompañadas de controles coherentes en React (jamás confiando solo en el frontend).
5. **Asignación atómica de consecutivos *(Decisión confirmada)*:** Tabla de control de consecutivos + `SELECT ... FOR UPDATE` dentro de la misma transacción del guardado del documento + restricción `UNIQUE` en la columna de número de documento. Prohibido `MAX(numero) + 1` sin bloqueo transaccional.
6. **Precisión financiera y temporal *(Decisión confirmada)*:** Moneda **COP**, almacenamiento monetario en **`NUMERIC(14,2)`** (`BigDecimal` con 2 decimales), zona horaria **`America/Bogota`**, `TIMESTAMPTZ` para eventos con hora y `DATE` para fechas calendario (`vencimiento`).
7. **Separación estricta de capas:** Prohibido colocar reglas de negocio en controladores REST o componentes React; las entidades JPA nunca se exponen directamente en contratos REST (uso obligatorio de DTOs).

---

## 2. Vista de Contenedores y Flujo General

```mermaid
flowchart TB
    User["Usuario (Navegador Web\nDesktop / Tablet)"] -->|"HTTPS"| FE["Frontend SPA\nReact + Vite + TypeScript + Bootstrap 5\n(frontend/)"]
    FE -->|"REST JSON / PDF\n/api/v1/* (HTTPS + Spring Security)"| BE["Backend Monolito Modular\nJava 21 + Spring Boot 3.x + Maven\n(backend/)"]
    BE -->|"JDBC / JPA (HikariCP)\nTransacciones ACID + SELECT FOR UPDATE"| DB[("PostgreSQL\nFlyway Migrations + Semillas\n(database/)")]
    BE -->|"JasperReports Engine\nJRXML + Font Extensions"| PDF["Generador PDF\n(reports/templates/*.jrxml)"]
```

*(Nota: Se retira el pipeline ETL histórico desde `jafeth.mdb` conforme a la decisión confirmada de no migrar registros de Access.)*

---

## 3. Arquitectura del Backend (`backend/`)

### 3.1 Módulos Internos (Monolito Modular)

```text
com.jafethsoft
├── shared/               # Excepciones RFC 7807, auditoría, NumberToWordsService, ConsecutiveService (SELECT FOR UPDATE), reloj America/Bogota
├── auth/                 # Login, sesión/JWT, RBAC, usuarios, perfiles (01/02/03), política BCrypt/Argon2
├── catalog/              # Clientes, proveedores, productos, unidades de medida, transportadoras, configuración de empresa
├── inventory/            # Ingresos (EDA), salidas (SDA), movimientos compensatorios, kardex y existencias
├── billing/              # Facturas / Cuentas de Cobro (sin IVA, sin descuentos, inmutables), anulación auditada solo Admin
├── receivables/          # Abonos (inmutables, anulación auditada solo Admin), cartera pendiente (con_deben), ventas por cliente (con_saldos)
├── treasury/             # Caja menor / recibos de egreso (inmutables, anulación auditada solo Admin), cierre diario (frm_diario)
└── reporting/            # Servicio JasperReports, plantillas JRXML (rpt_egreso, rpt_factura), Font Extensions, PDF
```

### 3.2 Reglas de Dependencia y Capas
- **Capas por módulo:** `web/` (`@RestController`, DTOs `record`, `@Valid`, `@PreAuthorize`) → `application/` (`@Service`, `@Transactional`, reglas de negocio e invariantes) → `domain/` (entidades JPA, enums, excepciones de dominio) → `infrastructure/` (`JpaRepository`, consultas parametrizadas).
- **Fronteras:** `shared`, `auth` y `catalog` no dependen de módulos transaccionales. `reporting` recibe proyecciones/DTOs desacoplados del modelo físico.

### 3.3 Diseño de Control Atómico de Consecutivos *(Decisión confirmada)*
- **Tabla de control:** `control_consecutivos` (`tipo_documento VARCHAR(30) PK`, `ultimo_numero BIGINT NOT NULL`, `prefijo VARCHAR(10)`, `updated_at TIMESTAMPTZ NOT NULL`).
- **Flujo operativo confirmado:**
  1. **Consulta provisional (al abrir formulario):** `GET /api/v1/{recurso}/siguiente-numero-provisional` lee `ultimo_numero + 1` **sin bloquear ni reservar**. La UI muestra este valor etiquetado claramente como *provisional*.
  2. **Asignación definitiva (al guardar):** Dentro del método `@Transactional` que persiste el documento, `ConsecutiveService` ejecuta `SELECT ultimo_numero FROM control_consecutivos WHERE tipo_documento = :tipo FOR UPDATE`, incrementa `nuevo_numero = ultimo_numero + 1`, actualiza `control_consecutivos` e inserta el documento con `numero = nuevo_numero` (respaldado por `UNIQUE (numero)`).
  3. **Concurrencia transparente:** Si otro usuario guardó antes, el bloqueado espera el `COMMIT` del primero, asigna el siguiente número disponible y el backend devuelve el número definitivo asignado en la respuesta `201 Created`, que la interfaz informa claramente al usuario.
  4. **Rollback limpio:** Si la transacción falla por cualquier validación o error, el bloqueo se libera y `ultimo_numero` no avanza (sin saltos fantasma).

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
| Anular facturas | **Sí** | **No** | **No** | `@PreAuthorize("hasRole('ADMIN')")` + motivo obligatorio |
| Anular egresos | **Sí** | **No** | **No** | `@PreAuthorize("hasRole('ADMIN')")` + motivo obligatorio |
| Anular abonos | **Sí** | **No** | **No** | `@PreAuthorize("hasRole('ADMIN')")` + motivo obligatorio |
| Administrar usuarios y roles | **Sí** | **No** | **No** | `@PreAuthorize("hasRole('ADMIN')")` + no auto-eliminación |

> **Pendiente comercial para Ola 2 (Maestros):** Confirmar si `03 Vendedor` solo consulta maestros (`clientes`, `proveedores`, `productos`, `transportadoras`) o puede crear/editar `clientes` durante la venta (`02 Contador` permanece estrictamente solo lectura; `01 Administrador` tiene acceso administrativo).

### 4.3 Reglas Técnicas Obligatorias de Seguridad e Inmutabilidad
1. Una vez guardadas, las facturas, los egresos y los abonos son inmutables: no se pueden editar ni eliminar (sin `PUT`/`PATCH`/`DELETE` operativos) y **únicamente se pueden anular** por el Administrador.
2. Toda anulación (de factura, egreso o abono) conserva el registro original y registra `anulado_por` (FK usuario), `anulado_en` (`TIMESTAMPTZ`), y `motivo_anulacion` (obligatorio, no vacío).
3. Los documentos y abonos anulados se identifican inequívocamente en todas las consultas, tablas de UI y reportes PDF, y se excluyen de totales activos (saldos pendientes, cierre diario).
4. Toda restricción de inmutabilidad, roles y reglas comerciales (sin IVA, sin descuentos, validaciones de montos/estados) se aplica en **backend y frontend** (enforcement real con Spring Security + capa de servicio, y controles coherentes en React).
5. Contraseñas hasheadas con **BCrypt** (cost >= 12) o **Argon2id**; login sin enumeración de usuarios y con protección contra fuerza bruta; 100% consultas parametrizadas.

---

## 5. Diseño de API REST (Lineamientos de Contratos)

- **Versionado:** `/api/v1/...` con OpenAPI 3 (`springdoc-openapi`, deshabilitable en producción).
- **Errores:** RFC 7807 (`application/problem+json` vía `ProblemDetail`), sin filtrar SQL ni stack traces.
- **Restricción estructural de inmutabilidad:** Los recursos `/api/v1/facturas`, `/api/v1/egresos` y `/api/v1/facturas/{numero}/abonos` **no expondrán** verbos `PUT`, `PATCH` ni `DELETE`.

| Módulo | Endpoints proyectados | Roles permitidos |
|---|---|---|
| `auth` *(Piloto)* | `POST /api/v1/auth/login`, `POST /api/v1/auth/logout`, `GET /api/v1/auth/me` | Público (login) / Autenticado |
| `auth` *(Ola 2)* | `GET/POST/PUT/PATCH /api/v1/usuarios`, `GET /api/v1/perfiles` | Solo `ADMIN` |
| `treasury` *(Piloto)* | `GET /api/v1/egresos`, `GET /api/v1/egresos/siguiente-numero-provisional`, `GET /api/v1/egresos/{numero}`, `GET /api/v1/egresos/{numero}/pdf` | `ADMIN`, `ACCOUNTANT`, `SELLER` |
| `treasury` *(Piloto)* | `POST /api/v1/egresos` | `ADMIN`, `SELLER` |
| `treasury` *(Piloto)* | `POST /api/v1/egresos/{numero}/anular` *(requiere `{ motivo }`)* | Solo `ADMIN` |
| `catalog` *(Ola 2)* | `CRUD /api/v1/clientes`, `/api/v1/proveedores`, `/api/v1/productos`, `/api/v1/transportadoras`, `GET/PUT /api/v1/configuracion-empresa` | `ADMIN` *(y consulta para `ACCOUNTANT`/`SELLER`; escritura de `SELLER` por confirmar)* |
| `billing` *(Ola 3)* | `GET /api/v1/facturas`, `GET /api/v1/facturas/siguiente-numero-provisional`, `GET /api/v1/facturas/{numero}`, `GET /api/v1/facturas/{numero}/pdf` | `ADMIN`, `ACCOUNTANT`, `SELLER` |
| `billing` *(Ola 3)* | `POST /api/v1/facturas` *(validado en backend: sin IVA, sin descuentos)* | `ADMIN`, `SELLER` |
| `billing` *(Ola 3)* | `POST /api/v1/facturas/{numero}/anular` *(requiere `{ motivo }`)* | Solo `ADMIN` |
| `receivables` *(Ola 3–4)* | `GET /api/v1/facturas/{numero}/abonos`, `GET /api/v1/cartera/saldos`, `GET /api/v1/reportes/ventas-cliente` | `ADMIN`, `ACCOUNTANT`, `SELLER` |
| `receivables` *(Ola 3)* | `POST /api/v1/facturas/{numero}/abonos` *(inmutable; sin edición ni borrado)* | `ADMIN`, `SELLER` |
| `receivables` *(Ola 3)* | `POST /api/v1/facturas/{numero}/abonos/{abonoId}/anular` *(requiere `{ motivo }`)* | Solo `ADMIN` |
| `inventory` *(Ola 4)* | `GET /api/v1/ingresos`, `GET /api/v1/ingresos/{consecutivo}`, `GET /api/v1/inventario/existencias`, `POST /api/v1/ingresos` | Según matriz final de inventario |
| `treasury` *(Ola 4)* | `GET /api/v1/cierre-diario?desde=...&hasta=...` | `ADMIN`, `ACCOUNTANT`, `SELLER` |

---

## 6. Modelo de Datos Destino (PostgreSQL + Flyway)

Se replica la estructura necesaria de Access en PostgreSQL limpio (sin datos históricos legados):
- **Claves primarias** `BIGINT GENERATED ALWAYS AS IDENTITY` en todas las tablas + restricciones `UNIQUE` sobre códigos/números de negocio.
- **Tabla `control_consecutivos`** inicializada mediante migración Flyway (p. ej. `CAJA_MENOR` en `0` → primer recibo `1`; `FACTURA` en `999` → primera factura `1000` o según semilla inicial confirmada; `CLIENTE` en `999` → `1000`; `INGRESO` en `0` → `EDA1`).
- **Tipos exactos:** `NUMERIC(14,2)` para todo valor monetario en COP, `NUMERIC(14,3)` para inventario/kardex, `TIMESTAMPTZ` (`America/Bogota`) para fechas con hora y `DATE` para vencimientos.
- **Integridad estricta:** FKs con `ON DELETE RESTRICT` (cero `ON DELETE CASCADE` destructivo sobre documentos financieros), restricciones `CHECK` para montos `> 0` / `>= 0`, estados válidos y consistencia `precio_tot = cantidad * precio_unit` (garantizando ausencia de IVA y descuentos a nivel BD también).
- **Auditoría integrada:** columnas `created_at`, `created_by` en operaciones, más `estado`, `anulado_por`, `anulado_en`, `motivo_anulacion` en `facturas`, `caja_menor` y **`abonos`** (las consultas de saldos, cartera y cierre diario agregan únicamente abonos en estado `'ACTIVO'`).
- **Semillas Flyway controladas:** perfiles (`01`, `02`, `03`), tabla `control_consecutivos`, configuración inicial de empresa y mecanismo seguro de usuario administrador inicial (vía variable de entorno / bootstrap controlado sin contraseñas hardcodeadas en Git).

---

## 7. Arquitectura de Reportes (`reports/` + `reporting`)

- **Reportes activos confirmados:**
  1. `reports/templates/recibo_egreso.jrxml` (equivalente a `rpt_egreso.rpt`) — **incluido en el Piloto**.
  2. `reports/templates/cuenta_cobro.jrxml` (equivalente a `rpt_factura.rpt`) — **incluido en Ola 3**.
  - *`rpt_factura_cont.rpt` queda fuera de la implementación inicial y se conserva solo como referencia histórica.*
- **Fuentes y portabilidad:** JasperReports Font Extensions empaquetadas (fuentes libres compatibles en Linux/Windows).
- **Parametrización del emisor:** razón social, NIT, régimen, dirección, teléfonos, email, textos legales, logo y firma se leen de `configuracion_empresa` (sin hardcodear en JRXML).
- **Documentos anulados *(propuesta recomendada pendiente de confirmación final)*:** marca de agua diagonal visible `"ANULADO"` / `"ANULADA"` + bloque de auditoría de anulación (usuario, fecha/hora, motivo) en el PDF.

---

## 8. Arquitectura del Frontend (`frontend/`)

- **Stack aprobado como dirección:** React + Vite + **TypeScript** + Bootstrap 5 + tokens CSS y sistema visual corporativo propio.
- **Organización:** `src/app/` (router, auth context, cliente HTTP con manejo de `401`/`403` y ProblemDetail, layout responsivo), `src/shared/` (design tokens, tablas paginadas, selectores buscables, modales de anulación con motivo obligatorio, formateador COP `es-CO`, visor/descarga PDF), `src/features/` (`auth`, `treasury`, `catalog`, `billing`, `receivables`, `inventory`).
- **Principio de UI y seguridad:** Las restricciones de inmutabilidad y permisos se aplican en **backend y frontend**: los controles de acción (crear, anular, administrar) se habilitan únicamente según rol y no existen vistas de edición ni botones de borrado para operaciones guardadas. Las facturas, egresos y abonos guardados solo permiten consulta, generación de PDF (cuando aplique) y, exclusivamente para `ADMIN`, acción de anulación con motivo obligatorio.
