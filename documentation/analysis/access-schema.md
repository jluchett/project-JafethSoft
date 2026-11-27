# Análisis de Esquema y Perfilamiento de Datos — `jafeth.mdb` (Microsoft Access / Jet 4.0)

> **Fase:** Fase 1 — Análisis del sistema original (solo lectura; sin scripts DDL/DML todavía)  
> **Especialista:** `database-specialist`  
> **Política de confidencialidad:** Todos los perfiles de datos están estrictamente anonimizados. No se incluyen nombres reales de personas, clientes, proveedores, usuarios, teléfonos, direcciones, correos ni credenciales.  
> **Actualización de decisiones del propietario (2026-11-27 — Ronda 2):** El propietario confirmó que `jafeth.mdb` refleja la estructura real pero sus registros fueron depurados intencionalmente; **decisión definitiva: NO migrar los registros históricos de Access**. Se replicará únicamente la estructura normalizada y el comportamiento en PostgreSQL (`NUMERIC(14,2)` COP con presentación sin decimales redondeada al peso más cercano, `America/Bogota`), utilizando una **tabla de control de consecutivos con `SELECT ... FOR UPDATE`** (números iniciales productivos provistos por el propietario antes del paso a producción), `caja_menor.valor >= 1000.00`, anulación auditada exclusiva de `Administrador` en `facturas`, `caja_menor` y `abonos`, prelación de anulación de abonos activos antes de anular factura, devolución automática transaccional al kardex con prevención de duplicados, y permiso de stock negativo con advertencia en ventas (ver `data-reconciliation-plan.md`, `target-architecture.md` y `ADR-002`/`ADR-007`/`ADR-008`/`ADR-009`).

---

## 1. Convenciones de nivel de evidencia

En todo este documento se clasifica cada afirmación según su fuente verificable:

| Etiqueta | Significado |
|---|---|
| **Confirmado en `.mdb`** | Extraído directamente de la copia de solo lectura de `jafeth.mdb` mediante `DAO.DBEngine.36`, `ADOX.Catalog` y `Microsoft.Jet.OLEDB.4.0` (`Mode=Read`). |
| **Confirmado en SQL de `.vb`** | Verificado directamente en el código fuente VB.NET 2008 (`legacy-vbnet/JafethSoft1.0/*.vb`). |
| **Inferido** | Deducción técnica sustentada en la correlación entre estructura, datos perfilados y comportamiento del código. |
| **No verificable** | Aspecto que no puede comprobarse con el repositorio actual y requiere confirmación del propietario del sistema. |

---

## 2. Metadatos del archivo e integridad verificada

### 2.1 Identificación e integridad del archivo fuente (**Confirmado en `.mdb`**)

| Propiedad | Valor verificado |
|---|---|
| Archivo origen (solo lectura, intacto) | `legacy-vbnet/jafeth.mdb` |
| Tamaño exacto | `4,534,272` bytes (`4.32 MB`) |
| SHA-256 **antes** del análisis | `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B` |
| SHA-256 **después** del análisis | `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B` *(verificado sin modificación de un solo byte)* |
| Copia de trabajo utilizada | `scratch/jafeth_ro_copy.mdb` (atributo `ReadOnly`, fuera de `legacy-vbnet/`, SHA-256 idéntico) |
| Motor / Formato Jet | Jet `4.0` (`ServerVersion=04.00.0000`, `AccessVersion=08.50` — formato Access 2000/2002-2003, `ProjVer=142`) |
| Intercalación (`CollatingOrder`) | `1033` (General / insensible a mayúsculas y tildes en comparaciones Jet estándar) |
| Ruta esperada en despliegue legado | `ruta.ini` → `C:\Program Files (x86)\JLSoft\JafethSoft` + `\jafeth.mdb` (**Confirmado en SQL de `.vb`** y `ruta.ini`) |
| Cadena de conexión legada | `provider=microsoft.jet.oledb.4.0;data source=<rutareal>\jafeth.mdb` (`mdo_principal.vb:39`) (**Confirmado en SQL de `.vb`**) |

### 2.2 Método exacto de inspección (**Confirmado en `.mdb`**)

1. Se copió `legacy-vbnet/jafeth.mdb` a un directorio temporal (`scratch/jafeth_ro_copy.mdb`) con atributo `ReadOnly`.
2. Se ejecutó PowerShell 32-bit (`C:\Windows\SysWOW64\WindowsPowerShell\v1.0\powershell.exe`) con tres interfaces nativas en modo lectura:
   - `DAO.DBEngine.36` (`OpenDatabase(..., False, True)`): extracción exacta de `TableDefs`, `Fields` (tipo DAO, tamaño, `Attributes`, `Required`, `AllowZeroLength`, `DefaultValue`, `ValidationRule`, `Format`, `Description`), `Indexes`, `Relations` (banderas de integridad referencial y cascada), `QueryDefs` y `Containers`.
   - `System.Data.OleDb.OleDbConnection` (`Provider=Microsoft.Jet.OLEDB.4.0;Mode=Read;`): conteo exacto de filas (`SELECT *` / `COUNT(*)`) y perfilamiento estadístico anonimizado.
   - `ADOX.Catalog`: verificación cruzada de `Views` (`23`) y `Procedures` (`8`).
3. Limitaciones observadas del entorno: `Microsoft.ACE.OLEDB.12.0` / `16.0` y `DAO.DBEngine.120` no están instalados en la máquina, pero no fueron necesarios porque `jafeth.mdb` es formato Jet 4.0 nativo y `Jet.OLEDB.4.0` + `DAO 3.6` proporcionaron acceso completo al 100% de metadatos y datos.

### 2.3 Inventario global de contenedores internos de Access (**Confirmado en `.mdb`**)

| Objeto / Contenedor Access | Cantidad | Observaciones |
|---|---:|---|
| Tablas de usuario | **14** | Ver Sección 3. |
| Tablas de sistema (`MSys*` / `~TMP*`) | **13** | `MSysACEs`, `MSysAccessObjects`, `MSysAccessXML`, `MSysNameMap`, `MSysNavPane*` (4), `MSysObjects`, `MSysQueries`, `MSysRelationships`, `MSysSQLComments`, `~TMPCLP219341`. |
| Consultas guardadas (`QueryDefs`) | **31** | 28 consultas nombradas + 3 residuales `~TMPCLP*` (23 vistas + 8 parametrizadas/rotas según `ADOX`). Detalle en `access-queries.md`. |
| Relaciones declaradas (`Relations`) | **6** | Solo **2** tienen Integridad Referencial aplicada (`EnforcedRI`); **4** tienen `DontEnforce`. |
| Formularios internos Access (`Forms`) | **0** | Toda la UI reside en VB.NET WinForms. |
| Reportes internos Access (`Reports`) | **0** | Los reportes residen en Crystal Reports (`.rpt`). |
| Macros Access (`Scripts`) | **0** | Sin macros internas. |
| Módulos VBA (`Modules`) | **0** | Sin código VBA interno. |
| Adjuntos (`Attachment` / `OLE Object`) | **0** | Ninguna tabla tiene columnas tipo `LongBinary`, `Binary` o `Attachment`. |

---

## 3. Inventario completo de tablas de usuario (**Confirmado en `.mdb`**)

### 3.1 Resumen ejecutivo de las 14 tablas

