# Reglas de Negocio, Anomalías y Preguntas Abiertas (`JafethSoft1.0`)

> **Método:** Extracción directa mediante lectura línea a línea de los 18 formularios, `mdo_principal.vb` y `Class1.vb`.
> **Clasificación:** Cada regla se etiqueta como **Confirmado**, **Inferido** o **No verificable / Pregunta abierta**.

---

## 1. Autenticación, Roles y Control de Permisos

### RN-SEG-01: Inicio de sesión por código numérico y contraseña (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_controlacceso.vb`, `txt_codigo_Leave` (líneas 202-231), `btn_aceptar_Click` (líneas 243-255), `mdo_principal.vb`, `encrip` (líneas 23-32).
- **Comportamiento:**
  1. Al activarse `frm_esc` por primera vez (`swclave = True`), se abre modalmente `frm_controlseguridad` (`frm_esc.vb:411-421`).
  2. El usuario digita su código numérico (`txt_codigo`); al perder foco (`Leave`) se busca `SELECT * FROM tbl_usuarios WHERE fld_cod_usuario = '<codigo>'`, cargando nombre (`fld_nom_usuario`), contraseña cifrada (`fld_contraseña_usuario`) y código de perfil (`fld_cod_perfil_usuario`).
  3. Al pulsar Aceptar, se valida `RTrim(encrip(txt_contraseña.Text)) = RTrim(CLAVEUSUARIO)`.
  4. La función `encrip(tex)` transforma cada carácter ASCII mediante `ChrW(127 + Asc(char))`.
  5. Si la validación pasa, se guarda en memoria global `codusuarioact`, `usuario`, `perfil`, `swentro = True` y se cierra el diálogo. Si el usuario cancela, se cierra toda la aplicación (`Application.Exit()`).
- **Anomalía confirmada:** La variable `CANTINTENTO` está declarada en `frm_controlacceso.vb:3` pero nunca se usa (intentos ilimitados).

### RN-SEG-02: Control de permisos basado en perfil `"01"` (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_usuario.vb`, `btn_grabar_Click` (líneas 461-464), `btn_eliminar_Click` (líneas 539-542).
- **Comportamiento:**
  - Únicamente los usuarios con `perfil = "01"` pueden crear/modificar o eliminar usuarios en `frm_usuario`.
  - **Ausencia de control en el resto del sistema (Confirmado):** `frm_esc.vb` y los demás 16 formularios **NO** verifican `perfil`. Cualquier usuario autenticado puede abrir y operar Facturación, Anular Facturas, Caja Menor, Anular Egresos, Abonos, Saldos, Diario, Ingresos, Clientes, Proveedores y Productos.
- **Pregunta abierta (No verificable en código):** ¿Qué códigos de perfiles existen actualmente en `tbl_perfiles` de `jafeth.mdb` y qué permisos reales debería tener cada rol en la nueva aplicación web (ej. restringir anulación de facturas/egresos, cierre diario o borrado de maestros)?

### RN-SEG-03: Protección contra auto-eliminación del usuario activo (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_usuario.vb`, `btn_eliminar_Click` (líneas 534-537).
- **Comportamiento:** El sistema impide eliminar el registro de usuario cuyo código coincide con `codusuarioact`.

---

## 2. Gestión de Maestros (Usuarios, Clientes, Proveedores, Productos)

### RN-USU-01: Estructura y validaciones de usuarios (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_usuario.vb`, `validar` (líneas 363-389), `btn_grabar_Click` (líneas 460-510).
- **Comportamiento:** Código de usuario numérico hasta 3 dígitos (`MaxLength = 3`), nombre hasta 60 caracteres (solo letras ASCII y espacio en `KeyPress`, línea 618), contraseña y confirmación obligatorias e iguales (hasta 20 caracteres), perfil seleccionado de `tbl_perfiles`.
- **Anomalía confirmada:** La modificación de usuarios está rota (`frm_usuario.vb:512-527`): depende de `If ok = True`, pero `frm_confcont` está comentado y `ok` nunca cambia de `False`. Además, la consulta `btn_consutar_Click` está comentada y `btn_examinar_Click` (crear perfil) está vacío.

