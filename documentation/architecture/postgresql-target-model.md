# Modelo Físico Objetivo — PostgreSQL 16 (JafethSoft Web)

**Responsable:** Especialista de Base de Datos (`database-specialist`)  
**Fecha:** 2026-11-27  
**Etapa:** Gate Técnico de Fase 2 — Subtarea `E0.5` *(especificación aprobada pre-código; sin archivos `.sql` creados en `database/migrations/` ni DDL/DML ejecutados)*  
**Estado:** **APROBADO (CIERRE GATE `E0` — `DEC-GATE-04: Opción A` `database/migrations/` + `ADR-010: Argon2id`)**

**Documentos fuente vinculados:**
- [access-schema.md](../analysis/access-schema.md) *(referencia estructural solo lectura de `legacy-vbnet/jafeth.mdb`)*
- [data-reconciliation-plan.md](../analysis/data-reconciliation-plan.md)
- [pilot-proposal.md](../analysis/pilot-proposal.md)
- [target-architecture.md](target-architecture.md)
- [decisions.md](decisions.md) (`ADR-002`, `ADR-003`, `ADR-004`, `ADR-007`, `ADR-008`, `ADR-009`, `ADR-010`)
- [implementation-plan.md](../implementation/implementation-plan.md)
- [phase-2-technical-gate.md](../implementation/phase-2-technical-gate.md)
- [wave1-openapi-contract.md](../implementation/wave1-openapi-contract.md)

---

## 1. Contexto Confirmado y Alcance del Modelo

1. **Entorno de ejecución:**
   - **Local (desarrollo y pruebas):** PostgreSQL **`16.3`** nativo ya instalado en el equipo, con dos bases de datos completamente aisladas:
     - `jafethsoft_dev` (desarrollo diario)
     - `jafethsoft_test` (pruebas automatizadas de integración, restricciones negativas y concurrencia `SELECT ... FOR UPDATE`)
   - **Portabilidad y CI:** Se mantendrá `docker-compose.yml` (`postgres:16-alpine`, `TZ=America/Bogota`) para entornos portables y pipelines CI.
2. **Sin migración de datos históricos (`ADR-002`):**
   - **NO** se migrarán registros históricos de `legacy-vbnet/jafeth.mdb` (el archivo permanece intacto en solo lectura).
   - PostgreSQL arranca con esquema limpio normalizado y semillas iniciales controladas sin PII productiva ni credenciales en Git.
3. **Continuidad de consecutivos (`ADR-007` / `PD-07`):**
   - Los consecutivos productivos definitivos **NO** se fijan en esta etapa ni en las migraciones de Ola 1.
   - En `dev`/`test` se usan semillas temporales configurables; los valores productivos definitivos serán entregados por el propietario cuando la aplicación esté completamente funcional, justo antes de la salida a producción.
4. **Alcance de este documento:**
   - Especificación física completa de **Ola 1 (Piloto)** lista para traducir 1:1 a migraciones Flyway (`V1` y `V2`) en la Etapa `E1`.
   - Recomendación técnica sobre la ubicación canónica única de scripts Flyway (`DEC-IMPL-07` / `DEC-GATE-04`).
   - Lineamientos estructurales de continuidad para **Olas 2–4**, incluyendo el núcleo mínimo de `movimientos_inventario` requerido al inicio de Ola 3 (`DEC-IMPL-08`, `ADR-009`).

---

## 2. Convenciones Globales de Modelado PostgreSQL 16

