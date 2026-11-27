# Análisis de Consultas Guardadas (`QueryDefs`) y SQL Embebido en VB.NET

> **Fase:** Fase 1 — Análisis del sistema original (solo lectura; sin scripts DDL/DML todavía)  
> **Especialista:** `database-specialist`  
> **Fuentes:** Copia de solo lectura de `legacy-vbnet/jafeth.mdb` (`DAO.DBEngine.36` + `ADOX.Catalog` + `Jet.OLEDB.4.0`) y los archivos fuente `legacy-vbnet/JafethSoft1.0/*.vb`.

---

## 1. Convenciones de nivel de evidencia

| Etiqueta | Significado |
|---|---|
| **Confirmado en `.mdb`** | SQL y metadatos extraídos directamente de `DAO.QueryDefs` y verificados ejecutando `SELECT COUNT(*)` sobre la copia de solo lectura de `jafeth.mdb`. |
| **Confirmado en SQL de `.vb`** | Sentencias SQL leídas directamente de los archivos `.vb` (decodificados correctamente en Windows-1252 / UTF-8). |
| **Inferido** | Interpretación funcional basada en la relación entre consultas, formularios y datos perfilados. |
| **No verificable** | Comportamiento que depende de reglas de negocio externas o de datos productivos no presentes en la muestra. |

---

## 2. Inventario completo de consultas guardadas en `jafeth.mdb` (**Confirmado en `.mdb`**)

Se encontraron exactamente **31 `QueryDefs`** en `jafeth.mdb` (todas `Type=0 / Select`): **23** clasificadas por `ADOX` como `Views` y **8** como `Procedures` (parametrizadas o con referencias rotas). Ninguna es de acción (`INSERT`/`UPDATE`/`DELETE`/`DDL`).

### 2.1 Resumen y estado de uso de las 31 `QueryDefs`

| # | Nombre `QueryDef` | ADOX | Estado ejecución `.mdb` | Filas actuales | Tablas / Vistas referenciadas | Usada en `.vb` | Usada por otra `QueryDef` | Clasificación |
|---:|---|---|---|---:|---|---|---|---|
| 1 | `con_abonos` | View | OK | 8 | `Abonos` | `frm_abonos.vb` | `con_maestroFact`, `con_repfactura` | **Activa** |
| 2 | `con_adia` | View | OK | 10 | `fact_maestro`, `Abonos` | `frm_diario.vb` | — | **Activa** |
| 3 | `con_consecutivo` | View | OK | 1 | `movimientos` | `frm_ingresos.vb` | — | **Activa (con bug `mid(...,4,2)`)** |
| 4 | `con_deben` | View | OK | 0 | `con_saldos` | `frm_saldos.vb` | — | **Activa** |
| 5 | `con_detabonos` | View | OK | 10 | `Abonos` | `frm_abonos.vb` | — | **Activa** |
| 6 | `con_existencia` | View | OK | 0 | `Productos`, `movimientos` | `frm_facturacion.vb` | — | **Activa** |
| 7 | `con_griding` | View | OK | 2 | `grid_ingresos`, `Productos` | `frm_ingresos.vb` | — | **Activa** |
| 8 | `con_maestroFact` | View | OK | 8 | `fact_maestro`, `con_abonos` | `frm_facturacion.vb` | — | **Activa** |
| 9 | `con_movi` | View | OK | 1 | `movimientos`, `tbl_usuarios` | `frm_ingresos.vb` | — | **Activa** |
| 10 | `con_repfactura` | View | OK | 4 *(pierde 5/8 fact.)* | `fact_maestro`, `clientes`, `fact_detalle`, `Productos`, `con_abonos` | `frm_rpt_factura.vb`, `frm_rpt_fact_cont.vb` | — | **Activa (reportes)** |
| 11 | `con_saldos` | View | OK | 8 | `con_clientes` | `frm_ventascliente.vb` | `con_deben` | **Activa** |
| 12 | `con_clientes` | View | OK | 8 | `fact_maestro`, `Abonos` | *(indirecta)* | `con_saldos`, `pru` | **Activa (dependencia)** |
| 13 | `con_anuladas` | View | OK | 0 | `fact_maestro`, `clientes`, `total_factura` | Ninguno | — | **Sin uso en `.vb`** |
| 14 | `con_diario` | View | OK | 3 *(pierde 5/8 fact.)* | `clientes`, `fact_maestro`, `fact_detalle` | Ninguno | — | **Sin uso en `.vb`** |
| 15 | `con_sumasali` | View | OK | 0 | `Productos`, `movimientos` | Ninguno | — | **Sin uso en `.vb`** |
| 16 | `con_sumentr` | View | OK | 0 | `Productos`, `movimientos` | Ninguno | — | **Sin uso en `.vb`** |
| 17 | `con_termino` | View | OK | 3 | `clientes`, `fact_maestro`, `fact_detalle` | Ninguno | — | **Sin uso / IVA 16% obsoleto** |
| 18 | `con_ultimo` | View | OK | 1 | `Productos` | Ninguno | — | **Sin uso en `.vb`** |
| 19 | `con_venprod` | View | OK | 7 | `con_vprod` | Ninguno | — | **Sin uso / IVA 16% obsoleto** |
| 20 | `con_vprod` | View | OK | 7 | `Productos`, `fact_maestro`, `fact_detalle` | Ninguno | `con_venprod` | **Sin uso en `.vb`** |
| 21 | `cons_reg` | View | OK | 1 | `cajamenor` | Ninguno *(duplicada inline en `frm_cajamenor.vb`)* | — | **Sin uso en `.vb`** |
| 22 | `terminos` | View | OK | 1 | `fact_maestro` | Ninguno | — | **Sin uso en `.vb`** |
| 23 | `total_factura` | View | OK | 8 | `fact_detalle` | Ninguno | `con_anuladas` | **Sin uso en `.vb`** |
| 24 | `con_vend1` | Procedure | **ROTA** | — | `Vendedores`, `fact_maestro`, `fact_detalle` | Ninguno | `con_vendedor` | **Rota** (`fact_maestro.vendedor` no existe) |
| 25 | `con_vendedor` | Procedure | **ROTA** | — | `con_vend1` | Ninguno | — | **Rota** (depende de `con_vend1`; IVA 16%) |
| 26 | `detalle` | Procedure | **ROTA** | — | `fact_detalle`, `Productos` | Ninguno *(el `.vb` usa variable `detalle`)* | — | **Rota** (`Productos.unidad` no existe + param `aaaa`) |
| 27 | `pru` | Procedure | Parametrizada | — | `con_clientes` | Ninguno | — | **Prueba/obsoleta** (params `fec1`, `fec2`) |
| 28 | `suma` | Procedure | Parametrizada | — | `fact_detalle` | Ninguno *(duplicada inline en `frm_facturacion.vb`)* | — | **Sin uso** (param `aaaa`) |
| 29 | `~TMPCLP147531` | Procedure | **ROTA** | — | `con_cli2` *(no existe)*, `clientes` | Ninguno | — | **Residual Access (rota)** |
| 30 | `~TMPCLP3851` | Procedure | OK | 12 | `fact_detalle` | Ninguno | — | **Residual Access (IVA 16%)** |
| 31 | `~TMPCLP45821` | Procedure | **ROTA** | — | `fact_maestro`, `con_cli1` *(no existe)* | Ninguno | — | **Residual Access (rota)** |