### RN-CLI-01: Consecutivo automático de clientes desde `1000` (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_clientes.vb`, `calnumcli` (líneas 551-563), `validar` (líneas 449-487), `btn_modificar_Click` (líneas 585-593).
- **Comportamiento:**
  - El código de cliente se genera automáticamente como `MAX(VAL(codigo)) + 1`; si la tabla está vacía inicia en `1000`.
  - Campos obligatorios: `codigo`, `nombre`, `direccion`, `ciudad`, `telefono`, `ccoid` (C.C./NIT). `email` es opcional.
  - Al modificar un cliente, tanto `codigo` como `ccoid` (C.C./NIT) quedan bloqueados como solo lectura (`frm_clientes.vb:588-589`).
  - No se verifica unicidad de `ccoid` en código VB.NET (**No verificable** si existe índice único en Access hasta revisar `jafeth.mdb`).

### RN-PRV-01: Proveedores con código manual (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_proveedores.vb`, `validar` (líneas 36-74), `btn_grabar_Click` (líneas 165-203).
- **Comportamiento:** Código numérico ingresado manualmente por el usuario (no autogenerado). Campos obligatorios: `codigo`, `nombre`, `direccion`, `ciudad`, `telefono`, `idonit` (`txt_nit`). `email` opcional. En edición permite cambiar `idonit` pero no `codigo`.

### RN-PRD-01: Productos, precios, medidas y proveedor (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_productos.vb`, `validar` (líneas 405-438), `btn_grabar_Click` (líneas 539-573).
- **Comportamiento:**
  - Campos obligatorios: `codigo` (manual; acepta dígitos, `-` y espacio), `descripcion`, `medida`, `precio`, `proveedor` (seleccionado de tabla `proveedores`).
  - **Sin validación numérica de precio en `frm_productos`:** `txt_valor` no tiene filtro `KeyPress` ni validación `> 0`.
  - **Medida como texto libre:** `txt_medida` es un `TextBox` sin lista desplegable ni validación de valores permitidos, aunque el módulo de ingresos y el de facturación dependen de cadenas literales exactas para calcular existencias.
  - **Stock/Existencias:** No existe columna de stock en `productos`; las existencias se calculan (cuando estaban activas) agregando la tabla `movimientos` a través de la vista `con_existencia` (`frm_facturacion.vb:1818-1831`).

---

## 3. Ingresos de Mercancía y Conversión de Unidades

### RN-ING-01: Consecutivo y persistencia de ingresos (`EDA`) (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_ingresos.vb`, `consecutivo` (líneas 10-23), `btn_grabar_Click` (líneas 283-378).
- **Comportamiento:**
  - El consecutivo numérico se obtiene leyendo `SELECT * FROM con_consecutivo` y sumando `1` (inicia en `1` si es `DBNull`).
  - Al guardar se valida: transportadora seleccionada (`transportadoras`), factura del proveedor (`txt_factprov`), guía de transportadora (`txt_guiatransp`) y al menos 1 producto en grilla. `txt_valfact` (valor factura proveedor) no es validado como obligatorio.
  - Por cada ítem del detalle se insertan **dos registros**:
    1. En `movimientos`: `consecutivo = 'EDA' & lbl_conse`, `cod_prod`, `cantidad_convertida` (positiva), `fecha = Now`, `usuario = codusuarioact`, `fact_mov = txt_factprov`, `val_fact = txt_valfact`, `tipo_mov = 'ENTRADA'`, `guia_transp = txt_guiatransp`, `cod_transp = cmb_transp.SelectedValue`.
    2. En `grid_ingresos`: `consecutivo = 'EDA' & lbl_conse`, `cod_prod`, `cantidad_original`, `medida`.
  - No existe anulación ni edición de ingresos registrados.

### RN-INV-01: Tabla de conversión de unidades de medida (Confirmado — CON BUG CRÍTICO)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_ingresos.vb:315-348` vs `legacy-vbnet/JafethSoft1.0/frm_facturacion.vb:2121-2167`.
- **Comportamiento confirmado:** Las cantidades se normalizan a unidad base (gramos para peso, centímetros para longitud, unidades para conteo) al grabar en `movimientos` (positivo en entradas `EDA`, negativo en salidas `SDA`):