> **Hallazgo técnico:** `DAO TableDef.RecordCount` mostró metadatos desactualizados (`0`) en `fact_detalle` y `movimientos`, mientras que la lectura directa por SQL (`OleDb`) confirmó `12` y `1` filas respectivamente. Todos los conteos oficiales de este documento provienen de lectura SQL real.

| # | Tabla | Filas SQL | `DAO RecordCount` | PK declarada | Índices totales | FK declaradas (como hija) | Uso activo en VB.NET |
|---|---|---:|---:|---|---:|---:|---|
| 1 | `Abonos` | 10 | 10 | **NO TIENE** | 1 (FK) | 1 (`fact_maestro`) | Sí (`frm_abonos`, `frm_facturacion`, vistas) |
| 2 | `cajamenor` | 5 | 5 | `numero` | 1 (PK) | 0 | Sí (`frm_cajamenor`, `frm_diario`, `frm_rpt_egreso`) |
| 3 | `ciudades` | 1 | 1 | `codigo` | 1 (PK) | 0 | **Ninguno** (tabla huérfana/sin uso en `.vb` ni QueryDefs) |
| 4 | `clientes` | 10 | 10 | `codigo` | 1 (PK) | 0 | Sí (`frm_clientes`, `frm_facturacion`, `frm_consultas`, `frm_ventascliente`) |
| 5 | `fact_detalle` | **12** | 0 *(obsoleto)* | **NO TIENE** | 1 (FK) | 1 (`fact_maestro`) | Sí (`frm_facturacion`, vistas) |
| 6 | `fact_maestro` | 8 | 8 | `numero` | 1 (PK) | 1 (`clientes`, *DontEnforce*) | Sí (`frm_facturacion`, vistas) |
| 7 | `grid_ingresos` | 2 | 2 | **NO TIENE** | 0 | 0 | Sí (`frm_ingresos`, `con_griding`) |
| 8 | `movimientos` | **1** | 0 *(obsoleto)* | **NO TIENE** | 0 | 3 (`Productos`, `tbl_usuarios`, `transportadoras`, *DontEnforce*) | Sí (`frm_ingresos`, `frm_facturacion`, vistas) |
| 9 | `Productos` | 102 | 102 | `codigo` | 1 (PK) | 0 | Sí (`frm_productos`, `frm_facturacion`, `frm_ingresos`, `frm_consultas`) |
| 10 | `proveedores` | 2 | 2 | `codigo` | 2 (PK + `idonit`) | 0 | Sí (`frm_proveedores`, `frm_productos`, `frm_consultas`) |
| 11 | `tbl_perfiles` | 3 | 3 | `fld_codigo_perfil` | 1 (PK) | 0 | Sí (`frm_usuario`) |
| 12 | `tbl_usuarios` | 4 | 4 | `fld_cod_usuario` | 1 (PK) | 0 | Sí (`frm_controlacceso`, `frm_usuario`, `con_movi`) |
| 13 | `transportadoras` | 3 | 3 | `codigo` | 2 (PK + `idonit`) | 0 | Sí (`frm_ingresos`, `frm_consultas`) |
| 14 | `Vendedores` | 2 | 2 | `codigo` | 1 (PK) | 0 | **Solo código comentado** en `frm_facturacion` y QueryDef rota `con_vend1` |
| **Total** | **14 tablas** | **165** | — | **10 con PK / 4 sin PK** | **13** | **6** | — |

> **Nota general de esquema:** Ninguna de las 14 tablas posee columnas `AutoIncrement` (`AutoNumber`), `ValidationRule` a nivel tabla ni columna, ni claves foráneas hacia `proveedores`, `tbl_perfiles` o `ciudades`.

---

### 3.2 Estructura detallada por tabla (**Confirmado en `.mdb`**)

#### 1. `Abonos` (10 filas | Creada: `2017-04-22` | Actualizada: `2026-11-26`)
- **PK:** Ninguna (**riesgo crítico**).
- **Índices:** `fact_maestroAbonos (Factura)` `[FOREIGN, Non-Unique]`.

| Ord | Columna | Tipo Access (DAO) | Tamaño | Required | AllowZeroLength | Default | Formato / Notas |
|---:|---|---|---:|:---:|:---:|---|---|
| 0 | `Factura` | `Text` (10) | 255 | No | Sí | — | FK → `fact_maestro.numero` (`EnforcedRI`). Nota: `fact_maestro.numero` es `Text(20)`, aquí es `Text(255)`. |
| 1 | `cliente` | `Text` (10) | 255 | No | Sí | — | Almacena el **nombre del cliente** denormalizado, no el código. |
| 2 | `totalf` | `Long (32-bit)` (4) | 4 | No | No | — | Total de la factura duplicado en cada registro de abono. |
| 3 | `Monto` | `Long (32-bit)` (4) | 4 | No | No | — | Valor del abono (entero 32 bits sin decimales). |
| 4 | `Fecha` | `Date/Time` (8) | 8 | No | No | — | `Format=Long Date`. Almacena fecha + hora real (`Now`). |

#### 2. `cajamenor` (5 filas | Creada: `2017-06-16` | Actualizada: `2017-08-14`)
- **PK:** `PrimaryKey (numero)` `[PK, UNIQUE, REQUIRED]`.

| Ord | Columna | Tipo Access (DAO) | Tamaño | Required | AllowZeroLength | Default | Formato / Notas |
|---:|---|---|---:|:---:|:---:|---|---|
| 0 | `numero` | `Text` (10) | 255 | No* | Sí | — | PK lógica numérica guardada como texto (`1`, `1001`, etc.); *requerida por índice PK. |
| 1 | `nombre` | `Text` (10) | 255 | No | Sí | — | Beneficiario ("Pagado a"). |
| 2 | `valor` | `Long (32-bit)` (4) | 4 | No | No | — | Valor del egreso (entero 32 bits). |
| 3 | `concepto` | `Text` (10) | 255 | No | Sí | — | Concepto del gasto. |
| 4 | `fecha` | `Date/Time` (8) | 8 | No | No | — | `Format=General Date`. Almacena fecha + hora (`Now`). |
| 5 | `letras` | `Text` (10) | 255 | No | Sí | — | Valor escrito en letras para recibo impreso. |
| 6 | `estado` | `Text` (10) | 255 | No | Sí | — | Valores verificados en código/datos: `'ACTIVO'`, `'ANULADO'`. |

#### 3. `ciudades` (1 fila | Creada: `2010-05-31` | Actualizada: `2015-09-29`)
- **PK:** `PrimaryKey (codigo)` `[PK, UNIQUE, REQUIRED]`.

| Ord | Columna | Tipo Access (DAO) | Tamaño | Required | AllowZeroLength | Default | Formato / Notas |
|---:|---|---|---:|:---:|:---:|---|---|
| 0 | `codigo` | `Text` (10) | 4 | No* | Sí | — | Código de ciudad (ej. 3 dígitos). |
| 1 | `nombre` | `Text` (10) | 100 | No | Sí | — | Nombre de ciudad. No referenciada desde `.vb`. |

#### 4. `clientes` (10 filas | Creada: `2008-09-21` | Actualizada: `2010-08-28`)
- **PK:** `PrimaryKey (codigo)` `[PK, UNIQUE, REQUIRED]`.