> **Nota sobre reportes Crystal Reports (`.rpt`):** El escaneo binario de `rpt_factura.rpt`, `rpt_factura_cont.rpt` y `rpt_egreso.rpt` confirmó que los reportes reciben un `DataSet` en memoria (`ds_fact`) poblado desde VB.NET mediante `con_repfactura` y `cajamenor`, sin conexión directa independiente a `jafeth.mdb`.

---

### 2.2 SQL original exacto de todas las `QueryDefs` activas (12) (**Confirmado en `.mdb`**)

#### 1. `con_abonos` *(Actualizada: `2026-11-26` | Usada por `frm_abonos.vb`, `con_maestroFact`, `con_repfactura`)*
```sql
SELECT DISTINCTROW Abonos.Factura, Abonos.cliente, Abonos.totalf, Sum(Abonos.Monto) AS TotAbonos
FROM Abonos
GROUP BY Abonos.Factura, Abonos.cliente, Abonos.totalf;
```
- **Hallazgo:** Si existiera una inconsistencia en `Abonos.cliente` o `Abonos.totalf` entre dos pagos de la misma factura, el `GROUP BY` produciría **múltiples filas por factura**, duplicando líneas en `con_repfactura` y rompiendo `CommandBehavior.SingleRow` en `frm_abonos.vb`.

#### 2. `con_adia` *(Usada por `frm_diario.vb`)*
```sql
SELECT Abonos.Factura, Abonos.cliente, Abonos.Monto, Abonos.Fecha, fact_maestro.estado
FROM fact_maestro INNER JOIN Abonos ON fact_maestro.[numero] = Abonos.[Factura]
WHERE fact_maestro.estado="ACTIVA";
```
- **Hallazgo:** Usa comillas dobles `"ACTIVA"` (en PostgreSQL significan identificador de columna, no literal). Incluye el abono ficticio de `Monto = 0` en el cuadre diario.

#### 3. `con_clientes` *(Dependencia de `con_saldos` y `con_deben`)*
```sql
SELECT DISTINCTROW fact_maestro.numero, fact_maestro.fecha, First(Abonos.cliente) AS Cliente, Avg(Abonos.totalf) AS [Total Factura], Sum(Abonos.Monto) AS [Total Abonos]
FROM fact_maestro INNER JOIN Abonos ON fact_maestro.[numero] = Abonos.[Factura]
WHERE fact_maestro.estado ="ACTIVA"
GROUP BY fact_maestro.numero, fact_maestro.fecha;
```
- **Hallazgo:** Usa `First()` (no existe en PostgreSQL), `Avg(Abonos.totalf)` como truco para desduplicar el total repetido por abono, y comillas dobles `"ACTIVA"`. Además obtiene el cliente desde `Abonos.cliente` (texto denormalizado), ocultando el hecho de que 5/8 clientes no existen en `clientes`.

#### 4. `con_saldos` *(Usada por `frm_ventascliente.vb` y `con_deben`)*
```sql
SELECT con_clientes.numero, con_clientes.fecha, con_clientes.Cliente, con_clientes.[Total Factura], con_clientes.[Total Abonos], (con_clientes.[Total Factura])-(con_clientes.[Total Abonos]) AS Saldo
FROM con_clientes;
```

#### 5. `con_deben` *(Usada por `frm_saldos.vb`)*
```sql
SELECT *
FROM con_saldos
WHERE Saldo > 0;
```

#### 6. `con_detabonos` *(Usada por `frm_abonos.vb`)*
```sql
SELECT Abonos.Factura, Abonos.Fecha, Abonos.Monto
FROM Abonos;
```

#### 7. `con_consecutivo` *(Usada por `frm_ingresos.vb`)*
```sql
SELECT max(cod) AS valor
FROM [SELECT val(mid(consecutivo,4,2)) AS cod FROM movimientos WHERE tipo_mov='entrada']. AS [%$##@_Alias];
```
- **Hallazgos críticos:**
  1. Sintaxis propietaria Jet `[SELECT ...]. AS [%$##@_Alias]`.
  2. **`mid(consecutivo,4,2)` trunca a 2 dígitos**: al llegar a `EDA100` devuelve `10`, rompiendo el consecutivo de ingresos.
  3. Compara `tipo_mov='entrada'` en minúsculas mientras `con_sumentr` compara `'ENTRADA'` en mayúsculas (en PostgreSQL fallaría si los datos están en mayúsculas).