| Valor exacto de `medida` | Factor en `frm_ingresos` (Entrada) | Factor en `frm_facturacion` (Salida) | Unidad base inferida | Anomalía / Inconsistencia |
|---|---|---|---|---|
| `"/32 Kg"` | `× 250` | `× -250` | gramos (1/4 Kg) | Etiqueta dice `"/32 Kg"` (31.25 g) pero multiplica por `250` g (probablemente jerga o error histórico por `1/4 Kg`). |
| `"/2 Kg"` | `× 500` | `× -500` | gramos (1/2 Kg) | Coincide. |
| `"Kg"` | `× 1000` | `× -1000` | gramos | Coincide. |
| `"250grs"` | `× 250` | `× -250` | gramos | Coincide. |
| `"grs"` | `× 1` | `× -1` | gramos | Coincide. |
| `"cm"` | `× 1` | `× -1` | centímetros | Coincide. |
| `"m"` | `× 100` | `× -100` | centímetros | Coincide. |
| `"Unid"` | **`× 1`** | **NO EXISTE → `0`!** | unidades | **Bug crítico:** Si el producto tiene medida `"Unid"`, la venta registra `0` en `movimientos`. |
| `"Und"` | **NO EXISTE → `0`!** | **`× -1`** | unidades | **Bug crítico:** Si el producto tiene medida `"Und"`, el ingreso registra `0` en `movimientos`. |
| `"UND"` | **NO EXISTE → `0`!** | **`× -1`** | unidades | **Bug crítico:** Si el producto tiene medida `"UND"`, el ingreso registra `0` en `movimientos`. |
| Cualquier otro texto | **`0`** | **`0`** | — | Silenciosamente graba `0` sin error ni alerta. |

- **Regla histórica comentada (Confirmado):** En `frm_ingresos.vb:388-414` existía validación comentada de medidas según rangos de códigos de producto (`1177..1208` y `1158..1175`), actualmente deshabilitada.
- **Control de stock en facturación deshabilitado (Confirmado):** En `frm_facturacion.vb:2249-2319` y `2527-2530` la consulta a `con_existencia` (`existencia()`) y el bloqueo cuando `cantidad > existencia` están comentados; el sistema permite facturar sin stock disponible.

---

## 4. Facturación de Ventas

### RN-FAC-01: Consecutivo automático de facturas desde `1000` (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_facturacion.vb`, `calcularnum` (líneas 1136-1148).
- **Comportamiento:** `MAX(VAL(numero)) + 1` desde `fact_maestro`; si no hay registros, inicia en `1000`.

### RN-FAC-02: Formas de pago y cálculo de vencimiento (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_facturacion.vb`, `frm_facturacion_Load` (líneas 1855-1872), `cmb_fpago_SelectedIndexChanged` (líneas 2217-2245).
- **Comportamiento:**
  - Opciones hardcodeadas en `cmb_fpago`: `""`, `"CONTADO"`, `"8 días"`, `"30 días"`.
  - Fecha de vencimiento (`txt_vencim`, campo oculto pero persistido en `fact_maestro`):
    - `"CONTADO"` → `Today`
    - `"8 días"` → `Today.AddDays(8)`
    - `"30 días"` → `Today.AddMonths(1)`

### RN-FAC-03: Cálculos de línea, totales, impuestos y monto mínimo (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_facturacion.vb`, `txt_preuniprod_Leave` (líneas 2329-2349), `btn_agregar_Click` (líneas 2351-2391), `txt_cantprod_LostFocus` (líneas 2612-2642).
- **Comportamiento:**
  - **Subtotal de línea:** `valprod = Val(cantidad) * Val(precio_unitario)` (ambos enteros; `KeyPress` solo acepta dígitos `0-9`, sin decimales).
  - **Precio editable en venta:** Aunque al cargar el producto trae `productos.precio` (`frm_facturacion.vb:2301`), `txt_preuniprod` es editable por el cajero/vendedor antes de agregar la línea.
  - **Monto mínimo por línea:** `cantidad * precio_unitario >= 1000` ("Valor minimo a facturar Mil Pesos", líneas 2336 y 2628). *Anomalía:* `btn_agregar_Click` no re-valida el mínimo de 1000 si el usuario presiona Agregar sin disparar `Leave`/`LostFocus`.
  - **Sin IVA y sin descuentos (Confirmado):** No existe cálculo, campo ni tasa de IVA, retenciones ni descuentos globales o por línea. El total de factura es la suma directa de los subtotales de línea (`venta = SUM(V.Total)`).
  - **Total en letras:** Se genera automáticamente en `lbl_son` con sufijo `" PESOS M/L"` mediante `simbolos()` (`frm_facturacion.vb:1287-1815`) y se persiste en `fact_maestro`.

