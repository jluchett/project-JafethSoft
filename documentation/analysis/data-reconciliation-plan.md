# Plan de Replicación de Esquema, Semillas Iniciales y Validación Funcional (PostgreSQL)

> **Estado:** Actualizado el **2026-11-27** con decisión definitiva del propietario (**Fase 1 — sin scripts DDL/DML ejecutados ni creados en `database/migrations/` todavía**).  
> **Archivo de referencia estructural (solo lectura, intacto):** `legacy-vbnet/jafeth.mdb` (SHA-256: `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`)

---

## 1. Decisión Definitiva sobre Datos Históricos *(Confirmada)*

El propietario del sistema confirmó que:
- `legacy-vbnet/jafeth.mdb` representa la **estructura real** de la base de datos original, pero la mayoría de sus registros fueron eliminados intencionalmente para proteger información sensible y los registros restantes son únicamente ejemplos.
- **Decisión definitiva:** **NO se migrarán los registros históricos de Microsoft Access.**
- **Prohibición expresa:** No reconstruir registros eliminados ni intentar recuperar clientes, proveedores, facturas, abonos ni movimientos históricos.

En consecuencia, **se retira del alcance el pipeline ETL de migración histórica y las reglas de saneamiento `S1–S9` sobre datos legados**. Este documento redefine la estrategia hacia la **replicación controlada del esquema en PostgreSQL, carga de semillas iniciales y verificación funcional/estructural**.

---

## 2. Alcance de Replicación en PostgreSQL

El objetivo en Fase 2+ es construir una base de datos PostgreSQL limpia y versionada con **Flyway** (`database/migrations/` o `backend/src/main/resources/db/migration/`, a fijar en Fase 2) que replique y modernice toda la estructura y comportamiento necesario de `jafeth.mdb`:

1. **Tablas y columnas:** Replicación normalizada de las tablas activas del dominio (`perfiles`, `usuarios`, `configuracion_empresa`, `control_consecutivos`, `caja_menor`, `clientes`, `proveedores`, `transportadoras`, `productos`, `facturas`, `factura_detalles`, `abonos`, `movimientos_inventario`). La inclusión o exclusión definitiva de `vendedores` y `ciudades` queda sujeta a decisión comercial antes de Ola 2.
2. **Tipos de datos adaptados a PostgreSQL:**
   - Moneda (`COP`): `NUMERIC(14,2)` en todas las columnas monetarias (2 decimales de almacenamiento confirmados).
   - Cantidades de inventario/kardex: `NUMERIC(14,3)` (eliminando `Double`).
   - Fechas con hora: `TIMESTAMPTZ` operando en zona horaria `America/Bogota`.
   - Fechas calendario (`vencimiento`): `DATE`.
   - Códigos y textos: `VARCHAR(n)` / `TEXT` en `snake_case` ASCII (eliminando identificadores con `ñ` como `fld_contraseña_usuario` y límites `Text(4)`).
3. **Claves primarias, foráneas, índices y restricciones:**
   - PK subrogada `BIGINT GENERATED ALWAYS AS IDENTITY` en todas las tablas (corrigiendo las 4 tablas sin PK en Access).
   - Restricciones `UNIQUE` obligatorias en números de documento (`caja_menor.numero`, `facturas.numero`) y códigos de negocio (`usuarios.codigo`, `clientes.codigo`, `proveedores.codigo`, `productos.codigo`, `transportadoras.codigo`).
   - Claves foráneas con `ON DELETE RESTRICT` (sin `ON DELETE CASCADE` destructivo sobre documentos contables).
   - Restricciones `CHECK` para estados válidos (`ACTIVO`/`ANULADO` en `caja_menor` y `abonos`, `ACTIVA`/`ANULADA` en `facturas`), montos positivos, consistencia de subtotales (`precio_tot = cantidad * precio_unit`, reforzando ausencia de IVA y descuentos) y obligatoriedad de campos de auditoría cuando una factura, egreso o abono está anulado (`estado IN ('ANULADO','ANULADA')` implica `anulado_por IS NOT NULL AND anulado_en IS NOT NULL AND length(trim(motivo_anulacion)) > 0`).