#### 8. `con_existencia` *(Usada por `frm_facturacion.vb`)*
```sql
SELECT DISTINCTROW movimientos.cod_prod, Productos.descripcion, Sum(movimientos.cant_prod) AS Total, sum((movimientos.cant_prod/1000)) AS Total_Kg_Decam
FROM Productos INNER JOIN movimientos ON Productos.codigo=movimientos.cod_prod
GROUP BY movimientos.cod_prod, Productos.descripcion;
```
- **Hallazgo:** Divide siempre por `1000` (`Total_Kg_Decam`) sin verificar si la unidad del producto es peso, longitud o unidades.

#### 9. `con_griding` *(Usada por `frm_ingresos.vb`)*
```sql
SELECT a.cod_prod, b.descripcion, a.cant_prod, a.med_prod, a.consecutivo
FROM grid_ingresos AS a, productos AS b
WHERE a.cod_prod=b.codigo;
```

#### 10. `con_maestroFact` *(Usada por `frm_facturacion.vb`)*
```sql
SELECT fact_maestro.numero, fact_maestro.cliente, fact_maestro.fecha, fact_maestro.formapago, fact_maestro.vencimiento, fact_maestro.observaciones, fact_maestro.estado, con_abonos.TotAbonos
FROM fact_maestro INNER JOIN con_abonos ON fact_maestro.[numero] = con_abonos.[Factura];
```
- **Hallazgo:** `INNER JOIN con_abonos` impide consultar cualquier factura que no tenga al menos una fila en `Abonos`. Debe convertirse a `LEFT JOIN` + `COALESCE(..., 0)` en PostgreSQL.

#### 11. `con_movi` *(Usada por `frm_ingresos.vb`)*
```sql
SELECT a.consecutivo, a.fecha_mov, b.fld_nom_usuario, a.fact_mov, a.guia_transp, a.cod_transp, a.val_fact
FROM movimientos AS a, tbl_usuarios AS b
WHERE a.cod_usuario=b.fld_cod_usuario;
```

#### 12. `con_repfactura` *(Actualizada: `2026-11-26` | Usada por `frm_rpt_factura.vb` y `frm_rpt_fact_cont.vb`)*
```sql
SELECT a.numero, a.fecha, a.vencimiento, a.cliente, b.nombre, b.direccion, b.ciudad, b.telefono, b.ccoid, a.formapago, a.observaciones, d.producto, e.descripcion, d.cantidad, d.medida, d.precio_unit, d.precio_tot, a.son, f.TotAbonos
FROM fact_maestro AS a, clientes AS b, fact_detalle AS d, productos AS e, con_abonos AS f
WHERE d.producto=e.codigo And a.cliente=b.codigo And f.Factura=a.numero And a.numero=d.numero;
```
- **Hallazgos críticos:**
  1. `frm_rpt_factura.vb:80` y `frm_rpt_fact_cont.vb:11` filtran con `WHERE a.numero = '...'`, aprovechando que Jet expone el alias interno `a` de la vista hacia afuera (**inválido en PostgreSQL**).
  2. Por usar `INNER JOIN` implícito con `clientes`, **5 de las 8 facturas en `jafeth.mdb` no pueden imprimirse** (`con_repfactura` solo devuelve 4 líneas correspondientes a las 3 facturas con cliente `'1000'`).

---

### 2.3 SQL original exacto de las `QueryDefs` sin uso en `.vb`, rotas o residuales (19) (**Confirmado en `.mdb`**)