### RN-FAC-04: Abono inicial y persistencia multi-tabla al grabar factura (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_facturacion.vb`, `btn_grabar_Click` (líneas 2048-2183), `txt_abono_Leave` (líneas 2589-2606).
- **Comportamiento:**
  1. Validaciones obligatorias: cliente (`txt_codcli`), forma de pago (`txt_fpago`), al menos un producto (`txt_total`).
  2. Si `formapago = "CONTADO"` y `txt_abono` está vacío → asigna `txt_abono = 0`.
  3. Si `formapago <> "CONTADO"` y `txt_abono` está vacío → bloquea y exige ingresar el abono (permite `0` explícito ya que `txt_abono_Leave` valida `valor < 0`, no `<= 0`, pese a que el mensaje dice "cero o negativa", líneas 2593-2594).
  4. `txt_abono` no puede superar `txt_total` (`valor > Val(txt_total)`, línea 2598).
  5. `saldo = Val(txt_total) - Val(txt_abono)`.
  6. Si `txt_observa` está vacío, guarda el literal `"OK"` (línea 2087).
  7. Persistencia secuencial **sin transacción** en 4 tablas:
     - `fact_maestro`: `(numero, fecha=Now, vencimiento, cliente=codcli, formapago, observaciones, estado='ACTIVA', letras=lbl_son, abono=txt_abono)`.
     - `Abonos`: `(factura=numfac, cliente=nomcli, total=txt_total, monto=txt_abono, fecha=Now)`. *(Nota: se inserta incluso si `formapago = "CONTADO"` con `abono = 0` — verificar con análisis Access cómo `con_saldos`, `con_deben` y `con_adia` tratan facturas de contado!)*
     - `fact_detalle` (por cada línea): `(numero, producto, cantidad, medida, precio_unit, precio_tot)`.
     - `movimientos` (por cada línea): `('SDA' & numfac, producto, -cantid_convertida, fecha=Now, usuario=codusuarioact, fact_mov=numfac, val_fact=txt_total, tipo='SALIDA', guia=Today, cod_transp='003')`.
- **Nota sobre `'003'` (Confirmado, significado inferido):** En `frm_facturacion.vb:2174` se graba la transportadora fija `'003'` en todos los movimientos de salida; probablemente representa una transportadora ficticia/local (ej. "Mostrador" o "N/A") en la tabla `transportadoras`.

### RN-FAC-05: Anulación lógica de facturas (Confirmado — CON ANOMALÍAS GRAVES)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_facturacion.vb`, `btn_anular_Click` (líneas 2185-2196).
- **Comportamiento:** Solo ejecuta `UPDATE fact_maestro SET estado = 'ANULADA' WHERE numero = '<numfac>'` tras confirmación `Yes/No`.
- **Efectos NO ejecutados (Confirmado):**
  - NO revierte ni elimina los movimientos `SDA<numfac>` en `movimientos` (el inventario permanece descontado).
  - NO elimina ni marca como anulados los registros en `Abonos`.
  - NO valida si la factura ya estaba anulada ni si el usuario tiene perfil administrador (`perfil = "01"`).
  - NO registra usuario, fecha ni motivo de anulación.

### RN-FAC-06: Bloqueos "Easter Egg" / control artesanal de licencia en consecutivos 3000, 3500 y 4000 (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_facturacion.vb`, `btn_grabar_Click` (líneas 2011-2047).
- **Comportamiento:**
  - Cuando `cons = 3000`: bloquea la grabación hasta que el usuario ingrese `"Santiago Luchetta"` en un `InputBox`.
  - Cuando `cons = 3500`: bloquea la grabación hasta que el usuario ingrese `"DIOS es AMOR"`.
  - Cuando `cons = 4000`: muestra un mensaje informativo/celebratorio mencionando al desarrollador original.
- **Directriz de migración:** **NO migrar** estos bloqueos artesanales a la aplicación web.

### RN-FAC-07: Impresión de facturas (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_facturacion.vb`, `btn_imprimir_Click` (líneas 2198-2208).
- **Comportamiento:** Aunque existe una bifurcación `If Me.txt_fpago.Text = "CONTADO"`, **ambas ramas** abren `frm_rpt_factura` (`rpt_factura.rpt`). El formulario `frm_rpt_fact_cont` (`rpt_factura_cont.rpt`) nunca es invocado.

---

## 5. Abonos, Cartera (Saldos Pendientes) y Cierre Diario