| Ord | Columna | Tipo Access (DAO) | Tamaño | Required | AllowZeroLength | Default | Formato / Notas |
|---:|---|---|---:|:---:|:---:|---|---|
| 0 | `codigo` | `Text` (10) | 4 | No* | Sí | — | Consecutivo desde `1000` (`frm_clientes.vb`). **Riesgo de desborde en `10000`** (`Text(4)`). |
| 1 | `nombre` | `Text` (10) | 100 | No | Sí | — | Razón social / nombre. |
| 2 | `telefono` | `Text` (10) | 30 | No | Sí | — | Texto libre. |
| 3 | `direccion` | `Text` (10) | 100 | No | Sí | — | Contiene caracteres no-ASCII (`°`, tildes). |
| 4 | `ciudad` | `Text` (10) | 60 | No | Sí | — | Texto libre (nombre de ciudad, no FK a `ciudades.codigo`). |
| 5 | `ccoid` | `Text` (10) | 20 | No | Sí | — | Documento / NIT. Sin índice `UNIQUE` pese a buscarse en `frm_facturacion.vb:2554`. |
| 6 | `email` | `Text` (10) | 60 | No | Sí | — | Sin validación de formato (en muestra contiene 1 carácter o vacío). |

#### 5. `fact_detalle` (12 filas SQL | Creada: `2008-09-15` | Actualizada: `2017-04-20`)
- **PK:** Ninguna (**riesgo crítico**; existe al menos 1 par `(numero, producto)` repetido en la misma factura).
- **Índices:** `fact_maestrofact_detalle (numero)` `[FOREIGN, Non-Unique]`.

| Ord | Columna | Tipo Access (DAO) | Tamaño | Required | AllowZeroLength | Default | Formato / Notas |
|---:|---|---|---:|:---:|:---:|---|---|
| 0 | `numero` | `Text` (10) | 20 | No | No | — | FK → `fact_maestro.numero` (`EnforcedRI`, `UpdateCascade`, `DeleteCascade`). |
| 1 | `producto` | `Text` (10) | 20 | No | No | — | Referencia lógica a `Productos.codigo` (sin FK declarada). |
| 2 | `cantidad` | `Long (32-bit)` (4) | 4 | No | No | `0` | Cantidad facturada entera. |
| 3 | `medida` | `Text` (10) | 255 | **Sí** | No | — | Unidad de medida de la línea (`'Unid'` en los 12 registros). |
| 4 | `precio_unit` | `Long (32-bit)` (4) | 4 | No | No | `0` | Precio unitario entero 32 bits (mientras `Productos.precio` es `Currency`). |
| 5 | `precio_tot` | `Long (32-bit)` (4) | 4 | No | No | `0` | Subtotal de línea (`cantidad * precio_unit`). |

#### 6. `fact_maestro` (8 filas | Creada: `2008-09-15` | Actualizada: `2022-10-08`)
- **PK:** `PrimaryKey (numero)` `[PK, UNIQUE, REQUIRED]`.

| Ord | Columna | Tipo Access (DAO) | Tamaño | Required | AllowZeroLength | Default | Formato / Notas |
|---:|---|---|---:|:---:|:---:|---|---|
| 0 | `numero` | `Text` (10) | 20 | No* | No | — | Número consecutivo de factura desde `1000` (`1185..1192` en muestra). |
| 1 | `fecha` | `Date/Time` (8) | 8 | No | No | — | `Format=General Date`. Almacena fecha + hora (`Now`). |
| 2 | `vencimiento` | `Date/Time` (8) | 8 | No | No | — | `Format=General Date`. Almacena solo fecha (`00:00:00`). |
| 3 | `cliente` | `Text` (10) | 20 | No | No | — | FK lógica a `clientes.codigo` (`Text(4)`) con `DontEnforce`. **5/8 huérfanos**. |
| 4 | `formapago` | `Text` (10) | 50 | No | No | — | Ej. `'CONTADO'`, crédito (verificado `'CONTADO'` en 8/8 filas). |
| 5 | `observaciones` | `Text` (10) | 255 | No | No | — | `frm_facturacion.vb` inserta `'OK'` si viene vacío. |
| 6 | `estado` | `Text` (10) | 50 | No | No | — | Valores en código/datos: `'ACTIVA'`, `'ANULADA'`. |
| 7 | `son` | `Text` (10) | 255 | No | Sí | — | Total de factura en letras. |
| 8 | `abono` | `Long (32-bit)` (4) | 4 | No | No | — | **Solo refleja el abono inicial** al crear la factura; no se actualiza con abonos posteriores. |

> **Observación de evolución de esquema (**Confirmado en `.mdb` y `.vb`**):** `fact_maestro` ya **no tiene** las columnas `vendedor` ni `orden` (comentadas en `frm_facturacion.vb:1978-1979, 2084, 2086`), lo cual dejó rotas las consultas guardadas `con_vend1` y `con_vendedor`.

#### 7. `grid_ingresos` (2 filas | Creada: `2012-04-20` | Actualizada: `2012-04-20`)
- **PK:** Ninguna. **Índices:** 0.

| Ord | Columna | Tipo Access (DAO) | Tamaño | Required | AllowZeroLength | Default | Formato / Notas |
|---:|---|---|---:|:---:|:---:|---|---|
| 0 | `consecutivo` | `Text` (10) | 255 | No | Sí | — | Ej. `'EDA1'`, `'EDA2'`. Relación lógica con `movimientos.consecutivo`. |
| 1 | `cod_prod` | `Text` (10) | 255 | No | Sí | — | Referencia lógica a `Productos.codigo`. |
| 2 | `cant_prod` | `Long (32-bit)` (4) | 4 | No | No | — | Cantidad original sin conversión a gramos/cm (`frm_ingresos.vb:362`). |
| 3 | `med_prod` | `Text` (10) | 255 | No | Sí | — | Unidad original del ingreso (`'unid'`, `'Unid'`). |

#### 8. `movimientos` (1 fila SQL | Creada: `2010-05-31` | Actualizada: `2014-10-08`)
- **PK:** Ninguna. **Índices:** 0 (a pesar de 3 relaciones declaradas con `DontEnforce`).

| Ord | Columna | Tipo Access (DAO) | Tamaño | Required | AllowZeroLength | Default | Formato / Descripción Access |
|---:|---|---|---:|:---:|:---:|---|---|
| 0 | `consecutivo` | `Text` (10) | 10 | **Sí** | No | — | Prefijo `'EDA'` (entrada) o `'SDA'` (salida) + número. |
| 1 | `cod_prod` | `Text` (10) | 20 | **Sí** | No | — | Relación `DontEnforce` → `Productos.codigo`. |
| 2 | `cant_prod` | `Double` (7) | 8 | **Sí** | No | — | **Tipo flotante**; almacena cantidad convertida a unidad base (g/cm/und), negativa en salidas (según lógica `frm_facturacion`). |
| 3 | `fecha_mov` | `Date/Time` (8) | 8 | No | No | — | `Format=General Date`. |
| 4 | `cod_usuario` | `Text` (10) | 50 | No | Sí | — | Relación `DontEnforce` → `tbl_usuarios.fld_cod_usuario`. |
| 5 | `fact_mov` | `Text` (10) | 20 | No | Sí | — | `Desc`: *"factura proveedor - factura venta"*. |
| 6 | `val_fact` | `Currency` (5) | 8 | No | No | — | `Fmt=$#,##0.00;-$#,##0.00`. `Desc`: *"valor factura proveedor"*. |
| 7 | `tipo_mov` | `Text` (10) | 10 | No | Sí | — | `Desc`: *"entrada - salida"*. |
| 8 | `guia_transp` | `Text` (10) | 30 | No | Sí | — | En `frm_ingresos` recibe guía; en `frm_facturacion:2173` recibe **la fecha de factura** (`lbl_fecha.Text`, bug legado). |
| 9 | `cod_transp` | `Text` (10) | 4 | **Sí** | No | — | Relación `DontEnforce` → `transportadoras.codigo`. `Desc`: *"codigo de la transportadora"*. En ventas se quema `'003'`. |