| Aspecto | Estándar obligatorio PostgreSQL 16 | Justificación / Origen |
|---|---|---|
| **Identificadores** | `snake_case` estrictamente **ASCII en minúsculas**, sin `ñ`, sin tildes, sin espacios y sin comillas dobles. Eliminación de prefijos heredados `tbl_` y `fld_`. | Elimina `fld_contraseña_usuario`, inconsistencias de capitalización (`Productos` vs `cajamenor`) y fricción en SQL/JPA. |
| **Codificación y zona horaria** | Base de datos en `UTF8`; sesiones JDBC/aplicación y reloj de negocio fijados en **`America/Bogota`** (`UTC-05:00`). | Coherencia total en filtros diarios, auditoría y Cierre Diario (`ADR-008`). |
| **Claves primarias** | **`BIGINT GENERATED ALWAYS AS IDENTITY`** en todas las tablas con PK subrogada. Excepción justificada: `control_consecutivos`, cuya PK natural estable e inmutable es `tipo_documento VARCHAR(30)`. | Estándar moderno SQL/PostgreSQL 16; corrige las 4 tablas sin PK en Access (`Abonos`, `fact_detalle`, `movimientos`, `grid_ingresos`). |
| **Claves de negocio** | Códigos y números de documento en columnas dedicadas con restricción **`UNIQUE NOT NULL`** (`usuarios.codigo`, `caja_menor.numero`, `facturas.numero`, etc.). Códigos ampliados (`VARCHAR(20)`) para superar límites `Text(4)` de Access. | Desacopla relaciones internas (`BIGINT`) de códigos visibles al usuario y evita colisiones en `10000`. |
| **Moneda (`COP`)** | **`NUMERIC(14,2)`** en todas las columnas monetarias (mapeado a `java.math.BigDecimal`). Prohibido `REAL`, `DOUBLE PRECISION` o `MONEY`. | Precisión exacta sin errores de coma flotante (`ADR-008`). La presentación UI/PDF sin decimales (`HALF_UP`) **nunca altera el valor almacenado**. |
| **Cantidades de inventario** | **`NUMERIC(14,3)`** en tablas de inventario/kardex (Olas 3–4). Prohibido `DOUBLE PRECISION`. | Elimina la deriva flotante de `movimientos.cant_prod` (`Double` en Access) y soporta conversiones (`kg/g`, `m/cm`, `unid`). |
| **Fechas y horas** | **`TIMESTAMPTZ`** para todo evento con hora (`fecha`, `created_at`, `updated_at`, `anulado_en`, `locked_until`, `last_login_at`). **`DATE`** exclusivamente para fechas calendario puras sin hora (`facturas.vencimiento` en Ola 3). | Elimina ambigüedad de `Date/Time` de Access y errores dependientes del locale de Windows (`DateValue`). |
| **Textos obligatorios** | `VARCHAR(n)` con límite funcional explícito y restricción **`CHECK (length(trim(col)) > 0)`** en campos obligatorios. | Evita cadenas vacías `""` o compuestas únicamente por espacios (anomalía observada en `jafeth.mdb`). |
| **Booleanos** | `BOOLEAN NOT NULL DEFAULT ...` (sin nulos ambiguos). | Semántica clara en índices y lógica de negocio. |
| **Integridad referencial** | **`ON DELETE RESTRICT`** obligatorio en el **100% de las claves foráneas**. Prohibido `ON DELETE CASCADE` destructivo sobre documentos contables o maestros referenciados. | Corrige `DontEnforce` (4/6 relaciones rotas en Access) y elimina el `DELETE CASCADE` peligroso en `fact_detalle` (`ADR-002`). |
| **Auditoría obligatoria** | - **Tablas mutables** (`usuarios`, `configuracion_empresa`, maestros Ola 2): `created_at`, `created_by`, `updated_at`, `updated_by`.<br>- **Tablas transaccionales inmutables** (`caja_menor`, y en Ola 3 `facturas`, `abonos`): `created_at`, `created_by`, `estado`, `anulado_por`, `anulado_en`, `motivo_anulacion` con **`CHECK` bidireccional** (sin `updated_at`/`updated_by` al no admitir edición). | Cumple `ADR-003` (inmutabilidad operativa y trazabilidad completa de anulaciones). |
| **Convención de nombres de objetos** | PK: `pk_<tabla>` · FK: `fk_<tabla>_<columna>` · UNIQUE: `uq_<tabla>_<descripcion>` · CHECK: `ck_<tabla>_<regla>` · INDEX: `idx_<tabla>_<columnas_o_uso>` | Facilita diagnósticos deterministas en pruebas negativas, logs y mantenimiento de esquema. |

---

## 3. Diseño Detallado Tabla por Tabla — Ola 1 (Piloto)