| Nombre | SQL original exacto | Diagnóstico |
|---|---|---|
| `con_anuladas` | `SELECT a.numero, a.fecha, b.nombre, c.total, a.estado FROM fact_maestro AS a, clientes AS b, total_factura AS c WHERE a.cliente=b.codigo And a.numero=c.numero And a.estado='ANULADA';` | Válida en Jet, sin uso en `.vb`. |
| `con_diario` | `SELECT DISTINCTROW fact_maestro.fecha, fact_maestro.numero, clientes.nombre, fact_maestro.formapago, Sum(fact_detalle.precio_tot) AS total, fact_maestro.estado FROM (clientes INNER JOIN fact_maestro ON clientes.[codigo] = fact_maestro.[cliente]) INNER JOIN fact_detalle ON fact_maestro.[numero] = fact_detalle.[numero] GROUP BY fact_maestro.fecha, fact_maestro.numero, clientes.nombre, fact_maestro.formapago, fact_maestro.estado;` | Válida en Jet, reemplazada por `con_adia` en `frm_diario.vb`. |
| `con_sumasali` | `SELECT DISTINCTROW movimientos.cod_prod, Productos.descripcion, Sum(movimientos.cant_prod) AS suma FROM Productos INNER JOIN movimientos ON Productos.codigo=movimientos.cod_prod WHERE movimientos.tipo_mov='SALIDA' GROUP BY movimientos.cod_prod, Productos.descripcion;` | Sin uso en `.vb`. |
| `con_sumentr` | `SELECT DISTINCTROW movimientos.cod_prod, Productos.descripcion, Sum(movimientos.cant_prod) AS suma FROM Productos INNER JOIN movimientos ON Productos.codigo=movimientos.cod_prod WHERE movimientos.tipo_mov='ENTRADA' GROUP BY movimientos.cod_prod, Productos.descripcion;` | Sin uso en `.vb`. |
| `con_termino` | `SELECT DISTINCTROW fact_maestro.numero, fact_maestro.fecha, fact_maestro.formapago, clientes.nombre, Sum(fact_detalle.precio_tot) AS subtotal, Sum(fact_detalle.precio_tot)*0.16 AS iva, (Sum(fact_detalle.precio_tot)+(Sum(fact_detalle.precio_tot)*0.16)) AS total FROM (clientes INNER JOIN fact_maestro ON clientes.codigo=fact_maestro.cliente) INNER JOIN fact_detalle ON fact_maestro.numero=fact_detalle.numero GROUP BY fact_maestro.numero, fact_maestro.fecha, fact_maestro.formapago, clientes.nombre;` | Sin uso; aplica IVA 16% fijo obsoleto. |
| `con_ultimo` | `SELECT max(val(codigo)) AS ultimo FROM productos;` | Sin uso en `.vb`. |
| `con_vprod` | `SELECT DISTINCTROW fact_detalle.producto, Productos.descripcion, Sum(fact_detalle.cantidad) AS cantidad, Sum(fact_detalle.precio_tot) AS subtotal, fact_maestro.estado FROM Productos INNER JOIN (fact_maestro INNER JOIN fact_detalle ON fact_maestro.numero=fact_detalle.numero) ON Productos.codigo=fact_detalle.producto GROUP BY fact_detalle.producto, Productos.descripcion, fact_maestro.estado;` | Sin uso directo (solo usada por `con_venprod`). |
| `con_venprod` | `SELECT producto, descripcion, cantidad, subtotal, subtotal*0.16 AS iva, (subtotal*0.16)+(subtotal) AS total FROM con_vprod WHERE estado='activa' ORDER BY descripcion;` | Sin uso; filtra `'activa'` en minúsculas y aplica IVA 16%. |
| `cons_reg` | `SELECT max(ultima) AS numreg FROM [SELECT val(numero) AS ultima FROM cajamenor]. AS [%$##@_Alias];` | Sin uso; lógica copiada inline en `frm_cajamenor.vb:12`. |
| `terminos` | `SELECT formapago FROM fact_maestro GROUP BY formapago ORDER BY formapago DESC;` | Sin uso en `.vb`. |
| `total_factura` | `SELECT numero, sum(precio_tot) AS total FROM fact_detalle GROUP BY numero;` | Solo usada por `con_anuladas`. |
| `con_vend1` | `SELECT DISTINCTROW fact_maestro.numero, fact_maestro.fecha, Vendedores.nombre, fact_maestro.estado, Sum(fact_detalle.precio_tot) AS subtotal FROM (Vendedores INNER JOIN fact_maestro ON Vendedores.codigo=fact_maestro.vendedor) INNER JOIN fact_detalle ON fact_maestro.numero=fact_detalle.numero GROUP BY fact_maestro.numero, fact_maestro.fecha, Vendedores.nombre, fact_maestro.estado;` | **ROTA:** `fact_maestro.vendedor` ya no existe; Jet la trata como parámetro. |
| `con_vendedor` | `SELECT numero, fecha, nombre, subtotal, (subtotal*0.16) AS iva, (subtotal+(subtotal*0.16)) AS total FROM con_vend1 WHERE estado='ACTIVA';` | **ROTA:** hereda error de `con_vend1`; IVA 16%. |
| `detalle` | `SELECT a.producto, b.descripcion, b.unidad, a.cantidad, a.precio_unit, a.precio_tot FROM fact_detalle AS a, productos AS b WHERE a.producto=b.codigo And a.numero=aaaa;` | **ROTA:** `Productos.unidad` no existe (ahora es `medida`) + parámetro `aaaa`. |
| `pru` | `SELECT * FROM con_clientes WHERE fecha>=fec1 And fecha<=fec2;` | Consulta de prueba parametrizada (`fec1`, `fec2`), sin uso. |
| `suma` | `SELECT sum(precio_tot) AS suma FROM [SELECT precio_tot FROM fact_detalle WHERE numero=aaaa]. AS [%$##@_Alias];` | Sin uso; reemplazada inline en `frm_facturacion.vb:1152`. |
| `~TMPCLP3851` | `SELECT numero AS factura, precio_tot AS subtotal, precio_tot*0.16 AS iva, precio_tot+(precio_tot*0.16) AS TOTAL FROM fact_detalle;` | Residual del diseñador de Access (no migrar). |
| `~TMPCLP45821` | `SELECT DISTINCTROW fact_maestro.numero, fact_maestro.fecha, fact_maestro.cliente, Sum(con_cli1.subtotal) AS SumaDesubtotal, Sum(con_cli1.iva) AS SumaDeiva, Sum(con_cli1.TOTAL) AS SumaDeTOTAL FROM fact_maestro INNER JOIN con_cli1 ON fact_maestro.numero=con_cli1.factura WHERE fact_maestro.estado='ACTIVA' GROUP BY fact_maestro.numero, fact_maestro.fecha, fact_maestro.cliente;` | **ROTA / Residual:** referencia `con_cli1` inexistente (no migrar). |
| `~TMPCLP147531` | `SELECT a.numero, a.fecha, b.nombre, a.SumaDesubtotal, a.SumaDeiva, a.SumaDetotal FROM con_cli2 AS a, clientes AS b WHERE a.cliente=b.codigo ORDER BY b.nombre;` | **ROTA / Residual:** referencia `con_cli2` inexistente (no migrar). |

---

## 3. Catálogo consolidado de SQL embebido en VB.NET (**Confirmado en SQL de `.vb`**)

> **Hallazgo global de seguridad:** **El 100% de las consultas SQL en VB.NET (48 sentencias activas) construye el SQL por concatenación directa de controles UI sin parámetros `OleDbParameter`**, presentando vulnerabilidad sistémica de **SQL Injection** (incluida inyección en identificadores de tabla/columna en `frm_consultas.vb`). Además, **ninguna operación multi-tabla usa `OleDbTransaction`**.

### 3.1 Inventario completo por formulario y cruce contra el esquema real