#### 9. `Productos` (102 filas | Creada: `2008-09-15` | Actualizada: `2014-10-08`)
- **PK:** `PrimaryKey (codigo)` `[PK, UNIQUE, REQUIRED]`.

| Ord | Columna | Tipo Access (DAO) | Tamaño | Required | AllowZeroLength | Default | Formato / Notas |
|---:|---|---|---:|:---:|:---:|---|---|
| 0 | `codigo` | `Text` (10) | 20 | No* | No | — | Código numérico 3 dígitos en muestra (`100..400`). |
| 1 | `descripcion` | `Text` (10) | 100 | No | No | — | 10 registros con espacios al inicio/final; 6 con no-ASCII. |
| 2 | `medida` | `Text` (10) | 255 | No | Sí | — | Variantes de mayúsculas/espacios (`'UNID'`, `'UND'`, `'Unid '`). |
| 3 | `precio` | `Currency` (5) | 8 | No | No | — | `Fmt=$#,##0.00;-$#,##0.00`. 7 productos con precio `0`. |
| 4 | `proveedor` | `Text` (10) | 4 | **Sí** | No | — | Referencia lógica a `proveedores.codigo` (sin FK). **30/102 huérfanos**. |

#### 10. `proveedores` (2 filas | Creada: `2010-05-31` | Actualizada: `2026-11-26`)
- **PK:** `PrimaryKey (codigo)` `[PK, UNIQUE, REQUIRED]`.
- **Otros índices:** `idonit (idonit)` `[Non-Unique]`.

| Ord | Columna | Tipo Access (DAO) | Tamaño | Required | AllowZeroLength | Default | Formato / Notas |
|---:|---|---|---:|:---:|:---:|---|---|
| 0 | `codigo` | `Text` (10) | 4 | No* | Sí | — | En muestra solo `'001'` y `'003'`. |
| 1 | `nombre` | `Text` (10) | 100 | No | Sí | — | Razón social. |
| 2 | `telefono` | `Text` (10) | 30 | No | Sí | — | Texto libre. |
| 3 | `direccion` | `Text` (10) | 100 | No | Sí | — | Dirección. |
| 4 | `ciudad` | `Text` (10) | 30 | **Sí** | No | — | Nombre de ciudad en texto (no FK a `ciudades.codigo`). |
| 5 | `idonit` | `Text` (10) | 20 | No | Sí | — | Indexado (no único). |
| 6 | `email` | `Text` (10) | 100 | No | Sí | — | Correo electrónico. |

#### 11. `tbl_perfiles` (3 filas | Creada: `2008-09-22` | Actualizada: `2008-09-22`)
- **PK:** `PrimaryKey (fld_codigo_perfil)` `[PK, UNIQUE, REQUIRED]`.
- **Valores de catálogo no sensibles (**Confirmado en `.mdb`**):** `'01'` = `Administrador`, `'02'` = `Contador`, `'03'` = `Vendedor`.

| Ord | Columna | Tipo Access (DAO) | Tamaño | Required | AllowZeroLength | Default | Formato / Notas |
|---:|---|---|---:|:---:|:---:|---|---|
| 1 | `fld_codigo_perfil` | `Text` (10) | 50 | No* | No | — | PK. Ordinal inicia en 1 (columna 0 fue eliminada históricamente). |
| 2 | `fld_nom_perfil` | `Text` (10) | 50 | No | No | — | Nombre del rol/perfil. |

#### 12. `tbl_usuarios` (4 filas | Creada: `2008-09-22` | Actualizada: `2012-01-12`)
- **PK:** `PrimaryKey (fld_cod_usuario)` `[PK, UNIQUE, REQUIRED]`.

| Ord | Columna | Tipo Access (DAO) | Tamaño | Required | AllowZeroLength | Default | Formato / Notas |
|---:|---|---|---:|:---:|:---:|---|---|
| 1 | `fld_cod_usuario` | `Text` (10) | 50 | No* | No | — | PK numérica 3 dígitos (`001..913`). |
| 2 | `fld_nom_usuario` | `Text` (10) | 50 | No | No | — | Nombre del usuario. |
| 3 | `fld_contraseña_usuario` | `Text` (10) | 50 | No | No | — | **Carácter no-ASCII `ñ` en identificador.** Almacena texto ofuscado con desplazamiento reversible `ChrW(127 + Asc(c))` (`mdo_principal.vb:23-32`), longitud 4 en todos los registros. **Vulnerabilidad crítica de seguridad.** |
| 4 | `fld_cod_perfil_usuario` | `Text` (10) | 50 | No | No | — | Referencia lógica a `tbl_perfiles.fld_codigo_perfil` (sin FK). Los 4 usuarios tienen perfil `'01'`. |

#### 13. `transportadoras` (3 filas | Creada: `2010-05-31` | Actualizada: `2015-09-29`)
- **PK:** `PrimaryKey (codigo)` `[PK, UNIQUE, REQUIRED]`.
- **Otros índices:** `idonit (idonit)` `[Non-Unique]`.

| Ord | Columna | Tipo Access (DAO) | Tamaño | Required | AllowZeroLength | Default | Formato / Notas |
|---:|---|---|---:|:---:|:---:|---|---|
| 0 | `codigo` | `Text` (10) | 4 | No* | Sí | — | 3 dígitos (`001..003`). |
| 1 | `nombre` | `Text` (10) | 100 | No | Sí | — | Nombre transportadora. |
| 2 | `telefono` | `Text` (10) | 30 | No | Sí | — | Teléfono. |
| 3 | `direccion` | `Text` (10) | 100 | No | Sí | — | Dirección. |
| 4 | `ciudad` | `Text` (10) | 60 | **Sí** | No | — | Nombre de ciudad en texto. |
| 5 | `idonit` | `Text` (10) | 30 | No | Sí | — | Indexado (no único). |
| 6 | `email` | `Text` (10) | 100 | No | Sí | — | Correo electrónico. |

#### 14. `Vendedores` (2 filas | Creada: `2008-09-15` | Actualizada: `2015-09-29`)
- **PK:** `PrimaryKey (codigo)` `[PK, UNIQUE, REQUIRED]`.

| Ord | Columna | Tipo Access (DAO) | Tamaño | Required | AllowZeroLength | Default | Formato / Notas |
|---:|---|---|---:|:---:|:---:|---|---|
| 0 | `codigo` | `Text` (10) | 4 | No* | No | — | Código 3 dígitos (`001..004`). |
| 1 | `nombre` | `Text` (10) | 120 | No | No | — | Nombre vendedor. |
| 2 | `direccion` | `Text` (10) | 100 | No | Sí | — | 1 nulo / 2 filas. |
| 3 | `telefono` | `Text` (10) | 30 | No | Sí | — | 1 nulo / 2 filas. |
| 4 | `ciudad` | `Text` (10) | 4 | **Sí** | No | — | **Inconsistencia:** almacena código numérico (`3` dígitos) a diferencia de otras tablas, y contiene `1 NULL` pese a `Required=True`. |
| 5 | `email` | `Text` (10) | 100 | No | Sí | — | 1 nulo / 2 filas. |

