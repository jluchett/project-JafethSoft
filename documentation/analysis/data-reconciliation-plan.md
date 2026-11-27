# Plan de Replicación de Esquema, Semillas Iniciales y Validación Funcional (PostgreSQL)

> **Estado:** Actualizado el **2026-11-27 (Ronda 2)** con las nuevas decisiones confirmadas del propietario (**Fase 1 — sin scripts DDL/DML creados en `database/migrations/` ni ejecutados todavía**).  
> **Archivo de referencia estructural (solo lectura, intacto):** `legacy-vbnet/jafeth.mdb` (SHA-256: `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`)

---

## 1. Decisión Definitiva sobre Datos Históricos *(Confirmada)*

- `legacy-vbnet/jafeth.mdb` representa la **estructura real** del sistema original, pero la mayoría de sus registros fueron eliminados intencionalmente por privacidad y los restantes son únicamente ejemplos.
- **Decisión definitiva:** **NO se migrarán los registros históricos de Microsoft Access** ni se reconstruirán registros eliminados.
- Se retira del alcance todo pipeline ETL histórico desde Access; este plan cubre exclusivamente la **replicación del esquema en PostgreSQL, semillas iniciales controladas, continuidad de consecutivos antes de producción y validación estructural/funcional**.

---

## 2. Alcance de Replicación en PostgreSQL

1. **Tablas y columnas:** Replicación normalizada de las tablas activas (`perfiles`, `usuarios`, `configuracion_empresa`, `control_consecutivos`, `caja_menor`, `clientes`, `proveedores`, `transportadoras`, `productos`, `facturas`, `factura_detalles`, `abonos`, `movimientos_inventario`). La decisión final sobre `vendedores` y `ciudades` queda pendiente comercialmente antes de Ola 2.
2. **Tipos de datos adaptados a PostgreSQL *(Confirmados)*:**
   - Moneda (`COP`): **`NUMERIC(14,2)`** en todas las columnas monetarias (Java `BigDecimal`; presentación UI y PDF sin decimales redondeada al peso más cercano sin alterar el valor almacenado).
   - Cantidades de inventario/kardex: `NUMERIC(14,3)` (admitiendo existencias negativas en ventas con inventario insuficiente).
   - Fechas con hora: `TIMESTAMPTZ` operando en zona horaria **`America/Bogota`**.
   - Fechas calendario (`vencimiento`): `DATE`.
   - Códigos y textos: `VARCHAR(n)` / `TEXT` en `snake_case` ASCII (sin `ñ` en identificadores y superando límites `Text(4)`).
3. **Claves primarias, foráneas, índices y restricciones:**
   - PK subrogada `BIGINT GENERATED ALWAYS AS IDENTITY` en todas las tablas (corrigiendo las 4 tablas sin PK en Access).
   - Restricciones `UNIQUE` obligatorias en números de documento (`caja_menor.numero`, `facturas.numero`) y códigos de negocio (`usuarios.codigo`, `clientes.codigo`, `proveedores.codigo`, `productos.codigo`, `transportadoras.codigo`).
   - Claves foráneas con `ON DELETE RESTRICT` (cero `ON DELETE CASCADE` destructivo sobre documentos contables).
   - Restricciones `CHECK`:
     - **`caja_menor.valor >= 1000.00`** (monto mínimo confirmado de `\$1.000` COP por egreso).
     - Estados válidos (`ACTIVO`/`ANULADO` en `caja_menor` y `abonos`; `ACTIVA`/`ANULADA` en `facturas`).
     - Consistencia `precio_tot = cantidad * precio_unit` en `factura_detalles` (reforzando ausencia de IVA y descuentos).
     - Auditoría obligatoria en anulaciones (`estado IN ('ANULADO','ANULADA')` implica `anulado_por IS NOT NULL AND anulado_en IS NOT NULL AND length(trim(motivo_anulacion)) > 0`).
   - **Control anti-duplicidad de devoluciones de inventario *(Confirmado)*:** índice/restricción única parcial en `movimientos_inventario` sobre `(factura_detalle_id)` donde `tipo_mov = 'ANULACION_VENTA'`, garantizando a nivel de base de datos que una misma factura jamás genere devoluciones duplicadas al kardex.
4. **Control atómico de consecutivos (`control_consecutivos`) *(Confirmado)*:**
   - Tabla dedicada bloqueada por fila con `SELECT ... FOR UPDATE` dentro de la misma transacción del guardado del documento + `UNIQUE` en el número asignado.
   - **Continuidad productiva:** **no fijar todavía** los valores iniciales definitivos; usar semillas temporales en desarrollo/pruebas y cargar los números iniciales provistos por el propietario justo antes de la puesta en producción.