| Archivo `.vb` | Línea(s) | Operación | Sentencia SQL (resumida / patrón exacto) | Objetos `.mdb` | Hallazgos y cruce contra esquema real |
|---|---:|---|---|---|---|
| `frm_controlacceso.vb` | 206 | `SELECT` | `select * from tbl_usuarios where fld_cod_usuario='<txt>'` | `tbl_usuarios` | SQLi; compara contraseña con `encrip()` (+127) en memoria del cliente. |
| `frm_usuario.vb` | 417-418 | `SELECT` | `select fld_codigo_perfil as codigo, fld_nom_perfil as nombre from tbl_perfiles` | `tbl_perfiles` | OK contra esquema. |
| `frm_usuario.vb` | 476-480 | `INSERT` | `insert into tbl_usuarios(fld_cod_usuario,fld_nom_usuario,fld_contraseña_usuario,fld_cod_perfil_usuario)values(...)` | `tbl_usuarios` | Único `INSERT` con lista explícita de columnas. SQLi; guarda `encrip()`. |
| `frm_usuario.vb` | 491-494 | `UPDATE` | `update tbl_usuarios set fld_nom_usuario=..., fld_contraseña_usuario=..., fld_cod_perfil_usuario='...'where fld_cod_usuario='...'` | `tbl_usuarios` | **Bug de sintaxis frágil:** falta espacio antes de `where`. SQLi. |
| `frm_usuario.vb` | 544 | `DELETE` | `delete from tbl_usuarios where fld_cod_usuario='...'` | `tbl_usuarios` | Borrado físico; no verifica referencias en `movimientos`. |
| `frm_usuario.vb` | 566 | `SELECT` | `select * from tbl_usuarios where fld_cod_usuario='...'` | `tbl_usuarios` | Carga contraseña ofuscada directo al TextBox (`L571`). |
| `frm_clientes.vb` | 542 | `SELECT` | `select * from clientes order by nombre` | `clientes` | OK. |
| `frm_clientes.vb` | 553 | `SELECT` | `SELECT max(ultima) AS numcli FROM (select val(codigo) as ultima from clientes)` | `clientes` | Consecutivo desde `1000`; `ExecuteScalar()` llamado **3 veces** (`L554,555,558`); race condition; desborde en `10000` (`Text(4)`). |
| `frm_clientes.vb` | 601-608 | `INSERT` | `insert into clientes values(codigo, nombre, telefono, direccion, ciudad, ccoid, email)` | `clientes` | `INSERT` posicional coincide con orden de columnas en `.mdb`. SQLi. |
| `frm_clientes.vb` | 613-619 | `UPDATE` | `update clientes set nombre=..., direccion=..., ciudad=..., telefono=..., ccoid=..., email=... where codigo='...'` | `clientes` | OK contra esquema; SQLi. |
| `frm_clientes.vb` | 646 | `DELETE` | `delete from clientes where codigo='...'` | `clientes` | **Causa raíz probable de huérfanos:** permite borrar clientes con facturas porque `clientesfact_maestro` tiene `DontEnforce`! |
| `frm_clientes.vb` | 743 | `SELECT` | `select * from clientes where codigo='...'` | `clientes` | OK; SQLi. |
| `frm_productos.vb` | 488 | `SELECT` | `select * from productos order by descripcion` | `Productos` | Case-insensitive en Access (`productos` vs `Productos`). |
| `frm_productos.vb` | 499 | `SELECT` | `select * from proveedores` | `proveedores` | OK. |
| `frm_productos.vb` | 545-550 | `INSERT` | `insert into productos values(codigo, descripcion, medida, precio, proveedor)` | `Productos` | `INSERT` posicional; `precio` (`Currency`) enviado entre comillas simples `'...'`. |
| `frm_productos.vb` | 555-559 | `UPDATE` | `update productos set descripcion=..., medida=..., precio='...', proveedor='...' where codigo='...'` | `Productos` | `precio` enviado como texto; SQLi. |
| `frm_productos.vb` | 585 | `DELETE` | `delete from productos where codigo='...'` | `Productos` | Borrado físico sin FK desde `fact_detalle`/`movimientos` (permite crear huérfanos). |
| `frm_productos.vb` | 683 | `SELECT` | `select * from productos where codigo='...'` | `Productos` | OK; SQLi. |
| `frm_proveedores.vb` | 129 | `SELECT` | `select * from proveedores order by nombre` | `proveedores` | OK. |
| `frm_proveedores.vb` | 171-178 | `INSERT` | `insert into proveedores values(codigo, nombre, telefono, direccion, ciudad, idonit, email)` | `proveedores` | `INSERT` posicional coincide con `.mdb`. SQLi. |
| `frm_proveedores.vb` | 183-189 | `UPDATE` | `update proveedores set nombre=..., direccion=..., ciudad=..., telefono=..., idonit=..., email=... where codigo='...'` | `proveedores` | OK; SQLi. |
| `frm_proveedores.vb` | 219 | `DELETE` | `delete from proveedores where codigo='...'` | `proveedores` | **Causa raíz probable de los 30 productos huérfanos:** permite eliminar proveedores usados por `Productos`. |
| `frm_proveedores.vb` | 329 | `SELECT` | `select * from proveedores where codigo='...'` | `proveedores` | OK; SQLi. |
| `frm_consultas.vb` | 199, 201 | `SELECT` | `select <campocod> as codigo, <campotxt> as nombre from <nombretabla> where <campocod>='...'` / `like '%...%'` | `Productos`, `clientes`, `transportadoras`, `proveedores` | SQL dinámico en nombres de tabla/columnas; usa `%` (comodín ANSI-92 de OleDb, no `*`). En PostgreSQL requiere `ILIKE` y lista blanca fija de entidades. |
| `frm_facturacion.vb` | 1138 | `SELECT` | `SELECT max(ultima) AS numfac FROM (select val(numero) as ultima from fact_maestro)` | `fact_maestro` | Consecutivo desde `1000`; ejecuta `ExecuteScalar()` 3 veces; race condition. |
| `frm_facturacion.vb` | 1152 | `SELECT` | `SELECT sum(precio_tot) AS suma FROM (SELECT precio_tot FROM fact_detalle WHERE numero='...')` | `fact_detalle` | Subconsulta innecesaria + `ExecuteScalar()` ejecutado 2 veces. |
| `frm_facturacion.vb` | 1249 | `SELECT` | `SELECT a.producto, b.descripcion, a.cantidad, a.medida, a.precio_unit, a.precio_tot FROM fact_detalle AS a, productos AS b WHERE a.producto=b.codigo And a.numero='...'` | `fact_detalle`, `Productos` | JOIN implícito válido; usa `a.medida` (corregido vs `detalle` rota). |
| `frm_facturacion.vb` | 1268, 2554 | `SELECT` | `select * from clientes where codigo='...'` / `where ccoid='...'` | `clientes` | `ccoid` no tiene índice en `.mdb`. |
| `frm_facturacion.vb` | 1818, 1826 | `SELECT` | `SELECT Total from con_existencia where cod_prod='...'` / `SELECT Total_Kg_Decam ...` | `con_existencia` | Ejecuta 6 llamadas `ExecuteScalar()` (3+3) para leer 2 columnas de la misma fila. |
| `frm_facturacion.vb` | 1970 | `SELECT` | `select * FROM con_maestroFact where numero='...'` | `con_maestroFact` | Falla en encontrar facturas sin filas en `Abonos` por `INNER JOIN`. |
| `frm_facturacion.vb` | 2079-2091 | `INSERT` | `insert into fact_maestro values(num, fecha, venc, cli, fpago, obs, estado, son, abono)` | `fact_maestro` | Posicional; fechas (`Now`, `txt_vencim`) y `abono` (`Long`) enviados como texto `'...'`; sin transacción. |
| `frm_facturacion.vb` | 2096-2101 | `INSERT` | `insert into Abonos values(num, nomcli, total, abono, Now)` | `Abonos` | Inserta fila obligatoria aunque `abono = 0`; guarda nombre texto del cliente; números y fecha como `'...'`. |
| `frm_facturacion.vb` | 2109-2115 | `INSERT` | `insert into fact_detalle values(num, prod, cant, med, punit, ptot)` | `fact_detalle` | En bucle sin transacción; 3 columnas `Long` enviadas como `'...'`. |
| `frm_facturacion.vb` | 2118-2175 | `INSERT` | `insert into movimientos values('SDA'+num, prod, cantid, fec2, usr, num, total, movi, lbl_fecha, '003')` | `movimientos` | **3 bugs graves:** (a) `"Unid"` no está en los `If` → inserta `cantid=0`; (b) inserta `lbl_fecha` en `guia_transp`; (c) quema `cod_transp='003'`. |
| `frm_facturacion.vb` | 2188 | `UPDATE` | `update fact_maestro set estado= 'ANULADA' WHERE numero = '...'` | `fact_maestro` | No revierte `movimientos` ni bloquea/marca `Abonos` asociados. |
| `frm_facturacion.vb` | 2295 | `SELECT` | `select * from productos where codigo='...'` | `Productos` | OK; SQLi. |
| `frm_abonos.vb` | 10 | `SELECT` | `SELECT * FROM con_detabonos WHERE Factura='...'` | `con_detabonos` | OK; sin `ORDER BY Fecha`. |
| `frm_abonos.vb` | 68 | `SELECT` | `Select * From con_abonos Where Factura='...'` | `con_abonos` | `SingleRow`; vulnerable a múltiples filas si difiere `cliente` o `totalf`. |
| `frm_abonos.vb` | 136-141 | `INSERT` | `insert into Abonos values(fact, cli, txt_total, txt_paga, Now)` | `Abonos` | **Bug de tipo:** `txt_total` fue formateado con `Format(..., "C")` (`$75.000`) en `L85` y se inserta en columna `Long`; no actualiza `fact_maestro.abono`. |
| `frm_cajamenor.vb` | 12 | `SELECT` | `SELECT max(ultima) AS numreg FROM (select val(numero) as ultima from cajamenor)` | `cajamenor` | Consecutivo desde `1`; 3 llamadas `ExecuteScalar()`; race condition. |
| `frm_cajamenor.vb` | 590-597 | `INSERT` | `insert into cajamenor values(num, pagadoa, valor, concepto, Now, letras, estado)` | `cajamenor` | Posicional; `valor` (`Long`) y `Now` (`Date/Time`) enviados como texto `'...'`. |
| `frm_cajamenor.vb` | 641 | `SELECT` | `select * from cajamenor where numero='...'` | `cajamenor` | OK; SQLi. |
| `frm_cajamenor.vb` | 705 | `UPDATE` | `update cajamenor set estado= 'ANULADO' WHERE numero = '...'` | `cajamenor` | OK; SQLi. |
| `frm_diario.vb` | 10 | `SELECT` | `SELECT Factura, fecha, cliente,monto from con_adia WHERE fecha >= datevalue('<dtp1+5h>') and fecha <= datevalue('<dtp2+1d>')` | `con_adia` | `DateValue()` + locale Windows + truco `AddHours(5)` / `AddDays(1)`. |
| `frm_diario.vb` | 29 | `SELECT` | `SELECT numero, fecha, nombre, valor from cajamenor WHERE fecha >= datevalue('<dtp1+5h>') and fecha <= datevalue('<dtp2+1d>') and estado =('ACTIVO')` | `cajamenor` | Igual riesgo de rango de fechas y `DateValue()`. |
| `frm_saldos.vb` | 12, 48 | `SELECT` | `select * from con_deben [where fecha >= datevalue(...) and fecha <= datevalue(...)]` | `con_deben` | `DateValue()` dependiente de locale. |
| `frm_ventascliente.vb` | 437 | `SELECT` | `select * from clientes order by nombre` | `clientes` | OK. |
| `frm_ventascliente.vb` | 541, 543 | `SELECT` | `select * from con_saldos where fecha >= datevalue(...) and fecha <= datevalue(...) [and Cliente='<cmb.Text>']` | `con_saldos` | Filtra por **nombre de cliente** (`Cliente='...'`), no por `codigo`! |
| `frm_ingresos.vb` | 12 | `SELECT` | `SELECT * from con_consecutivo` | `con_consecutivo` | Hereda bug `mid(...,4,2)` que rompe en `EDA100`; 3 llamadas `ExecuteScalar()`. |
| `frm_ingresos.vb` | 27 | `SELECT` | `select * from transportadoras` | `transportadoras` | OK. |
| `frm_ingresos.vb` | 63 | `SELECT` | `SELECT * from con_griding WHERE consecutivo='EDA<num>'` | `con_griding` | OK. |
| `frm_ingresos.vb` | 172 | `SELECT` | `select * from productos where codigo='...'` | `Productos` | OK. |
| `frm_ingresos.vb` | 250 | `SELECT` | `select * from con_movi where consecutivo='EDA<num>'` | `con_movi` | `SingleRow`: si un ingreso tiene múltiples productos, lee la cabecera de la primera fila. |
| `frm_ingresos.vb` | 311-365 | `INSERT` | `insert into movimientos values(...)` + `insert into grid_ingresos values(...)` | `movimientos`, `grid_ingresos` | En bucle sin transacción; `If` solo reconoce `"Unid"` (case-sensitive en VB.NET), no `"UNID"` ni `"UND"` → inserta `cantid=0` para productos con `medida='UNID'`! |
| `frm_rpt_factura.vb` / `frm_rpt_fact_cont.vb` | 79-81 / 10-12 | `SELECT` | `select * from con_repfactura where a.numero = '<numfactura>'` | `con_repfactura` | **Incompatible con PostgreSQL:** usa alias interno `a.numero` de la vista; llama innecesariamente a `ExecuteNonQuery()` antes de `Fill()`. |
| `frm_rpt_egreso.vb` | 9-11 | `SELECT` | `select * from cajamenor where numero = '<numfactura>'` | `cajamenor` | Llama innecesariamente a `ExecuteNonQuery()` antes de `Fill()`. |