---

## 4. Relaciones declaradas vs. relaciones implícitas

### 4.1 Relaciones declaradas en `jafeth.mdb` (**Confirmado en `.mdb`**)

| Nombre de relación | Tabla padre | Tabla hija | Campos | Atributos DAO | Integridad activa | Cascada | Estado real en datos |
|---|---|---|---|---:|:---:|---|---|
| `fact_maestrofact_detalle` | `fact_maestro` | `fact_detalle` | `numero → numero` | `4352` | **Sí (`EnforcedRI`)** | `UPDATE` y `DELETE CASCADE` | 0 huérfanos |
| `fact_maestroAbonos` | `fact_maestro` | `Abonos` | `numero → Factura` | `0` | **Sí (`EnforcedRI`)** | Ninguna | 0 huérfanos |
| `clientesfact_maestro` | `clientes` | `fact_maestro` | `codigo → cliente` | `2` | **NO (`DontEnforce`)** | Ninguna | **5/8 facturas huérfanas** |
| `Productosmovimientos` | `Productos` | `movimientos` | `codigo → cod_prod` | `2` | **NO (`DontEnforce`)** | Ninguna | **1/1 movimiento huérfano** |
| `tbl_usuariosmovimientos` | `tbl_usuarios` | `movimientos` | `fld_cod_usuario → cod_usuario` | `2` | **NO (`DontEnforce`)** | Ninguna | 0 huérfanos |
| `transportadorasmovimientos` | `transportadoras` | `movimientos` | `codigo → cod_transp` | `2` | **NO (`DontEnforce`)** | Ninguna | 0 huérfanos |

### 4.2 Relaciones implícitas no declaradas (**Confirmado en SQL de `.vb` / QueryDefs** e **Inferido**)

| Tabla origen (hija) | Columna | Tabla destino (padre) | Columna | Evidencia | Huérfanos en `.mdb` |
|---|---|---|---|---|---:|
| `fact_detalle` | `producto` | `Productos` | `codigo` | `con_repfactura`, `con_vprod`, `frm_facturacion.vb:1249` | 0 / 12 |
| `Productos` | `proveedor` | `proveedores` | `codigo` | `frm_productos.vb:499,550` (`cmb_provee`) | **30 / 102** (8 códigos inexistentes) |
| `tbl_usuarios` | `fld_cod_perfil_usuario` | `tbl_perfiles` | `fld_codigo_perfil` | `frm_usuario.vb:417,479` (`cmb_perfiles`) | 0 / 4 |
| `grid_ingresos` | `cod_prod` | `Productos` | `codigo` | `con_griding` (`WHERE a.cod_prod=b.codigo`) | 0 / 2 |
| `grid_ingresos` | `consecutivo` | `movimientos` | `consecutivo` | `frm_ingresos.vb:63,250,312,360` | **2 / 2** (`EDA1`, `EDA2` no existen en `movimientos`) |
| `Abonos` | `cliente` *(nombre)* | `clientes` | `nombre` *(texto)* | `frm_facturacion.vb:2098`, `frm_ventascliente.vb:543` | **6 / 10** (los mismos 5 clientes huérfanos de `fact_maestro`) |
| `clientes` / `proveedores` / `transportadoras` | `ciudad` *(nombre)* | `ciudades` | `nombre` | **Inferido** (no hay JOIN en código) | 5/10 clientes, 1/2 proveedores, 0/3 transp. |
| `Vendedores` | `ciudad` *(código)* | `ciudades` | `codigo` | **Inferido** (tamaño `Text(4)` y patrón `999`) | 1 / 2 (`NULL`) |
| `movimientos` | `fact_mov` | `fact_maestro` | `numero` | `frm_facturacion.vb:2170` (solo en `tipo_mov='SALIDA'`) | 1 / 1 (`fact_mov='1000'` no está en `fact_maestro`) |

### 4.3 Diagrama Entidad-Relación (Estado actual en Access)

```mermaid
erDiagram
    clientes ||--o{ fact_maestro : "codigo -> cliente (DontEnforce, 5 huerfanos)"
    fact_maestro ||--o{ fact_detalle : "numero -> numero (EnforcedRI, CASCADE)"
    fact_maestro ||--o{ Abonos : "numero -> Factura (EnforcedRI)"
    Productos ||--o{ fact_detalle : "codigo -> producto (Implicita)"
    proveedores ||--o{ Productos : "codigo -> proveedor (Implicita, 30 huerfanos)"
    Productos ||--o{ movimientos : "codigo -> cod_prod (DontEnforce, 1 huerfano)"
    Productos ||--o{ grid_ingresos : "codigo -> cod_prod (Implicita)"
    tbl_usuarios ||--o{ movimientos : "fld_cod_usuario -> cod_usuario (DontEnforce)"
    transportadoras ||--o{ movimientos : "codigo -> cod_transp (DontEnforce)"
    tbl_perfiles ||--o{ tbl_usuarios : "fld_codigo_perfil -> fld_cod_perfil_usuario (Implicita)"

    cajamenor {
        text numero PK
        long valor
        datetime fecha
        text estado
    }
    ciudades {
        text codigo PK
        text nombre
    }
    Vendedores {
        text codigo PK
        text nombre
        text ciudad
    }
```

---

## 5. Perfilamiento anonimizado de datos y hallazgos de calidad (**Confirmado en `.mdb`**)

### 5.1 Resumen cuantitativo y rangos por tabla (sin datos personales)