Las migraciones de Ola 1 se dividen en dos versiones Flyway limpias y cohesivas:
- **`V1`**: Seguridad base (`perfiles`, `usuarios`), parámetros del emisor (`configuracion_empresa`) y numeración atómica (`control_consecutivos`).
- **`V2`**: Módulo vertical de Caja Menor / Egresos (`caja_menor`).

### 3.1 Migración `V1` — Plataforma Base, Seguridad, Empresa y Consecutivos

#### Tabla 1: `perfiles` *(reemplaza `tbl_perfiles`)*
Catálogo cerrado de roles confirmados por el propietario (`ADR-003`).

| Columna | Tipo PostgreSQL 16 | Nulabilidad | Default | Restricciones / Notas |
|---|---|---|---|---|
| `id` | `BIGINT` | `NOT NULL` | `GENERATED ALWAYS AS IDENTITY` | `PK` (`pk_perfiles`) |
| `codigo` | `VARCHAR(10)` | `NOT NULL` | — | `UNIQUE` (`uq_perfiles_codigo`), `CHECK (codigo = trim(codigo) AND length(codigo) > 0)` |
| `nombre` | `VARCHAR(50)` | `NOT NULL` | — | `UNIQUE` (`uq_perfiles_nombre`), `CHECK (length(trim(nombre)) > 0)` |
| `authority` | `VARCHAR(30)` | `NOT NULL` | — | `UNIQUE` (`uq_perfiles_authority`), `CHECK (authority LIKE 'ROLE_%')`. Alineado con Spring Security y `wave1-openapi-contract.md`. |
| `descripcion` | `VARCHAR(255)` | `NOT NULL` | — | `CHECK (length(trim(descripcion)) > 0)` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | `NOW()` | Marca temporal de creación del catálogo. |

**Semillas iniciales idempotentes en `V1` (`ON CONFLICT (codigo) DO NOTHING`):**

| `codigo` | `nombre` | `authority` | `descripcion` |
|---|---|---|---|
| `'01'` | `'ADMINISTRADOR'` | `'ROLE_ADMIN'` | `'Acceso total: consultar, crear y anular operaciones; administrar usuarios y configuracion'` |
| `'02'` | `'CONTADOR'` | `'ROLE_ACCOUNTANT'` | `'Acceso exclusivo de consulta sobre operaciones, cartera y reportes'` |
| `'03'` | `'VENDEDOR'` | `'ROLE_SELLER'` | `'Consultar operaciones y crear facturas, egresos y abonos; sin anulacion ni administracion de usuarios'` |

---

#### Tabla 2: `usuarios` *(reemplaza `tbl_usuarios`)*
Identidades autenticables, control de estado, bloqueo temporal contra fuerza bruta (`ADR-010`) y auditoría.

| Columna | Tipo PostgreSQL 16 | Nulabilidad | Default | Restricciones / Notas |
|---|---|---|---|---|
| `id` | `BIGINT` | `NOT NULL` | `GENERATED ALWAYS AS IDENTITY` | `PK` (`pk_usuarios`) |
| `codigo` | `VARCHAR(20)` | `NOT NULL` | — | `UNIQUE` (`uq_usuarios_codigo`). Identificador de login (p. ej. `'001'`), sin espacios extremos. |
| `nombre` | `VARCHAR(100)` | `NOT NULL` | — | `CHECK (length(trim(nombre)) > 0)`. Nombre completo visible en UI, auditoría y PDF de anulados. |
| `password_hash` | `VARCHAR(255)` | `NOT NULL` | — | `CHECK (length(password_hash) >= 60)`. Compatible con `DelegatingPasswordEncoder` (`{argon2}` o `{bcrypt}`). |
| `perfil_id` | `BIGINT` | `NOT NULL` | — | `FK -> perfiles(id) ON DELETE RESTRICT` (`fk_usuarios_perfil_id`). |
| `activo` | `BOOLEAN` | `NOT NULL` | `TRUE` | Permite desactivar usuarios sin borrado físico, preservando integridad de auditoría histórica. |
| `must_change_password` | `BOOLEAN` | `NOT NULL` | `TRUE` | Obliga cambio de contraseña en primer ingreso (bootstrap inicial y altas administrativas). |
| `failed_login_attempts` | `SMALLINT` | `NOT NULL` | `0` | `CHECK (failed_login_attempts >= 0)`. Contador para bloqueo temporal (`ADR-010`: 5 intentos). |
| `locked_until` | `TIMESTAMPTZ` | `NULL` | `NULL` | Instante hasta el cual la cuenta permanece bloqueada temporalmente (+15 min, con respuesta uniforme `401` sin enumeración según auditoría `qa-security`). |
| `last_login_at` | `TIMESTAMPTZ` | `NULL` | `NULL` | Trazabilidad del último inicio de sesión exitoso. |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | `NOW()` | Fecha/hora de creación del usuario. |
| `created_by` | `BIGINT` | `NULL` | `NULL` | `FK -> usuarios(id) ON DELETE RESTRICT` (`fk_usuarios_created_by`). `NULL` permitido únicamente para el primer Administrador creado por `AdminBootstrapRunner`. |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | `NOW()` | Fecha/hora de última actualización del registro. |
| `updated_by` | `BIGINT` | `NULL` | `NULL` | `FK -> usuarios(id) ON DELETE RESTRICT` (`fk_usuarios_updated_by`). |