### 3.2 Cruce de inconsistencias entre esquema `.mdb` y código `.vb`

1. **Tablas completamente sin uso en `.vb` activo:** `ciudades` (0 referencias en `.vb` y QueryDefs) y `Vendedores` (solo en código comentado de `frm_facturacion.vb:1843` y la consulta rota `con_vend1`).
2. **Columnas eliminadas del esquema que dejaron QueryDefs rotas:** `fact_maestro.vendedor` (`con_vend1`, `con_vendedor`), `Productos.unidad` (`detalle`).
3. **Bug crítico de conversión de unidades en inventario (`frm_facturacion.vb` vs `frm_ingresos.vb` vs `Productos.medida`):**
   - `Productos.medida` tiene `'UNID'` (96), `'UND'` (5) y `'Unid '` (1).
   - `frm_facturacion.vb:2147,2162` evalúa `"Und"` y `"UND"`, pero **no `"Unid"` ni `"UNID"`** → cuando `fact_detalle.medida` vale `'Unid'` (12/12 filas), `cantid` queda en `0`.
   - `frm_ingresos.vb:344` evalúa únicamente `"Unid"`, pero **no `"UNID"`, `"UND"` ni `"unid"`** → para el 99% de los productos (`UNID`/`UND`), `cantid` queda en `0`!

