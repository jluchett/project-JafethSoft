---
name: access-postgresql
description: Analiza bases de datos Microsoft Access (.mdb/.accdb), audita su esquema y calidad de datos, traduce consultas SQL y diseña pipelines de migración seguros, idempotentes y verificables hacia PostgreSQL. Usar cuando el usuario pida migrar, convertir, auditar o sincronizar tablas, esquemas, relaciones o consultas desde Access a PostgreSQL.
---

# Migración de Microsoft Access a PostgreSQL

## Alcance
* **Incluye:** Ingeniería inversa de esquema (`.mdb` / `.accdb`), perfilado y saneamiento de datos, normalización de identificadores, mapeo de tipos, traducción de consultas Access SQL a PostgreSQL, diseño de ETL idempotente, conciliación y plan de corte/rollback.
* **Excluye (salvo solicitud explícita):** Reescritura de interfaces gráficas (Formularios/Informes de Access) o lógica de aplicación embebida en módulos VBA complejos.

## Reglas Críticas (Invariantes)
1. **Inmutabilidad del origen:** Trabajar exclusivamente sobre una copia de solo lectura del archivo `.mdb`/`.accdb`. Nunca ejecutar operaciones destructivas o de escritura en producción sin aprobación explícita.
2. **Precisión financiera:** Prohibido usar `FLOAT`, `REAL` o `DOUBLE PRECISION` para valores monetarios (`Currency`). Usar `NUMERIC(19,4)` (o la precisión exacta del dominio).
3. **Semántica temporal:** Access almacena fechas sin zona horaria (punto flotante desde `1899-12-30`). Definir explícitamente por columna si corresponde a `DATE`, `TIME`, `TIMESTAMP` o `TIMESTAMPTZ` (recomendado para eventos auditables) y validar rangos históricos anómalos.
4. **Desconfianza estructural:** No asumir que las relaciones, claves foráneas o reglas de integridad en Access están completas o libres de registros huérfanos. Validar integridad referencial real sobre los datos antes de activar `FOREIGN KEY` en PostgreSQL.
5. **Codificación y saneamiento:** Convertir siempre a `UTF-8` y limpiar bytes nulos (`\x00`), habituales en campos `Text`/`Memo` de Access, ya que provocan fallos de inserción en PostgreSQL.

## Procedimiento de Ejecución

### Fase 1: Extracción e Inventario Estructural
* Registrar versión del motor Jet/ACE (`.mdb` vs `.accdb`), tamaño del archivo y protección por contraseña.
* Inventariar todos los objetos mediante herramientas automatizadas (`mdbtools`, `UCanAccess`, `pyodbc` o `pgloader`):
  * Tablas (incluyendo tablas ocultas o vinculadas/linked tables).
  * Columnas, tipos nativos, tamaños máximos, nulabilidad y valores por defecto (`DefaultValue`).
  * Claves primarias, índices únicos/compuestos y relaciones declaradas (incluyendo actualizaciones/eliminaciones en cascada).
  * Consultas guardadas (`SELECT`, `INSERT`, `UPDATE`, `DELETE`, `CROSSTAB`/`TRANSFORM`), macros de datos y campos `Attachment` / `OLE Object`.

### Fase 2: Perfilado y Calidad de Datos
Antes de generar DDL, auditar los datos reales para detectar anomalías ocultas:
* **Integridad referencial:** Detectar registros huérfanos en columnas FK candidateadas.
* **Duplicados y nulos:** Verificar unicidad real en claves candidatas y porcentajes de `NULL` o cadenas vacías (`""`).
* **Longitud y caracteres:** Medir longitud máxima real (`MAX(LEN(col))`) frente al límite declarado y detectar caracteres no imprimibles o problemas de codificación (`Windows-1252` → `UTF-8`).
* **Booleanos y fechas:** Verificar valores en campos `Yes/No` (`-1`/`0` en Access) y detectar fechas centinela (ej. `1899-12-30` o `9999-12-31`).

### Fase 3: Normalización de Esquema y Mapeo de Tipos
* **Convención de nombres:** Normalizar identificadores con espacios, tildes, caracteres especiales o palabras reservadas (`[Order]`, `[User]`, `[Fecha Inicio]`) a `snake_case` en minúsculas sin comillas dobles en PostgreSQL, documentando una tabla de equivalencias (`origen` → `destino`).
* **Claves autoincrementales:** Usar `GENERATED ALWAYS AS IDENTITY` (estándar moderno de PostgreSQL) en lugar de `SERIAL`.
* **Adjuntos y BLOBs:** Evaluar extraer `Attachment` / `OLE Object` hacia almacenamiento de objetos (S3/MinIO/filesystem) guardando la URI en PostgreSQL, o usar `BYTEA` solo si el volumen es reducido.