**Índices adicionales:** `idx_usuarios_perfil_id (perfil_id)` e `idx_usuarios_activo (activo) WHERE activo = TRUE`.  
**Política de semillas en `V1`:** **PROHIBIDO** insertar usuarios, hashes o contraseñas en archivos `.sql` versionados en Git; el Administrador inicial se crea exclusivamente mediante `AdminBootstrapRunner` con variables de entorno.

---

#### Tabla 3: `configuracion_empresa` *(nueva — reemplaza datos hardcodeados en `.rpt`)*
Almacena los parámetros vigentes del emisor consumidos por `recibo_egreso.jrxml` en Ola 1 y diseñados para cubrir `cuenta_cobro.jrxml` en Ola 3 sin migraciones destructivas.

| Columna | Tipo PostgreSQL 16 | Nulabilidad | Default | Restricciones / Notas |
|---|---|---|---|---|
| `id` | `BIGINT` | `NOT NULL` | `GENERATED ALWAYS AS IDENTITY` | `PK` (`pk_configuracion_empresa`) |
| `es_principal` | `BOOLEAN` | `NOT NULL` | `TRUE` | `UNIQUE` (`uq_configuracion_empresa_singleton`), `CHECK (es_principal = TRUE)`. Garantiza exactamente 1 fila activa. |
| `razon_social` | `VARCHAR(150)` | `NOT NULL` | — | `CHECK (length(trim(razon_social)) > 0)` |
| `nombre_comercial` | `VARCHAR(150)` | `NULL` | `NULL` | Nombre comercial opcional |
| `nit` | `VARCHAR(30)` | `NOT NULL` | — | `CHECK (length(trim(nit)) > 0)` |
| `regimen_tributario` | `VARCHAR(100)` | `NOT NULL` | — | `CHECK (length(trim(regimen_tributario)) > 0)` |
| `direccion` | `VARCHAR(200)` | `NOT NULL` | — | `CHECK (length(trim(direccion)) > 0)` |
| `ciudad` | `VARCHAR(80)` | `NOT NULL` | — | `CHECK (length(trim(ciudad)) > 0)` |
| `telefono_principal` | `VARCHAR(30)` | `NOT NULL` | — | `CHECK (length(trim(telefono_principal)) > 0)` |
| `telefono_secundario` | `VARCHAR(30)` | `NULL` | `NULL` | Segundo contacto opcional |
| `email` | `VARCHAR(120)` | `NULL` | `NULL` | Correo institucional |
| `leyenda_legal_cuenta_cobro` | `VARCHAR(500)` | `NULL` | `NULL` | Extensión Ola 3 (`cuenta_cobro.jrxml`) |
| `logo_path` | `VARCHAR(255)` | `NULL` | `NULL` | Ruta controlada del logo PNG/SVG optimizado |
| `firma_autorizado_path` | `VARCHAR(255)` | `NULL` | `NULL` | Extensión Ola 3 (`PD-06`) |
| `formato_papel_egreso` | `VARCHAR(30)` | `NOT NULL` | `'CARTA'` | `CHECK (formato_papel_egreso IN ('CARTA', 'MEDIA_CARTA', 'TIRILLA'))` |
| `formato_papel_cuenta_cobro` | `VARCHAR(30)` | `NOT NULL` | `'MEDIA_CARTA'` | `CHECK (formato_papel_cuenta_cobro IN ('CARTA', 'MEDIA_CARTA'))` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | `NOW()` | Auditoría |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | `NOW()` | Auditoría |
| `updated_by` | `BIGINT` | `NULL` | `NULL` | `FK -> usuarios(id) ON DELETE RESTRICT` |