---

## 4. Incompatibilidades Access SQL → PostgreSQL y estrategia de reescritura

| # | Patrón Access / VB.NET detectado | Ubicación verificada | Comportamiento en PostgreSQL | Estrategia de reescritura parametrizada |
|---|---|---|---|---|
| 1 | `DISTINCTROW` | `con_abonos`, `con_clientes`, `con_diario`, `con_existencia`, `con_sumasali`, `con_sumentr`, `con_termino`, `con_vprod` | **Error de sintaxis** (`DISTINCTROW` no existe). | Eliminar `DISTINCTROW` (redundante cuando existe `GROUP BY`); usar `DISTINCT` solo si realmente aplica. |
| 2 | `First(Abonos.cliente)` y `Avg(Abonos.totalf)` | `con_clientes` | `First()` **no existe** en PostgreSQL. | Eliminar dependencia de datos repetidos en `Abonos`; unir `facturas` con `clientes` por FK y calcular total desde `factura_detalles` (o `facturas.total`) y `COALESCE(SUM(abonos.monto), 0)`. |
| 3 | Subconsulta entre corchetes `[SELECT ...]. AS [%$##@_Alias]` | `con_consecutivo`, `cons_reg`, `suma` | **Error de sintaxis** exclusivo de Jet. | Usar subconsulta estándar `FROM (SELECT ...) AS sub` o eliminar la subconsulta completamente (`SELECT MAX(...)`). |
| 4 | `Val(texto)` y `Mid(texto, 4, 2)` | `con_consecutivo`, `cons_reg`, `con_ultimo`, `frm_facturacion.vb`, `frm_cajamenor.vb`, `frm_clientes.vb` | `Val()` y `Mid()` **no existen**; además `Mid(...,4,2)` trunca en 100. | Reemplazar cálculo de consecutivos por **secuencias PostgreSQL** (`nextval(...)` / `IDENTITY`). Cuando se requiera extracción textual en consultas: `SUBSTRING(col FROM 4)::INTEGER` o `NULLIF(REGEXP_REPLACE(...), '')::BIGINT`. |
| 5 | `DateValue('<dtp.Value.AddHours(5)>')` y `Now` concatenado como texto | `frm_diario.vb`, `frm_saldos.vb`, `frm_ventascliente.vb`, `INSERT` en 4 forms | `DateValue()` **no existe**; cadenas locale `dd/MM/yyyy` vs `MM/dd/yyyy` fallan o invierten día/mes. | Usar parámetros tipados JDBC (`LocalDate` / `OffsetDateTime`) con rango semiabierto exacto: `WHERE fecha >= :desde AND fecha < :hastaExclusivo`. Para `INSERT`: `CURRENT_TIMESTAMP` o parámetro `OffsetDateTime`. |
| 6 | Comillas dobles para literales de texto: `WHERE estado="ACTIVA"` | `con_adia`, `con_clientes` | En PostgreSQL `"ACTIVA"` busca una **columna** llamada `ACTIVA`. | Usar siempre comillas simples `'ACTIVA'`. |
| 7 | Corchetes en identificadores con espacios: `con_clientes.[Total Factura]` | `con_clientes`, `con_saldos`, `con_adia`, `con_diario`, `con_maestroFact` | En PostgreSQL `[...]` **no delimita identificadores**. | Usar identificadores `snake_case` sin espacios (`total_factura`, `total_abonos`, `saldo`). |
| 8 | Exposición externa de alias interno de vista: `SELECT * FROM con_repfactura WHERE a.numero = ...` | `frm_rpt_factura.vb:80`, `frm_rpt_fact_cont.vb:11` | **Error:** `missing FROM-clause entry for table "a"`. | Filtrar por la columna expuesta de la vista/consulta (`WHERE numero = :numero`) en repositorio Spring Data / JPA. |
| 9 | Sensibilidad a mayúsculas/minúsculas y nombres de tabla (`productos` vs `Productos`, `'entrada'` vs `'ENTRADA'`, `'activa'` vs `'ACTIVA'`, `'UNID'` vs `'Unid '`) | `con_consecutivo`, `con_venprod`, `frm_productos.vb`, `frm_consultas.vb`, `Productos.medida` | PostgreSQL pliega identificadores sin comillas a minúsculas y compara literales **case-sensitive** con `=` y `LIKE`. | Definir todos los objetos en minúsculas `snake_case`; normalizar estados y medidas a mayúsculas sin espacios (`TRIM`, `UPPER`) con `CHECK`; usar `ILIKE` (o índice `LOWER(...)`) en búsquedas de texto de `frm_consultas`. |
| 10 | `INSERT INTO tabla VALUES('num', 'fecha', '$75.000', ...)` posicional con todo entre comillas | `frm_facturacion`, `frm_abonos`, `frm_cajamenor`, `frm_ingresos`, `frm_productos`, `frm_clientes`, `frm_proveedores` | PostgreSQL **rechaza** símbolos de moneda (`$`) o formatos locales en columnas `NUMERIC`/`INTEGER`/`TIMESTAMP` y falla si cambia el orden físico de columnas. | Usar siempre `INSERT INTO tabla (col1, col2, ...) VALUES (:p1, :p2, ...)` vía JPA/Spring JDBC con `BigDecimal`, `Integer`, `LocalDate`, `OffsetDateTime`. |
| 11 | `INNER JOIN` obligatorio con `con_abonos` y `clientes` | `con_maestroFact`, `con_repfactura`, `con_clientes` | Oculta facturas sin abonos o con cliente faltante (ya oculta 5/8 facturas hoy). | Usar `LEFT JOIN` hacia `abonos` agrupados con `COALESCE(SUM(monto), 0)` y garantizar integridad referencial de `cliente_id` en PostgreSQL. |
| 12 | `IIf(cond, a, b)` y `Format(val, "C")` | Consultas/reportes Access y UI VB.NET | `IIf()` no existe en PostgreSQL; `Format()` en PG tiene otra semántica (`format()` estilo printf). | Usar `CASE WHEN cond THEN a ELSE b END` en SQL; delegar el formateo de moneda/fechas a la capa de presentación (React / JasperReports). |