### RN-ABO-01: Registro de abonos a facturas (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_abonos.vb`, `txt_factura_Leave` (líneas 65-105), `btn_grabar_Click` (líneas 107-154).
- **Comportamiento:**
  - Al ingresar el número de factura, lee resumen desde la vista `con_abonos` (`cliente`, `totalf`, `TotAbonos`) e historial desde `con_detabonos`.
  - Calcula `saldo = totalf - TotAbonos`.
  - Reglas de validación al grabar:
    - Factura existente con saldo cargado.
    - `0 < monto_abono <= saldo` (no permite abonar `<= 0` ni exceder el saldo pendiente).
  - Inserta una nueva fila en `Abonos` con `(factura, cliente, total, monto_abono, fecha=Now)`.
- **Anomalía confirmada:** En `frm_abonos.vb:139` inserta `Me.txt_total.Text`, que ya fue formateado como moneda (`"$ 100.000,00"`) en la línea 85. Además no verifica si la factura está `ANULADA` desde código VB.NET.

### RN-SAL-01: Cartera / Saldos pendientes (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_saldos.vb`, `btn_consultar_Click` (líneas 10-40), `btn_todos_Click` (líneas 46-76).
- **Comportamiento:**
  - Consulta la vista Access `con_deben` (ya sea completa o por rango de fechas).
  - Muestra 6 columnas (`FACTURA`, `FECHA`, `CLIENTE`, `TOT. FACTURA`, `TOT. ABONOS`, `SALDO`), totaliza la cantidad de facturas y suma el saldo pendiente total (`col 5`).
  - Permite reimprimir cualquier factura seleccionada con `frm_rpt_factura`.
- **No verificable en VB.NET:** La lógica exacta de qué facturas aparecen en `con_deben` (si excluye `ANULADA`, si excluye `CONTADO`, o si filtra `saldo > 0`) reside en la consulta guardada de Access (`jafeth.mdb`) y debe validarse en el análisis de Access.

### RN-DIA-01: Cierre / Flujo de caja diario (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_diario.vb`, `cargar_grid1` (líneas 8-26), `cargar_grid2` (líneas 27-45), `btn_ok_Click` (líneas 52-90).
- **Comportamiento:**
  - Permite consultar "HOY" o un rango de fechas personalizado (`dtp_inicial` a `dtp_final`).
  - **Ingresos:** Lee `SELECT Factura, fecha, cliente, monto FROM con_adia` en el rango y suma `monto` (`acum`).
  - **Egresos:** Lee `SELECT numero, fecha, nombre, valor FROM cajamenor` en el rango filtrando explícitamente `estado = 'ACTIVO'` y suma `valor` (`acum2`).
  - **Neto del periodo:** `Total = acum - acum2`.
- **No verificable en VB.NET:** Cómo `con_adia` combina ventas de contado y abonos (ej. si una factura de contado se registra en `Abonos` con monto `0`, cómo aparece en `con_adia` — debe verificarse en `jafeth.mdb`).

---

## 6. Caja Menor / Egresos

### RN-CAJ-01: Emisión, validación y anulación de recibos de egreso (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_cajamenor.vb`, `consecutivo` (líneas 10-22), `btn_grabar_Click` (líneas 569-614), `txt_valor_LostFocus` (líneas 687-700), `btn_anular_Click` (líneas 702-713).
- **Comportamiento:**
  - Consecutivo numérico `MAX(VAL(numero)) + 1` iniciando en `1`.
  - Campos obligatorios: `Pagado a` (`nombre`), `Valor` (`valor`), `Concepto` (`concepto`).
  - Monto mínimo: `>= 1000` pesos (`txt_valor_LostFocus`, línea 691); solo enteros positivos (`KeyPress` solo dígitos).
  - Convierte el monto a texto (`lbl_letras` + `" PESOS M/L"`) mediante `simbolos()` (código duplicado de `frm_facturacion` con variantes ortográficas).
  - Estados confirmados: `"ACTIVO"` al crear; `"ANULADO"` al ejecutar `btn_anular_Click` (solo `ACTIVO` suma en `frm_diario`).
  - Impresión del recibo mediante `frm_rpt_egreso` (`rpt_egreso.rpt`).

---

## 7. Consultas de Ventas por Cliente y Búsquedas Genéricas