**Semilla `V1`:** 1 fila genérica sin PII productiva (`ON CONFLICT (es_principal) DO NOTHING`).

---

#### Tabla 4: `control_consecutivos` *(nueva — reemplaza `MAX(VAL(...)) + 1` y `con_consecutivo`)*

| Columna | Tipo PostgreSQL 16 | Nulabilidad | Default | Restricciones / Notas |
|---|---|---|---|---|
| `tipo_documento` | `VARCHAR(30)` | `NOT NULL` | — | `PK` (`pk_control_consecutivos`), `CHECK (tipo_documento IN ('CAJA_MENOR', 'FACTURA', 'CLIENTE', 'INGRESO'))` |
| `ultimo_numero` | `BIGINT` | `NOT NULL` | — | `CHECK (ultimo_numero >= 0)` |
| `prefijo` | `VARCHAR(10)` | `NULL` | `NULL` | `NULL` o `'EDA'` |
| `descripcion` | `VARCHAR(120)` | `NOT NULL` | — | `CHECK (length(trim(descripcion)) > 0)` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | `NOW()` | Última asignación confirmada |

**Mecánica de concurrencia (`SELECT ... FOR UPDATE`):**
1. **Lectura provisional:** `SELECT ultimo_numero + 1 FROM control_consecutivos WHERE tipo_documento = :tipo;` (sin bloqueo ni reserva).
2. **Asignación definitiva al guardar (dentro de `@Transactional`, tras validaciones de negocio y con `SET LOCAL lock_timeout = '5s'`):**
   ```sql
   SELECT ultimo_numero FROM control_consecutivos WHERE tipo_documento = 'CAJA_MENOR' FOR UPDATE;
   UPDATE control_consecutivos SET ultimo_numero = :nuevo_numero, updated_at = NOW() WHERE tipo_documento = 'CAJA_MENOR';
   INSERT INTO caja_menor (...) VALUES (:nuevo_numero, ...);
   ```

**Semillas temporales en `V1` (`dev`/`test` — NO definitivas para producción `PD-07`):**
- `'CAJA_MENOR'`: `ultimo_numero = 0` (primer número `1`), `prefijo = NULL`
- `'FACTURA'`: `ultimo_numero = 999` (primer número `1000`), `prefijo = NULL`
- `'CLIENTE'`: `ultimo_numero = 999` (primer número `1000`), `prefijo = NULL`
- `'INGRESO'`: `ultimo_numero = 0` (primer número `EDA1`), `prefijo = 'EDA'`

---

### 3.2 Migración `V2` — Módulo Vertical Caja Menor / Egresos

#### Tabla 5: `caja_menor` *(reemplaza `cajamenor`)*