| Tabla | Filas | Nulos detectados | Cadenas vacías (`""`) | Rangos de claves numéricas (`VAL`) | Rangos de fechas y componente hora | Métricas financieras / cantidad |
|---|---:|---:|---:|---|---|---|
| `Abonos` | 10 | 0 | 0 | `Factura`: `1185..1192` (8 distintas) | `2017-06-30 10:31:30` .. `2017-07-15 12:56:54` (10/10 con hora) | `SUM(Monto)=1,063,000` (`min=0, max=837,000`); `SUM(totalf)=1,948,000` *(inflado por repetición)* |
| `cajamenor` | 5 | 0 | 0 | `numero`: `1..1001` (longitudes `1..4`) | `2017-06-16 08:47:42` .. `2018-04-04 11:46:39` (5/5 con hora) | `SUM(valor)=809,600` (`min=3,000, max=618,600`); 5/5 `ACTIVO` |
| `ciudades` | 1 | 0 | 0 | `codigo`: `1..1` (`len=3`, `'999'`) | N/A | N/A |
| `clientes` | 10 | 0 | 1 (`email`) | `codigo`: `1000..1009` (`len=4`) | N/A | `email` tiene longitud `0..1` (valores basura/placeholder, no correos reales) |
| `fact_detalle` | 12 | 0 | 0 | `numero`: `1185..1192`; `producto`: 7 distintos (`len=3`) | N/A | `SUM(cantidad)=147`; `SUM(precio_tot)=1,063,000`; `0` errores en `cantidad * precio_unit = precio_tot` |
| `fact_maestro` | 8 | 0 | 0 | `numero`: `1185..1192` (`len=4`) | `fecha`: `2017-06-30 10:31:30` .. `2017-07-01 17:13:25` (8/8 con hora); `vencimiento`: `2017-06-30` .. `2017-07-01` (0/8 con hora) | `SUM(abono)=198,000` (**diverge de `SUM(Abonos.Monto)=1,063,000`**); 8/8 `CONTADO`, 8/8 `ACTIVA` |
| `grid_ingresos` | 2 | 0 | 0 | `consecutivo`: `EDA1`, `EDA2` | N/A | `SUM(cant_prod)=150` (`50`, `100`); `med_prod`: `'unid'`, `'Unid'` |
| `movimientos` | 1 | 0 | 0 | `consecutivo`: `SDA1000`; `cod_prod`: `1000` (`len=4`) | `fecha_mov`: `2017-04-20 18:48:48` (con hora) | `cant_prod=3000` *(positivo pese a `tipo_mov='SALIDA'`)*; `val_fact=39,000`; `guia_transp` tiene patrón fecha `'99/99/9999'` |
| `Productos` | 102 | 0 | 0 | `codigo`: `100..400` (`len=3`) | N/A | `SUM(precio)=2,509,944` (`min=0, max=320,000`; **7 productos con `precio=0`**) |
| `proveedores` | 2 | 0 | 0 | `codigo`: `1..3` (`'001'`, `'003'`) | N/A | N/A |
| `tbl_perfiles` | 3 | 0 | 0 | `fld_codigo_perfil`: `'01'`, `'02'`, `'03'` | N/A | Catálogo completo |
| `tbl_usuarios` | 4 | 0 | 0 | `fld_cod_usuario`: `1..913` (`len=3`) | N/A | 4/4 con perfil `'01'`; 4/4 contraseñas de longitud 4 no-ASCII (`encrip`) |
| `transportadoras` | 3 | 0 | 0 | `codigo`: `1..3` (`len=3`) | N/A | N/A |
| `Vendedores` | 2 | 4 (`dir`, `tel`, `ciu`, `email` en 1 fila) | 0 | `codigo`: `1..4` (`len=3`) | N/A | **1 registro viola `Required=True` en `ciudad`** |

### 5.2 Anomalías críticas de calidad de datos y consistencia financiera (**Confirmado en `.mdb`**)

1. **Huérfanos referenciales severos (probable base recortada/anonimizada para entrega — *Inferido*):**
   - `fact_maestro → clientes`: **5 de 8 facturas** (`#1186, #1187, #1190, #1191, #1192`) referencian códigos de cliente (`1066`, `1094`, `1108`, `1109`) que **no existen** en `clientes` (`1000..1009`). Como efecto directo, las consultas `con_diario`, `con_termino` y `con_repfactura` (que hacen `INNER JOIN clientes`) **ocultan silenciosamente 5 de las 8 facturas**!
   - `Productos → proveedores`: **30 de 102 productos** referencian 8 códigos de proveedor inexistentes (`002`, `004`, `005`, `101`, `102`, `103`, `104`, `107`, `108`) porque en `proveedores` solo existen `'001'` y `'003'`.
   - `movimientos → Productos`: El único registro en `movimientos` (`SDA1000`) referencia `cod_prod='1000'` (inexistente en `Productos`) y `fact_mov='1000'` (inexistente en `fact_maestro`), por lo que `con_existencia` devuelve `0` filas.
   - `grid_ingresos → movimientos`: Las 2 entradas `EDA1` y `EDA2` presentes en `grid_ingresos` no tienen su contraparte en `movimientos`.

2. **Divergencia de saldos/abonos entre `fact_maestro.abono` y `Abonos`:**
   - En las 8 facturas existentes, `SUM(fact_detalle.precio_tot) = 1,063,000` coincide exactamente con `SUM(Abonos.Monto) = 1,063,000` (saldo final = `0` en las 8 facturas).
   - Sin embargo, `SUM(fact_maestro.abono) = 198,000` porque `fact_maestro.abono` guarda únicamente el **abono inicial** al crear la factura y nunca se actualiza cuando se registran abonos posteriores en `frm_abonos.vb`:
     - Factura `#1189`: `det_sum=48,000`, `fact_maestro.abono=20,000`, `Abonos` tiene 2 pagos que suman `48,000`.
     - Factura `#1191`: `det_sum=837,000`, `fact_maestro.abono=0`, `Abonos` tiene 2 filas (1 con `Monto=0` creada al emitir la factura y 1 con `Monto=837,000`).
   - Existe `1` registro en `Abonos` con `Monto = 0` insertado obligatoriamente por `frm_facturacion.vb:2096` para evitar que `INNER JOIN con_abonos` desaparezca la factura.

3. **Campos numéricos/monetarios y fechas (verificación explícita):**
   - **Confirmado en `.mdb`:** Las columnas monetarias (`Abonos.totalf`, `Abonos.Monto`, `cajamenor.valor`, `fact_detalle.precio_unit`, `fact_detalle.precio_tot`, `fact_maestro.abono`) **no están almacenadas como texto en `.mdb`**, sino como **`Long (32-bit integer)`**, y `Productos.precio` / `movimientos.val_fact` como **`Currency`**. Las columnas de fecha (`Abonos.Fecha`, `cajamenor.fecha`, `fact_maestro.fecha`, `fact_maestro.vencimiento`, `movimientos.fecha_mov`) están almacenadas como **`Date/Time` nativo**.
   - **Confirmado en SQL de `.vb`:** Sin embargo, el código VB.NET **sí envía todos los valores monetarios, numéricos y de fecha como texto entre comillas simples (`'...'`)** (incluso con formato moneda `$` en `frm_abonos.vb:85,139` y fechas dependientes del locale de Windows con `Now` y `DateValue(...)`), dependiendo de la coerción implícita de Access Jet.
   - **Claves numéricas como texto:** `fact_maestro.numero`, `cajamenor.numero`, `clientes.codigo`, `Productos.codigo`, `proveedores.codigo`, `transportadoras.codigo`, `Vendedores.codigo`, `ciudades.codigo` y `tbl_usuarios.fld_cod_usuario` se almacenan como `Text` pero se operan numéricamente con `VAL(...)`, provocando ordenamiento lexicográfico incorrecto (`"1001" < "2"`) y límite físico de 4 caracteres en `clientes.codigo` (`Text(4)`).

4. **Sensibilidad a mayúsculas y espacios (Access vs. PostgreSQL):**
   - `Productos.medida`: Jet `GROUP BY` colapsa los 102 productos en 2 valores (`UNID`: 97, `UND`: 5), pero el perfilamiento sensible a mayúsculas/espacios reveló **3 variantes distintas**: `'UNID'` (96), `'UND'` (5) y `'Unid '` con espacio final (1); adicionalmente `fact_detalle.medida` usa `'Unid'` (12) y `grid_ingresos.med_prod` usa `'unid'` (1) y `'Unid'` (1).
   - `Productos.descripcion`: **10** de 102 registros tienen espacios iniciales o finales (`trimIssues=10`) y 6 tienen caracteres no-ASCII.
   - En PostgreSQL las comparaciones `=` y `GROUP BY` son sensibles a mayúsculas y espacios finales, lo que rompería consultas heredadas si no se normaliza.

5. **Integridad de línea de factura (`fact_detalle`):**
   - Se detectó **1 par `(numero, producto)` duplicado** dentro de una misma factura, demostrando que una factura puede tener múltiples líneas del mismo producto; por tanto, `(numero, producto)` no puede ser PK única.