5. **Consultas y vistas de lectura:**
   - Reescritura parametrizada en SQL estándar PostgreSQL de los equivalentes de `con_abonos`, `con_detabonos`, `con_adia`, `con_maestroFact`, `con_saldos`, `con_deben`, `con_repfactura`, `con_existencia`, `con_movi` y `con_griding` usando `LEFT JOIN` + `COALESCE`, sumando únicamente **abonos en estado `'ACTIVO'`** para saldos y cierre diario (conservando los anulados para consultas de trazabilidad) y calculando existencias con signo consistente (`ENTRADA` +, `SALIDA` -, `ANULACION_VENTA` +) permitiendo saldo negativo.

---

## 3. Estrategia de Semillas Iniciales (Sin Datos Sensibles)

| Categoría | Contenido de semilla Flyway / Bootstrap | Notas de seguridad y negocio |
|---|---|---|
| **Catálogo de roles (`perfiles`)** | `'01'` (`ADMINISTRADOR`), `'02'` (`CONTADOR`), `'03'` (`VENDEDOR`) | Confirmado por propietario. Migración idempotente. |
| **Tabla `control_consecutivos`** | Registros base configurables para `CAJA_MENOR`, `FACTURA`, `CLIENTE`, `INGRESO` | **Confirmado:** En dev/QA usar valores temporales; los **números iniciales definitivos** para conservar la continuidad del sistema anterior serán proporcionados por el propietario cuando la app esté completamente funcional, antes de producción. |
| **Configuración de empresa (`configuracion_empresa`)** | Plantilla de parámetros del emisor (razón social, NIT, régimen, dirección, teléfonos, email, textos legales) | Valores productivos a cargar tras entrega de datos vigentes del propietario; sin PII real en dev/test. |
| **Usuario Administrador inicial** | Bootstrap controlado en arranque (vía variables de entorno en primer inicio con cambio obligatorio de contraseña) | **Prohibido** almacenar contraseñas en texto plano o credenciales reales en scripts SQL versionados en Git. |
| **Datos de prueba (solo perfiles `dev`/`test`)** | Fixtures sintéticos 100% ficticios | Cargados únicamente en pruebas automatizadas (Testcontainers / perfil `test`). |

---

## 4. Plan de Validación Estructural y Funcional

| # | Control de validación | Criterio de aceptación |
|---|---|---|
| **V-01** | **Migraciones Flyway limpias y repetibles** | Ejecución desde cero (`clean` → `migrate`) sobre PostgreSQL real sin errores ni advertencias. |
| **V-02** | **Integridad de restricciones (`PK`, `FK`, `UNIQUE`, `CHECK`)** | 100% de restricciones válidas (`convalidated = TRUE`); pruebas negativas confirman rechazo de duplicados de consecutivo, egresos `< \$1.000`, descuentos/IVA ocultos, anulaciones sin motivo/usuario y devoluciones duplicadas en kardex. |
| **V-03** | **Concurrencia de consecutivos (`SELECT FOR UPDATE`)** | Prueba concurrente multi-hilo: 0 duplicados, consecutivos estrictamente secuenciales y sin huecos en caso de rollback inducido. |
| **V-04** | **Inmutabilidad operativa y anulación auditada** | Pruebas de integración y seguridad confirman ausencia de endpoints de edición/borrado para facturas, egresos y abonos; solo `Administrador` puede anular facturas, egresos y abonos con usuario, fecha, hora y motivo; y una factura con abonos activos es rechazada (`409 Conflict`) hasta anular individualmente sus abonos activos. |
| **V-05** | **Kardex transaccional y stock negativo** | Pruebas de integración confirman: (a) ventas con stock insuficiente se guardan con advertencia visual, dejan stock negativo y registran salida en kardex; (b) anular una factura devuelve automáticamente el stock en la misma transacción con movimiento compensatorio, sin duplicados y dejando el stock disponible inmediatamente incluso tras ventas posteriores. |
| **V-06** | **Precisión COP, redondeo de presentación y `America/Bogota`** | Almacenamiento exacto en `NUMERIC(14,2)` / `BigDecimal`; presentación en UI y PDF sin decimales redondeada al peso más cercano (`HALF_UP`) sin modificar el valor almacenado; filtros de fecha exactos en `America/Bogota`. |
| **V-07** | **Respaldo y rollback operativo** | Procedimiento documentado de `pg_dump`/`pg_restore` y estrategia de rollback seguro por versión de esquema (migración compensatoria forward-only en producción). |