| Columna | Tipo PostgreSQL 16 | Nulabilidad | Default | Restricciones / Notas |
|---|---|---|---|---|
| `id` | `BIGINT` | `NOT NULL` | `GENERATED ALWAYS AS IDENTITY` | `PK` (`pk_caja_menor`) |
| `numero` | `BIGINT` | `NOT NULL` | — | `UNIQUE` (`uq_caja_menor_numero`), `CHECK (numero > 0)` |
| `nombre` | `VARCHAR(255)` | `NOT NULL` | — | `CHECK (length(trim(nombre)) > 0)` |
| `valor` | `NUMERIC(14,2)` | `NOT NULL` | — | `CHECK (valor >= 1000.00)` (`ADR-008`) |
| `concepto` | `VARCHAR(255)` | `NOT NULL` | — | `CHECK (length(trim(concepto)) > 0)` |
| `fecha` | `TIMESTAMPTZ` | `NOT NULL` | `NOW()` | Zona `America/Bogota` |
| `letras` | `VARCHAR(255)` | `NOT NULL` | — | `CHECK (length(trim(letras)) > 0)` |
| `estado` | `VARCHAR(20)` | `NOT NULL` | `'ACTIVO'` | `CHECK (estado IN ('ACTIVO', 'ANULADO'))` |
| `created_by` | `BIGINT` | `NOT NULL` | — | `FK -> usuarios(id) ON DELETE RESTRICT` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | `NOW()` | Auditoría creación |
| `anulado_por` | `BIGINT` | `NULL` | `NULL` | `FK -> usuarios(id) ON DELETE RESTRICT` |
| `anulado_en` | `TIMESTAMPTZ` | `NULL` | `NULL` | `CHECK (anulado_en IS NULL OR anulado_en >= created_at)` |
| `motivo_anulacion` | `VARCHAR(500)` | `NULL` | `NULL` | Obligatorio si `'ANULADO'`; `NULL` si `'ACTIVO'` |

**Restricción `CHECK` bidireccional de auditoría de anulación (`ck_caja_menor_auditoria_anulacion`):**
```sql
CONSTRAINT ck_caja_menor_auditoria_anulacion CHECK (
    (estado = 'ACTIVO'
        AND anulado_por IS NULL
        AND anulado_en IS NULL
        AND motivo_anulacion IS NULL)
    OR
    (estado = 'ANULADO'
        AND anulado_por IS NOT NULL
        AND anulado_en IS NOT NULL
        AND motivo_anulacion IS NOT NULL
        AND length(trim(motivo_anulacion)) > 0)
)
```

**Índices de `caja_menor` (Ola 1 + Cierre Diario Ola 4):**
- `uq_caja_menor_numero`: `UNIQUE (numero)`
- `idx_caja_menor_fecha_estado`: `BTREE (fecha DESC, estado)`
- `idx_caja_menor_activos_fecha`: `BTREE (fecha) INCLUDE (valor) WHERE estado = 'ACTIVO'` *(Index-Only Scan para Cierre Diario y totales activos usando rangos semiabiertos `[inicio, fin)` en `America/Bogota`)*
- `idx_caja_menor_created_by`: `BTREE (created_by)`
- `idx_caja_menor_anulado_por`: `BTREE (anulado_por) WHERE anulado_por IS NOT NULL`

---

## 4. Diagrama Entidad-Relación — Modelo Físico de Ola 1

```mermaid
erDiagram
    perfiles ||--o{ usuarios : "asigna perfil (ON DELETE RESTRICT)"
    usuarios |o--o{ usuarios : "crea o actualiza (ON DELETE RESTRICT)"
    usuarios |o--o{ configuracion_empresa : "actualiza (ON DELETE RESTRICT)"
    usuarios ||--o{ caja_menor : "registra created_by (ON DELETE RESTRICT)"
    usuarios |o--o{ caja_menor : "anula anulado_por (ON DELETE RESTRICT)"

    perfiles {
        BIGINT id PK
        VARCHAR codigo UK
        VARCHAR nombre UK
        VARCHAR authority UK
        VARCHAR descripcion
        TIMESTAMPTZ created_at
    }

    usuarios {
        BIGINT id PK
        VARCHAR codigo UK
        VARCHAR nombre
        VARCHAR password_hash
        BIGINT perfil_id FK
        BOOLEAN activo
        BOOLEAN must_change_password
        SMALLINT failed_login_attempts
        TIMESTAMPTZ locked_until
        TIMESTAMPTZ last_login_at
        TIMESTAMPTZ created_at
        BIGINT created_by FK
        TIMESTAMPTZ updated_at
        BIGINT updated_by FK
    }

    configuracion_empresa {
        BIGINT id PK
        BOOLEAN es_principal UK
        VARCHAR razon_social
        VARCHAR nit
        VARCHAR regimen_tributario
        VARCHAR direccion
        VARCHAR ciudad
        VARCHAR telefono_principal
        VARCHAR leyenda_legal_cuenta_cobro
        VARCHAR logo_path
        VARCHAR firma_autorizado_path
        VARCHAR formato_papel_egreso
        VARCHAR formato_papel_cuenta_cobro
        TIMESTAMPTZ updated_at
        BIGINT updated_by FK
    }

    control_consecutivos {
        VARCHAR tipo_documento PK
        BIGINT ultimo_numero
        VARCHAR prefijo
        VARCHAR descripcion
        TIMESTAMPTZ updated_at
    }

    caja_menor {
        BIGINT id PK
        BIGINT numero UK
        VARCHAR nombre
        NUMERIC valor
        VARCHAR concepto
        TIMESTAMPTZ fecha
        VARCHAR letras
        VARCHAR estado
        BIGINT created_by FK
        TIMESTAMPTZ created_at
        BIGINT anulado_por FK
        TIMESTAMPTZ anulado_en
        VARCHAR motivo_anulacion
    }
```