6. **Datos de baja calidad en catálogos:**
   - `clientes.email`: 10/10 registros tienen longitud `0..1` (7 dígitos sueltos `'9'`, 2 letras `'A'`, 1 vacío `''`), ninguno es un correo válido.
   - `Productos.precio`: 7 productos tienen `precio = 0`.
   - `Vendedores`: 1 de 2 registros tiene `NULL` en `direccion`, `telefono`, `ciudad` (pese a `Required=True`) y `email`.

---

## 6. Propuesta de mapeo de tipos Access → PostgreSQL y esquema objetivo

> **Nota:** Esta sección es una **propuesta de diseño (Fase 1)** sujeta a aprobación del arquitecto y del usuario antes de generar migraciones en `database/migrations/` (Fase 2+).

### 6.1 Reglas generales de mapeo de tipos

| Tipo Access (Jet 4.0) | Uso en `jafeth.mdb` | Tipo PostgreSQL propuesto | Justificación técnica |
|---|---|---|---|
| `Currency` (8 bytes, escala fija 4) | `Productos.precio`, `movimientos.val_fact` | `NUMERIC(14, 2)` *(o `NUMERIC(14, 4)` si negocio requiere 4 decimales)* | Precisión exacta sin errores de coma flotante; jamás usar `REAL`/`DOUBLE PRECISION` para dinero. |
| `Long (32-bit)` usado como dinero | `fact_detalle.precio_unit/tot`, `fact_maestro.abono`, `Abonos.totalf/Monto`, `cajamenor.valor` | `NUMERIC(14, 2)` | Elimina el riesgo de desbordamiento de `INT4` (~2.14B) y unifica con `Currency` permitiendo centavos si se requieren. |
| `Long (32-bit)` usado como cantidad entera | `fact_detalle.cantidad`, `grid_ingresos.cant_prod` | `INTEGER` o `NUMERIC(14, 3)` | Si todas las ventas/inventario soportan fracciones (kg/m), `NUMERIC(14, 3)` unifica con `movimientos`. |
| `Double` (flotante IEEE 754) | `movimientos.cant_prod` | `NUMERIC(14, 3)` | Evita deriva de punto flotante en sumas acumuladas de inventario (`SUM(cant_prod)`). |
| `Date/Time` con hora real | `fact_maestro.fecha`, `Abonos.Fecha`, `cajamenor.fecha`, `movimientos.fecha_mov` | `TIMESTAMPTZ` (zona `America/Bogota` en aplicación) o `TIMESTAMP WITHOUT TIME ZONE` | Preserva la hora exacta ya almacenada; preferible `TIMESTAMPTZ` acordando zona horaria única con negocio (inferido Colombia por NIT/pesos/ciudades). |
| `Date/Time` solo fecha (`00:00:00`) | `fact_maestro.vencimiento` | `DATE` | Semántica pura de fecha de vencimiento sin ambigüedad de medianoche/zona horaria. |
| `Text(n)` identificadores / códigos | `codigo`, `numero`, `consecutivo` | `VARCHAR(n)` (ampliando `Text(4)` a `VARCHAR(20)` donde haya riesgo de desborde, p. ej. `clientes.codigo`) + clave subrogada `BIGINT GENERATED ALWAYS AS IDENTITY` opcional/recomendada | Evita colisión en `10000` para clientes y permite secuencias transaccionales seguras (`SEQUENCE`). |
| `Text(255)` campos descriptivos | `observaciones`, `concepto`, `son`, `letras`, `descripcion` | `VARCHAR(255)` o `TEXT` | PostgreSQL almacena `VARCHAR` y `TEXT` igual; usar `VARCHAR(n)` solo donde exista restricción de negocio real. |
| Identificadores con `ñ` / prefijos `fld_` | `tbl_usuarios.fld_contraseña_usuario` | `snake_case` ASCII (`users.password_hash`) | Evita errores de codificación, comillas obligatorias y migración de contraseñas inseguras. |

### 6.2 Propuesta de tabla-a-tabla, claves y restricciones en PostgreSQL

| Tabla Access | Tabla PostgreSQL propuesta | PK propuesta | FKs y restricciones clave recomendadas | Notas de modernización |
|---|---|---|---|---|
| `tbl_perfiles` | `roles` (o `perfiles`) | `code VARCHAR(10) PK` (o `id BIGINT IDENTITY`) | `UNIQUE (name)` | Sembrar `ADMIN ('01')`, `CONTADOR ('02')`, `VENDEDOR ('03')`. |
| `tbl_usuarios` | `usuarios` | `id BIGINT GENERATED ALWAYS AS IDENTITY` + `codigo VARCHAR(20) UNIQUE NOT NULL` | `FK (perfil_code) -> perfiles(code)`, `CHECK (length(password_hash) >= 60)` | Reemplazar `encrip` (+127) por **BCrypt/Argon2**; agregar `activo BOOLEAN DEFAULT TRUE`, `must_change_password BOOLEAN DEFAULT TRUE`. |
| `ciudades` | `ciudades` *(evaluar si mantener)* | `codigo VARCHAR(10) PK` | `UNIQUE (nombre)` | Confirmar con negocio si se normaliza `ciudad` en clientes/proveedores o permanece texto libre. |
| `clientes` | `clientes` | `id BIGINT IDENTITY` + `codigo VARCHAR(20) UNIQUE NOT NULL` | `CHECK (codigo <> '')`, índice en `ccoid` (evaluar `UNIQUE`), `TRIM()` en campos texto | Consecutivo atómico vía `control_consecutivos` (`SELECT FOR UPDATE`, números iniciales productivos provistos por el propietario antes de producción). Ampliar `codigo` más allá de 4 caracteres. |
| `proveedores` | `proveedores` | `id BIGINT IDENTITY` + `codigo VARCHAR(20) UNIQUE NOT NULL` | Índice en `idonit` | Resolver 8 códigos de proveedor faltantes antes de activar FK desde `productos`. |
| `transportadoras` | `transportadoras` | `id BIGINT IDENTITY` + `codigo VARCHAR(20) UNIQUE NOT NULL` | Índice en `idonit` | Mantener catálogo; verificar si `'003'` sigue siendo transportadora por defecto en ventas. |
| `Vendedores` | `vendedores` *(evaluar vigencia)* | `codigo VARCHAR(20) PK` | — | Confirmar con negocio si se reactiva o se descarta en el sistema web. |
| `Productos` | `productos` | `id BIGINT IDENTITY` + `codigo VARCHAR(20) UNIQUE NOT NULL` | `FK (proveedor_id) -> proveedores(id)` *(post-saneamiento)*, `CHECK (precio >= 0)` | Normalizar `medida` a catálogo controlado (`UNID`, `Kg`, `grs`, `m`, `cm`, etc.) y aplicar `TRIM()` a `descripcion`. |
| `fact_maestro` | `facturas` | `id BIGINT IDENTITY` + `numero BIGINT UNIQUE NOT NULL` | `FK (cliente_id) -> clientes(id) ON DELETE RESTRICT`, `CHECK (estado IN ('ACTIVA','ANULADA'))`, auditoría obligatoria al anular | Consecutivo atómico vía `control_consecutivos` (`SELECT FOR UPDATE`); sin IVA ni descuentos; `total NUMERIC(14,2)` verificado en backend; `created_by`; no se anula si tiene abonos activos. |
| `fact_detalle` | `factura_detalles` | **`id BIGINT GENERATED ALWAYS AS IDENTITY`** *(corrige falta de PK)* | `FK (factura_id) -> facturas(id) ON DELETE RESTRICT`, `FK (producto_id) -> productos(id) ON DELETE RESTRICT`, `CHECK (cantidad > 0)`, `CHECK (precio_unit >= 0)`, `CHECK (precio_tot = cantidad * precio_unit)` | Eliminar `ON DELETE CASCADE` destructivo sobre documentos contables; operaciones inmutables (solo anulación de factura por Admin). |
| `Abonos` | `abonos` | **`id BIGINT GENERATED ALWAYS AS IDENTITY`** *(corrige falta de PK)* | `FK (factura_id) -> facturas(id) ON DELETE RESTRICT`, `CHECK (monto > 0)`, `CHECK (estado IN ('ACTIVO','ANULADO'))` + auditoría obligatoria en anulación | Eliminar columnas redundantes `cliente` (nombre texto) y `totalf` (duplicado); incluir `estado`, `anulado_por`, `anulado_en`, `motivo_anulacion` (anulación individual exclusiva de Administrador, requerida antes de anular factura); calcular totales y saldos con `LEFT JOIN` sumando únicamente abonos `'ACTIVO'`. |
| `cajamenor` | `caja_menor` | `id BIGINT IDENTITY` + `numero BIGINT UNIQUE NOT NULL` | `CHECK (valor >= 1000.00)`, `CHECK (estado IN ('ACTIVO','ANULADO'))` + auditoría obligatoria en anulación | Consecutivo atómico vía `control_consecutivos` (`SELECT FOR UPDATE`); monto mínimo `\$1.000` COP confirmado; inmutable (solo anulación auditada por Admin). |
| `movimientos` | `movimientos_inventario` | **`id BIGINT GENERATED ALWAYS AS IDENTITY`** *(corrige falta de PK)* | `FK (producto_id)`, `FK (usuario_id)`, `FK (transportadora_id)`, `CHECK (tipo_mov IN ('ENTRADA','SALIDA','ANULACION_VENTA'))`, índice `UNIQUE` parcial en `(factura_detalle_id)` donde `tipo_mov = 'ANULACION_VENTA'` | `cant_prod` en `NUMERIC(14,3)` con signo consistente (`+` entrada / anulación venta, `-` salida); admite stock negativo en ventas (con advertencia); devolución automática en misma transacción de anulación de factura sin duplicados y preservando movimientos originales. |
| `grid_ingresos` | *(absorber en `movimientos_inventario` o `ingresos_detalle`)* | `id BIGINT IDENTITY` | `FK (movimiento_id)` o `FK (producto_id)` | En el legado solo existe para recordar la cantidad/unidad original antes de la conversión a gramos/cm en `movimientos`; puede unificarse guardando `cantidad_original`, `medida_original` y `cantidad_base` en una sola tabla transaccional. |