4. **Control atómico de consecutivos (`control_consecutivos`):**
   - Tabla dedicada bloqueada por fila con `SELECT ... FOR UPDATE` dentro de la misma transacción que persiste el documento, garantizando número provisional sin reserva y número definitivo único sin saltos por rollback.
5. **Consultas y vistas de lectura:**
   - Reescritura segura y parametrizada en SQL estándar PostgreSQL de las consultas equivalentes a `con_abonos`, `con_detabonos`, `con_adia`, `con_maestroFact`, `con_saldos`, `con_deben`, `con_repfactura`, `con_existencia`, `con_movi` y `con_griding` (usando `LEFT JOIN` + `COALESCE` y agregando únicamente abonos en estado `'ACTIVO'` para saldos y cierre diario, preservando los anulados en consultas de trazabilidad).

---

## 3. Estrategia de Semillas Iniciales (Sin Datos Sensibles)

| Categoría | Contenido de semilla Flyway / Bootstrap | Notas de seguridad y negocio |
|---|---|---|
| **Catálogo de roles (`perfiles`)** | `'01'` (`ADMINISTRADOR`), `'02'` (`CONTADOR`), `'03'` (`VENDEDOR`) | Confirmado por propietario. Migración idempotente. |
| **Tabla `control_consecutivos`** | Registros base para `CAJA_MENOR`, `FACTURA`, `CLIENTE`, `INGRESO` | **Pendiente comercial:** confirmar el número inicial deseado para arranque en producción (ej. empezar en `1` / `1000` o continuar desde un consecutivo manual específico del negocio actual). |
| **Configuración de empresa (`configuracion_empresa`)** | Plantilla de parámetros del emisor (razón social, NIT, régimen, dirección, teléfonos, email, textos legales) | Valores definitivos a cargar tras confirmación del propietario; nunca datos sensibles reales en entornos dev/test. |
| **Usuario Administrador inicial** | Bootstrap controlado en arranque (p. ej. vía variables de entorno en primer inicio con cambio obligatorio de contraseña) | **Prohibido** almacenar contraseñas en texto plano o credenciales reales en scripts SQL versionados en Git. |
| **Datos de prueba (solo perfiles `dev`/`test`)** | Fixtures sintéticos 100% ficticios (nunca copiados de producción ni con PII) | Cargados únicamente en pruebas automatizadas (Testcontainers / perfil `test`). |

---

## 4. Plan de Validación Estructural y Funcional (Reemplaza Conciliación ETL)

En lugar de conciliación de filas contra `jafeth.mdb`, la aceptación de base de datos en cada ola exigirá evidencia automatizada de:

| # | Control de validación | Criterio de aceptación |
|---|---|---|
| **V-01** | **Migraciones Flyway limpias y repetibles** | Ejecución desde cero (`clean` → `migrate`) sobre PostgreSQL real (Testcontainers / Docker) sin errores ni advertencias. |
| **V-02** | **Integridad de restricciones (`PK`, `FK`, `UNIQUE`, `CHECK`)** | El 100% de restricciones están válidas (`convalidated = TRUE`); pruebas negativas confirman rechazo de duplicados de consecutivo, montos negativos, descuentos/IVA ocultos y anulaciones sin motivo/usuario. |
| **V-03** | **Concurrencia de consecutivos (`SELECT FOR UPDATE`)** | Prueba concurrente multi-hilo (ej. 20 hilos creando documentos simultáneos): 0 duplicados, 0 excepciones no manejadas, consecutivos estrictamente secuenciales y sin huecos en caso de rollback inducido. |
| **V-04** | **Inmutabilidad operativa y anulación auditada** | Pruebas de integración y seguridad confirman que no existen endpoints ni caminos de servicio para editar o eliminar facturas, egresos ni abonos, y que solo `Administrador` puede anular facturas, egresos y abonos registrando usuario, fecha/hora y motivo. |
| **V-05** | **Precisión COP y zona horaria `America/Bogota`** | Verificación de cálculos `BigDecimal` con 2 decimales y filtros de fecha límite (`00:00:00` a `23:59:59` `America/Bogota`) sin corrimiento de `±5h` ni inversión `dd/MM` ↔ `MM/dd`. |
| **V-06** | **Respaldo y rollback operativo** | Procedimiento documentado de `pg_dump`/`pg_restore` y estrategia de rollback seguro por versión de esquema (migración compensatoria forward-only en producción). |