---

## 5. Ubicación Canónica Única de Flyway (`DEC-IMPL-07` / `DEC-GATE-04: Opción A` — Aprobada)

- **Decisión aprobada (`DEC-GATE-04: Opción A`):** Almacenar los scripts SQL **únicamente en `database/migrations/`** y referenciarlos en `backend/pom.xml` como `<resource>` mapeado a `db/migration` (`classpath:db/migration`). Mantiene cero duplicación, cumple `AGENTS.md` y separa claramente la propiedad de carpetas entre `database-specialist` y `backend-java` (requiriendo incluir `database/migrations/` en el contexto de build de CI/Docker).
- **Alternativa descartada (Opción B):** Almacenar los scripts únicamente en `backend/src/main/resources/db/migration/`.
- **Estado:** **Aprobada (2026-11-27).**

---

## 6. Continuidad Estructural para Olas 2–4 y Prerrequisito Crítico de Ola 3 (`DEC-IMPL-08`)

- **Ola 2 (`V3`–`V4`):** `unidades_medida`, `clientes`, `proveedores`, `transportadoras`, `productos` con baja lógica (`activo`), `codigo VARCHAR(20) UNIQUE`, `ON DELETE RESTRICT` y normalización de medidas (pendiente `PD-04`).
- **Ola 3 (`V5`–`V7` — Core Ventas + Núcleo Mínimo `movimientos_inventario`):**
  - `facturas`, `factura_detalles` (con `CHECK (precio_tot = round(cantidad * precio_unit, 2))`, sin IVA ni descuentos) y `abonos` (con `estado IN ('ACTIVO','ANULADO')` y `CHECK` bidireccional de anulación, índice parcial `(factura_id) WHERE estado = 'ACTIVO'` para bloquear anulación de facturas con abonos activos).
  - **Núcleo mínimo `movimientos_inventario`** (absorbe `grid_ingresos` guardando `cantidad_original`, `medida_original`, `cantidad_base` con `CHECK` de signo `+` para `'ENTRADA'`/`'ANULACION_VENTA'` y `-` para `'SALIDA'`, sin bloqueo de stock negativo e índice parcial anti-duplicidad):
    ```sql
    CREATE UNIQUE INDEX uq_movimientos_inventario_anulacion_venta_detalle
        ON movimientos_inventario (factura_detalle_id)
        WHERE tipo_mov = 'ANULACION_VENTA';
    ```
- **Ola 4 (`V8`+):** Consultas/vistas `LEFT JOIN` sobre abonos y egresos activos, Cierre Diario (`frm_diario`) sobre índices parciales con `INCLUDE`, Ingresos `EDA` completos y runbook auditado de inicialización de consecutivos productivos (`PD-07`).

---

## 7. Checklist de Verificación en Etapa `E1`

1. Migración Flyway desde cero sobre `jafethsoft_test` sin errores y `convalidated = TRUE` en 100% de restricciones.
2. Semillas verificadas: 3 perfiles, 4 tipos en `control_consecutivos`, 1 fila singleton sin PII en `configuracion_empresa`, 0 filas en `usuarios` tras Flyway.
3. Pruebas SQL negativas: `valor = 999.99`, `numero` duplicado, `estado` inválido, `ANULADO` sin auditoría completa, `ACTIVO` con motivo no nulo, `DELETE` de usuario referenciado (`ON DELETE RESTRICT`) y segunda fila en `configuracion_empresa`.