---

## 7. Riesgos técnicos y preguntas abiertas

### 7.1 Matriz de riesgos de esquema y datos

| # | Riesgo | Severidad | Evidencia | Mitigación recomendada |
|---|---|---|---|---|
| R1 | **Falta de integridad referencial real en 4 de 6 relaciones + FKs ausentes** (5/8 facturas y 30/102 productos huérfanos) | **Crítica** | Confirmado en `.mdb` | Definir política de saneamiento con negocio (restaurar maestros desde producción o crear registros históricos marcador/quarantine) antes de activar FKs en PostgreSQL. |
| R2 | **Tablas transaccionales sin PK** (`Abonos`, `fact_detalle`, `movimientos`, `grid_ingresos`) | **Alta** | Confirmado en `.mdb` | Incorporar `BIGINT GENERATED ALWAYS AS IDENTITY` en PostgreSQL y clave de trazabilidad/deduplicación durante ETL. |
| R3 | **Cifrado trivial reversible de contraseñas** (`ChrW(127 + Asc(c))`) y columna `fld_contraseña_usuario` con `ñ` | **Crítica** | Confirmado en `.mdb` y `.vb` | No migrar texto ofuscado; migrar usuarios con contraseña temporal/re-hasheada con BCrypt/Argon2 y forzar cambio en primer ingreso. |
| R4 | **Concurrencia en consecutivos (`MAX(VAL(...))+1`) y límite `Text(4)` en `clientes.codigo`** | **Alta** | Confirmado en `.mdb` y `.vb` | Reemplazar por `SEQUENCE` PostgreSQL en transacciones `@Transactional` y ampliar longitud de códigos. |
| R5 | **Sin transacciones ACID en facturación e ingresos** (inserta en 4 tablas en bucle sin `BEGIN/COMMIT`) | **Alta** | Confirmado en `.vb` | Envolver creación/anulación de facturas e ingresos en transacciones ACID Spring/PostgreSQL. |
| R6 | **Enteros 32-bit (`Long`) y `Double` para dinero/inventario** | **Media-Alta** | Confirmado en `.mdb` | Migrar a `NUMERIC(14,2)` para moneda y `NUMERIC(14,3)` para inventario. |
| R7 | **Insensibilidad a mayúsculas/espacios en Access vs. sensibilidad en PostgreSQL** (`UNID` vs `Unid ` vs `unid`; `'entrada'` vs `'ENTRADA'`) | **Media** | Confirmado en `.mdb` y `.vb` | Normalizar (`TRIM`, `UPPER`) en ETL y aplicar `CHECK`/catálogos en PostgreSQL. |
| R8 | **Facturas anuladas no revierten inventario ni abonos** | **Media-Alta** | Confirmado en `.vb` | Definir con negocio si la anulación en la nueva app debe generar movimiento compensatorio de inventario y bloquear nuevos abonos. |

### 7.2 Preguntas abiertas para el usuario / negocio (**No verificable**)

1. **Origen de `jafeth.mdb`:** ¿El archivo entregado (`165` filas totales, 8 facturas de junio-julio 2017 y 5 clientes huérfanos) es una **muestra recortada de pruebas** o corresponde a la base productiva? Si existe una base productiva más grande, ¿cuántos registros y años de histórico tiene?
2. **Resolución de registros huérfanos:** Para las facturas con clientes inexistentes (`1066, 1094, 1108, 1109`), los 30 productos con proveedores inexistentes y el movimiento `SDA1000`, ¿se migrarán contra la base productiva completa o debemos crear registros históricos de contingencia (p. ej. "Cliente Histórico #1066" usando el nombre preservado en `Abonos.cliente`)?
3. **IVA y precios:** Varias consultas antiguas en Access (`con_termino`, `con_vendedor`, `con_venprod`, `~TMPCLP3851`) calculan IVA del **16%**, mientras que `frm_facturacion.vb` y `con_repfactura` **no aplican IVA**. ¿El negocio factura sin IVA o requiere parametrización de IVA vigente (ej. 19% en Colombia)?
4. **Módulos inactivos (`Vendedores` y `ciudades`):** ¿Se requieren en la nueva aplicación web o quedaron obsoletos definitivamente?
5. **Control de inventario y medidas:** En el legado `frm_facturacion.vb` no convierte `"Unid"` (inserta `0` en `movimientos.cant_prod`) y tiene comentada la validación de existencias (`L2527`). ¿La nueva aplicación debe reactivar el kardex real con conversión de unidades y validación de stock, o mantenerlo informativo?
6. **Zona horaria oficial y moneda:** Confirmar si la operación es exclusivamente en **COP (pesos colombianos, sin centavos o con 2 decimales)** y zona horaria **`America/Bogota` (`UTC-5`)**.