### RN-VCL-01: Consulta de ventas por cliente y rango de fechas (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_ventascliente.vb`, `btn_consultar_Click_1` (líneas 538-573).
- **Comportamiento:**
  - Consulta la vista `con_saldos` filtrando por rango de fechas (con tope `MaxDate = Today`) y opcionalmente por nombre exacto del cliente (`Cliente = '<cmb_clientes.Text>'`).
  - Suma la columna 3 (`TOTAL FACT.`) para mostrar el total de ventas y el número de facturas.
  - Permite reimprimir la factura seleccionada (`frm_rpt_factura`).

### RN-CON-01: Buscador modal dinámico (Confirmado)
- **Evidencia:** `legacy-vbnet/JafethSoft1.0/frm_consultas.vb`, `consltardato` (líneas 197-216).
- **Comportamiento:** Si el texto ingresado es numérico (`IsNumeric`), busca por igualdad exacta en la columna código; si es texto no numérico, busca con `LIKE '%<texto>%'` en la columna de nombre/descripción.

---

## 8. Catálogo Consolidado de Anomalías y Bugs del Código Legado

| ID | Archivo y Línea | Descripción del Bug / Anomalía (Confirmado) | Impacto |
|---|---|---|---|
| BUG-01 | `frm_usuario.vb:515-525` | `btn_modificar_Click` requiere `ok = True`, pero `frm_confcont` está comentado y `ok` jamás se asigna a `True`. | **Alto:** No se pueden modificar usuarios. |
| BUG-02 | `frm_ingresos.vb:344` vs `frm_facturacion.vb:2147,2162` | Incompatibilidad de medidas `"Unid"` (solo en ingresos) vs `"Und"`/`"UND"` (solo en facturación) y texto libre en `frm_productos`. | **Alto:** Movimientos de inventario grabados con cantidad `0`. |
| BUG-03 | `frm_facturacion.vb:2185-2196` | Anular una factura solo actualiza `fact_maestro.estado = 'ANULADA'`; no revierte `movimientos` ni anula registros en `Abonos`. | **Alto:** Descuadre de inventario y potencial descuadre de cartera/diario. |
| BUG-04 | `frm_abonos.vb:85,139` | `btn_grabar_Click` inserta `txt_total.Text` ya formateado como moneda (`"$ 100.000,00"`) en la tabla `Abonos`. | **Alto:** Corrupción de formato/tipo en columna `total` de `Abonos`. |
| BUG-05 | `frm_facturacion.vb:2011-2047` | Bloqueos "easter egg" en facturas `3000` (`"Santiago Luchetta"`), `3500` (`"DIOS es AMOR"`) y `4000`. | **Alto:** Bloqueo operativo arbitrario en producción. |
| BUG-06 | `frm_facturacion.vb:1287-1307` y `frm_cajamenor.vb:29-49` | `simbolos()` falla con `ArgumentException` para montos `< 1000` (y no soporta `>= 100,000,000`); tiene errores ortográficos (`DOCIENTOS`, `TRECIENTOS`, `SIECIENTOS`, `VENTI`, `TRENTA`, `ONCEMIL`, `CIEN UNO`) y un bucle redundante `Do While pos < TextLength`. | **Medio:** Textos legales defectuosos en facturas y egresos; crash si se invoca con `< 1000`. |
| BUG-07 | `frm_facturacion.vb:2401-2413` | Al quitar una línea de la factura (`dtg_detalle_DoubleClick`), actualiza `txt_total` pero **no** actualiza `txt_total2` (el textbox visible superpuesto) ni `txt_saldo`/`txt_saldo2`. | **Medio:** El total visible en pantalla queda desactualizado tras quitar un ítem. |
| BUG-08 | `frm_ingresos.vb:232-239,266` | Después de consultar un ingreso (`bloquear()`), pulsar `btn_nuevo` no desbloquea los campos de entrada. | **Medio:** Obliga a cerrar y reabrir el formulario. |
| BUG-09 | `frm_esc.vb:403,411-421` | `lbl_usu.Text = usuario` se ejecuta en `Load` antes del login (que ocurre en `Activated`), dejando la etiqueta vacía. | **Bajo:** No muestra el usuario logueado en el escritorio. |
| BUG-10 | `frm_facturacion.vb:2200-2206` | Ambas ramas (`CONTADO` y `Else`) abren `frm_rpt_factura`; `frm_rpt_fact_cont` es código muerto. | **Bajo/Medio:** Posible pérdida de formato impreso de contado. |
| BUG-11 | `frm_diario.vb:48-50,55-87` | Fechas por defecto quemadas a `01/05/2012`; cuando hay 0 ingresos o 0 egresos, `txt_ingresos`/`txt_egresos` quedan vacíos. | **Bajo:** Confusión visual en cierre diario. |
| BUG-12 | `frm_saldos.vb:12`, `frm_diario.vb:10,29`, `frm_ventascliente.vb:541,543` | Filtros de fecha concatenan `datevalue('<DateTimePicker.Value.AddHours(5).ToString>')` y `AddDays(1)` dependientes del locale de Windows; además, `AddHours(5)` puede desplazar la fecha si se abre después de las 19:00. | **Medio:** Consultas devuelven resultados distintos según hora del día o idioma de Windows. |
| BUG-13 | `frm_usuario.vb:494` | Falta espacio antes de `where` en SQL `UPDATE`. | **Medio:** Dependiente de la tolerancia del parser de Jet 4.0. |
| BUG-14 | `frm_cajamenor.vb:535-567,702` | `btn_anular` permanece habilitado incluso antes de consultar o grabar un recibo. | **Bajo:** Puede intentar anular un consecutivo inexistente. |
| BUG-15 | `frm_clientes.vb:554-558`, `frm_facturacion.vb:1139-1143`, `frm_ingresos.vb:13-18`, `frm_cajamenor.vb:13-17` | Consecutivos calculados ejecutando `ExecuteScalar()` hasta 3 veces consecutivas sin bloqueo transaccional. | **Alto en concurrencia:** Colisión de consecutivos con múltiples usuarios simultáneos. |