### Fase 4: Traducción de Consultas SQL
Reescribir consultas guardadas de Access eliminando sintaxis propietaria:
* `IIF(cond, a, b)` → `CASE WHEN cond THEN a ELSE b END`
* `NZ(expr, alt)` → `COALESCE(expr, alt)`
* `MID(str, start, len)` → `SUBSTRING(str FROM start FOR len)`
* `DATE()` / `NOW()` → `CURRENT_DATE` / `NOW()`
* Literales de fecha `#MM/DD/YYYY#` → `'YYYY-MM-DD'::date`
* Comodines en `LIKE`: `*` → `%` y `?` → `_` (usar `ILIKE` si se requiere insensibilidad a mayúsculas como en Access).
* `TOP N` → `FETCH FIRST N ROWS WITH TIES` (o `LIMIT N` si no se requieren empates).
* `UPDATE tabla1 INNER JOIN tabla2 ON ... SET ...` → `UPDATE tabla1 SET ... FROM tabla2 WHERE ...`
* Consultas `TRANSFORM ... PIVOT` → `FILTER (WHERE ...)` con agregación condicional o extensión `tablefunc` (`crosstab`).

### Fase 5: Diseño de Migración Repetible e Idempotente
1. **Orden de carga desacoplado:** Crear tablas base sin restricciones `FOREIGN KEY` ni índices secundarios pesados; cargar datos masivamente (`COPY` / `pgloader`); sanear o enviar huérfanos a tablas de cuarentena (`_quarantine`); finalmente aplicar `PRIMARY KEY`, `FOREIGN KEY`, `CHECK` e índices.
2. **Idempotencia:** Diseñar scripts re-ejecutables mediante `TRUNCATE ... CASCADE` en cargas completas de staging o `INSERT ... ON CONFLICT DO UPDATE` en cargas incrementales.
3. **Ajuste de secuencias:** Ejecutar `SELECT setval(pg_get_serial_sequence(...), COALESCE(MAX(id), 1))` tras cargar tablas con columnas `IDENTITY`.
4. **Observabilidad:** Registrar en logs estructurados cada etapa: filas leídas, insertadas, rechazadas/cuarentena, duración y errores por tabla.

### Fase 6: Conciliación, Corte y Rollback
* **Conciliación automatizada:** Comparar entre Access y PostgreSQL:
  * Conteo exacto de filas por tabla (`COUNT(*)`).
  * Sumas de control (`SUM`, `MIN`, `MAX`) en columnas numéricas, monetarias y fechas.
  * Verificación por muestreo aleatorio de registros completos (hash de fila o comparación campo a campo).
* **Plan de corte y rollback:** Documentar ventana de congelamiento de escritura en Access, secuencia de ejecución, criterios de aceptación (Go/No-Go), respaldo previo de PostgreSQL (`pg_dump`) y pasos exactos de reversión.

## Matriz de Referencia Rápida (Access → PostgreSQL)

| Tipo Access | Tipo PostgreSQL Recomendado | Consideración Crítica |
| :--- | :--- | :--- |
| `AutoNumber` (Long) | `INTEGER GENERATED ALWAYS AS IDENTITY` | Usar `BIGINT` si se proyecta alto crecimiento; reiniciar secuencia post-carga. |
| `Byte` / `Integer` | `SMALLINT` | `Byte` en Access es sin signo (`0–255`); validar que no exceda `32767`. |
| `Long Integer` | `INTEGER` | Equivalencia directa de 32 bits. |
| `Single` / `Double` | `REAL` / `DOUBLE PRECISION` | Solo para mediciones científicas/aproximadas, nunca dinero. |
| `Currency` | `NUMERIC(19,4)` | Mantiene los 4 decimales fijos exactos del tipo `Currency` de Jet/ACE. |
| `Decimal` | `NUMERIC(p,s)` | Conservar precisión `p` y escala `s` originales. |
| `Short Text` (1–255) | `VARCHAR(n)` o `TEXT` | En PostgreSQL `TEXT` y `VARCHAR(n)` tienen el mismo rendimiento; usar `CHECK (length(col) <= n)` si se requiere límite estricto. |
| `Long Text` (Memo) | `TEXT` | Limpiar bytes `\x00` y etiquetas RTF si el campo tenía formato enriquecido. |
| `Yes/No` | `BOOLEAN` | Mapear `-1` → `TRUE`, `0` → `FALSE`; definir `NOT NULL DEFAULT FALSE`. |
| `Date/Time` | `TIMESTAMPTZ` / `DATE` / `TIME` | Separar fecha pura de marca temporal con zona horaria. |
| `Replication ID` (GUID) | `UUID` | Convertir formato `{xxxxxxxx-...}` a estándar RFC 4122. |
| `Attachment` / `OLE` | `TEXT` (URI) o `BYTEA` | Preferir almacenamiento externo + ruta/URL si supera decenas de MB. |

## Entregables que Debe Generar el Agente
Al aplicar esta skill sobre un caso real, estructurar la respuesta en estos artefactos:
1. **Reporte de Inventario y Hallazgos:** Resumen de objetos, anomalías de datos, registros huérfanos y riesgos detectados.
2. **Diccionario de Mapeo:** Tabla con `Tabla/Columna Access` → `Tabla/Columna Postgres`, tipo destino y justificación.
3. **Scripts DDL (PostgreSQL):** Separados en `01_schema.sql` (tablas y tipos) y `02_constraints_indexes.sql` (PK, FK, índices y `setval`).
4. **Traducción de Consultas / Vistas:** Código SQL convertido y notas sobre diferencias de comportamiento.
5. **Pipeline ETL y Plan de Conciliación:** Script idempotente de carga + consultas SQL de verificación y runbook de corte/rollback.