### 4.1 Ejemplo de reescritura parametrizada para las consultas clave (referencia para Fase 2)

```sql
-- Equivalente PostgreSQL parametrizado de con_saldos / con_deben (frm_ventascliente / frm_saldos)
SELECT
    f.numero,
    f.fecha,
    c.codigo AS cliente_codigo,
    c.nombre AS cliente_nombre,
    COALESCE(d.total_factura, 0) AS total_factura,
    COALESCE(a.total_abonos, 0) AS total_abonos,
    COALESCE(d.total_factura, 0) - COALESCE(a.total_abonos, 0) AS saldo
FROM facturas f
JOIN clientes c ON c.id = f.cliente_id
LEFT JOIN (
    SELECT factura_id, SUM(precio_tot) AS total_factura
    FROM factura_detalles
    GROUP BY factura_id
) d ON d.factura_id = f.id
LEFT JOIN (
    SELECT factura_id, SUM(monto) AS total_abonos
    FROM abonos
    GROUP BY factura_id
) a ON a.factura_id = f.id
WHERE f.estado = 'ACTIVA'
  AND (:fechaDesde IS NULL OR f.fecha >= :fechaDesde)
  AND (:fechaHastaExcl IS NULL OR f.fecha < :fechaHastaExcl)
  AND (:clienteId IS NULL OR f.cliente_id = :clienteId)
  AND (:soloConSaldo = FALSE OR (COALESCE(d.total_factura, 0) - COALESCE(a.total_abonos, 0)) > 0)
ORDER BY f.fecha DESC, f.numero DESC;
```

```sql
-- Equivalente PostgreSQL parametrizado de con_repfactura (JasperReports PDF)
SELECT
    f.numero, f.fecha, f.vencimiento,
    c.codigo AS cliente_codigo, c.nombre AS cliente_nombre, c.direccion, c.ciudad, c.telefono, c.ccoid,
    f.formapago, f.observaciones, f.son,
    p.codigo AS producto_codigo, p.descripcion AS producto_descripcion,
    d.cantidad, d.medida, d.precio_unit, d.precio_tot,
    COALESCE(ab.tot_abonos, 0) AS tot_abonos
FROM facturas f
JOIN clientes c ON c.id = f.cliente_id
JOIN factura_detalles d ON d.factura_id = f.id
JOIN productos p ON p.id = d.producto_id
LEFT JOIN (
    SELECT factura_id, SUM(monto) AS tot_abonos
    FROM abonos
    GROUP BY factura_id
) ab ON ab.factura_id = f.id
WHERE f.numero = :numero
ORDER BY d.id;
```