---

## 9. Preguntas Abiertas / Reglas No Verificables desde el Código VB.NET

1. **Roles y permisos objetivo:** ¿Qué perfiles existen en `tbl_perfiles` y qué acciones específicas deben restringirse por rol en la aplicación web (por ejemplo: anulación de facturas/egresos, modificación de precios unitarios en facturación, eliminación de clientes/productos/proveedores, acceso a cierre diario)?
2. **Ventas de contado vs. cartera y cierre diario:** En `frm_facturacion`, una factura de `CONTADO` permite grabar `txt_abono = 0` e inserta ese `0` en `Abonos`. ¿Cómo desean operar las ventas de contado en la nueva aplicación: que se consideren automáticamente pagadas al 100% (`abono = total`, `saldo = 0`) e ingresen al cierre diario, o existen ventas de contado con pago diferido? *(Verificar también definición actual de `con_adia`, `con_deben`, `con_saldos`, `con_abonos` en `jafeth.mdb`.)*
3. **Control de inventario / stock:** En `frm_facturacion`, la consulta y validación de stock (`con_existencia`) fue comentada. ¿Se desea reactivar el control de inventario en la versión web (al menos como consulta visible o con validación bloqueante/advertencia) y estandarizar las unidades de medida (corrigiendo `"/32 Kg"` vs `250g` y `"Unid"`/`"Und"`/`"UND"`)?
4. **Reversión al anular facturas:** Al anular una factura en la nueva aplicación, ¿debe revertirse automáticamente el movimiento de inventario y anularse/bloquearse los abonos asociados? ¿Se debe impedir anular facturas que ya tengan abonos posteriores, o exigir motivo y rol administrador?
5. **Formato impreso de contado (`rpt_factura_cont.rpt`):** ¿El formato diferenciado `rpt_factura_cont.rpt` sigue siendo necesario o todo se imprime con `rpt_factura.rpt`?
6. **Impuestos (IVA) y descuentos:** El código actual no maneja IVA ni descuentos, y exige un mínimo de `$1.000` por línea de factura y por recibo de caja menor. ¿Se mantienen exactamente estas reglas (sin IVA, sin descuentos, mínimo `$1.000`) o cambiarán en la modernización?
7. **Catálogo de transportadoras y reportes comentados:** ¿Se requiere crear un CRUD web para `transportadoras` (cuya pantalla `frm_transportadoras` estaba comentada) y habilitar el reporte consolidado de ventas por cliente (`frm_rpt_ventas_cli`) o reporte de cierre diario en PDF?
8. **Edición de precios en facturación:** Actualmente el operador puede modificar libremente el precio unitario sugerido por `productos` al facturar. ¿Debe mantenerse esa libertad para todos los usuarios o restringirse por perfil?
