# Inventario y Análisis de Reportes Crystal Reports — JafethSoft 1.0 (Fase 1)

**Fecha de análisis:** 2026-11-26 *(actualizado 2026-11-27 — Ronda 2 con decisiones del propietario)*  
**Especialista:** `reports-specialist`  
**Alcance analizado (solo lectura):** `legacy-vbnet/JafethSoft1.0/` y copia de lectura temporal de `legacy-vbnet/jafeth.mdb` (sin modificar ningún archivo original)  
**Estado:** Fase 1 — Decisiones confirmadas para reportes: **(1)** reconstruir únicamente **`rpt_factura.rpt`** y **`rpt_egreso.rpt`** (`rpt_factura_cont.rpt` queda fuera de implementación inicial como referencia histórica); **(2)** mostrar todos los valores monetarios COP **sin decimales**, redondeando al peso más cercano sin modificar el valor almacenado en `NUMERIC(14,2)`; **(3)** en documentos anulados incluir aviso superior **`DOCUMENTO ANULADO`**, marca de agua diagonal **`ANULADO`** / **`ANULADA`** según corresponda, e información de auditoría (**usuario, fecha, hora y motivo**). Pendientes de confirmación e insumos: tamaño físico de papel, copias, datos tributarios y textos legales vigentes, muestras PDF/escaneadas, logo oficial y confirmación de la firma `"Autorizado"`. Sin plantillas JRXML ni código Java implementados.

---

## Convención de trazabilidad de evidencias

Para distinguir rigurosamente lo comprobado de lo que requiere validación humana, cada hallazgo de este documento se clasifica mediante las siguientes etiquetas:

- **[Confirmado en código VB.NET]**: Verificado directamente en `JafethSoft1.0.vbproj`, formularios `.vb`/`.Designer.vb`, wrappers autogenerados `rpt_*.vb` y `mdo_principal.vb`.
- **[Extraído de metadatos binarios `.rpt`]**: Extraído en modo solo lectura de los 3 archivos OLE2 Compound File Binary Format (`.rpt`), tanto mediante análisis directo de estructura OLE2/streams/`SummaryInformation`/imágenes BMP como mediante carga de solo lectura sobre copias temporales en el motor oficial instalado en el equipo (`CrystalDecisions.CrystalReports.Engine` v10.5.3700.0, arquitectura x86).
- **[Confirmado en esquema Access]**: Contrastado en modo solo lectura sobre una copia temporal de `jafeth.mdb` para verificar las vistas (`con_repfactura`, `con_abonos`) y columnas reales de `cajamenor`.
- **[Inferido]**: Deducción técnica derivada de evidencias combinadas (código + metadatos `.rpt` + rastros en `obj/`).
- **[No verificable sin Crystal Reports Designer / muestra PDF]**: Aspectos operativos, legales o de renderizado físico final que no pueden certificarse sin muestras impresas/PDF del entorno de producción ni confirmación del usuario.

---

## 1. Resumen ejecutivo

### 1.1 Inventario consolidado de reportes y mecanismos de impresión

El sistema legado `JafethSoft1.0` (`AssemblyName`: `JafethSoft1.2`, `.NET Framework 3.5`, `x86`) utiliza **exclusivamente Crystal Reports for Visual Studio 2008 (`10.5.3700.0`)** embebido como recurso compilado y renderizado a través del control WinForms `CrystalReportViewer` **[Confirmado en código VB.NET]**.

Tras una búsqueda exhaustiva en todos los archivos `.vb` y `.Designer.vb` del proyecto, **se confirma que NO existen otros mecanismos de impresión ni exportación** (`PrintDocument`, `PrintDialog`, `PrintPreviewDialog`, `System.Drawing.Printing`, automatización COM/Interop de Excel o Word, ni exportación programática a CSV/TXT/PDF mediante `ExportToDisk`/`ExportToStream` o `StreamWriter`) **[Confirmado en código VB.NET]**. Toda impresión física o exportación (PDF/Excel/Word) que realice el usuario hoy ocurre únicamente a través de los botones estándar de la barra de herramientas del control `CrystalReportViewer`.

| # | Reporte (`.rpt`) | Wrapper `.vb` | Visor WinForms | Título impreso en diseño | Estado en código VB.NET | Invocado desde | Origen de datos (runtime) |
|---|---|---|---|---|---|---|---|
| 1 | `rpt_egreso.rpt` | `rpt_egreso.vb` | `frm_rpt_egreso` | `RECIBO DE CAJA` | **Activo** **[Confirmado en código VB.NET]** | `frm_cajamenor.vb` (`btn_imprimir_Click`) | Tabla `cajamenor` filtrada por `numero` |
| 2 | `rpt_factura.rpt` | `rpt_factura.vb` | `frm_rpt_factura` | `CUENTA DE COBRO No.` | **Activo** **[Confirmado en código VB.NET]** | `frm_facturacion.vb`, `frm_abonos.vb`, `frm_saldos.vb`, `frm_ventascliente.vb` | Vista Access `con_repfactura` filtrada por `a.numero` |
| 3 | `rpt_factura_cont.rpt` | `rpt_factura_cont.vb` | `frm_rpt_fact_cont` | `FACTURA DE VENTA No.` | **Huérfano / No invocado** **[Confirmado en código VB.NET]** | Ningún formulario activo | Vista Access `con_repfactura` (esquema **desactualizado**: espera campo `abono`, reemplazado por `TotAbonos`) |

### 1.2 Hallazgos críticos principales

1. **Dos reportes activos y uno huérfano con esquema roto:** Aunque existen 3 archivos `.rpt` y 3 visores `frm_rpt_*`, solamente `rpt_egreso.rpt` y `rpt_factura.rpt` tienen llamadas activas en el código. En `frm_facturacion.vb:2200-2206` existe un bloque `If Me.txt_fpago.Text = "CONTADO"` donde **ambas ramas** instancian `frm_rpt_factura`, dejando a `frm_rpt_fact_cont` (`rpt_factura_cont.rpt`) completamente inaccesible **[Confirmado en código VB.NET]**. Además, `rpt_factura_cont.rpt` referencia `{con_repfactura.abono}`, columna que ya no existe en la vista `con_repfactura` de `jafeth.mdb` (reemplazada por `TotAbonos`) **[Extraído de metadatos binarios `.rpt` + Confirmado en esquema Access]**.
2. **Discrepancia terminológica negocio vs código:** El reporte principal de ventas se llama `rpt_factura.rpt`, pero su encabezado impreso real es **`CUENTA DE COBRO No.`** (Régimen Simplificado, Jafeth Mora de Ávila, NIT `1007134092-1`), mientras que `rpt_factura_cont.rpt` (inactivo) lleva el título `FACTURA DE VENTA No.` **[Extraído de metadatos binarios `.rpt`]**.
3. **Diseño de media hoja Carta mediante margen inferior artificial:** `rpt_factura.rpt` y `rpt_factura_cont.rpt` usan orientación `Portrait` con `DefaultPaperSize`, pero aplican un margen inferior de **140.02 mm (7938 twips)** para restringir el área imprimible a **199.6 × 137.39 mm** (equivalente aproximado a **media carta** en la mitad superior de una hoja Carta) **[Extraído de metadatos binarios `.rpt`]**.
4. **Patrón atípico en `rpt_egreso.rpt`:** Todos los 25 objetos del recibo de caja están colocados dentro de `Section2` (`PageHeader`, altura 97.37 mm) mientras que `Detail` (`Section3`), `ReportHeader`, `ReportFooter` y `PageFooter` están suprimidas (`Suppress=True`) **[Extraído de metadatos binarios `.rpt`]**.
5. **Dependencia de sintaxis Jet SQL inválida en PostgreSQL e inyección SQL:** Los visores `frm_rpt_factura.vb` y `frm_rpt_fact_cont.vb` ejecutan `select * from con_repfactura where a.numero = '<numfactura>'`. El alias `a` pertenece a la definición interna de la vista `con_repfactura` y solo funciona por una peculiaridad de Microsoft Jet; en PostgreSQL produce error de sintaxis. Adicionalmente, los 3 visores concatenan la variable global `numfactura` sin parametrización **[Confirmado en código VB.NET + Confirmado en esquema Access]**.
6. **Imágenes BMP sin compresión embebidas (~1 MB por `.rpt`):** Los tres `.rpt` superan 1 MB únicamente porque incrustan el logo corporativo como objeto OLE `StaticDib` BMP de 32 bpp sin compresión (`841×295 px`, `992.434 bytes`, idéntico SHA-256 en los tres reportes). `rpt_factura.rpt` incrusta adicionalmente una firma manuscrita digitalizada (`293×168 px`, `147.894 bytes`) y `rpt_factura_cont.rpt` incrusta un bloque de texto de cabecera como imagen BMP (`322×130 px`, `125.894 bytes`) **[Extraído de metadatos binarios `.rpt`]**.
7. **Migración a JasperReports requiere reconstrucción manual en JRXML:** No existe conversión automática confiable de `.rpt` a `.jrxml`. Cada plantilla activa deberá rediseñarse en JRXML con fuentes compatibles en servidor Linux/JVM y validarse visual y aritméticamente contra salidas de referencia.

---

## 2. Dependencias exactas de Crystal Reports y rastros históricos

### 2.1 Referencias en `JafethSoft1.0.vbproj` **[Confirmado en código VB.NET]**

- **Target Framework:** `.NET Framework 3.5` (`ToolsVersion="3.5"`, `ProductVersion="9.0.21022"` — Visual Studio 2008).
- **Plataforma de compilación:** `PlatformTarget = x86` (tanto en `Debug` como en `Release`).
- **Namespace raíz / Ensamblado:** `RootNamespace = JafethSoft1._2`, `AssemblyName = JafethSoft1.2`.
- **Servicio de diseñador registrado:** `<Service Include="{967B4E0D-AD0C-4609-AB67-0FA40C0206D8}" />` (Crystal Reports Visual Studio Designer).
- **Generador de código de los `.rpt`:** `CrystalDecisions.VSDesigner.CodeGen.ReportCodeGenerator` (con `BuildAction = EmbeddedResource`).

Ensamblados referenciados exactamente en `JafethSoft1.0.vbproj` (líneas 63–68):

| Ensamblado | Versión | Culture | PublicKeyToken | Uso efectivo observado |
|---|---|---|---|---|
| `CrystalDecisions.CrystalReports.Engine` | `10.5.3700.0` | `neutral` | `692fbea5521e1304` | Wrappers `rpt_*.vb` (`ReportClass`, `Section`, `ReportDocument`) |
| `CrystalDecisions.ReportSource` | `10.5.3700.0` | `neutral` | `692fbea5521e1304` | Wrappers `Cachedrpt_*` (`ICachedReport`, `RequestContext`) |
| `CrystalDecisions.Shared` | `10.5.3700.0` | `neutral` | `692fbea5521e1304` | Atributos `ToolboxBitmapAttribute` y tipos compartidos |
| `CrystalDecisions.Windows.Forms` | `10.5.3700.0` | `neutral` | `692fbea5521e1304` | Control `CrystalReportViewer` en `frm_rpt_egreso`, `frm_rpt_factura`, `frm_rpt_fact_cont` |
| `CrystalDecisions.Enterprise.Framework` | `10.5.3700.0` | `neutral` | `692fbea5521e1304` | Referencia agregada por plantilla VS2008; **sin uso directo en código** |
| `CrystalDecisions.Enterprise.InfoStore` | `10.5.3700.0` | `neutral` | `692fbea5521e1304` | Referencia agregada por plantilla VS2008; **sin uso directo en código** |

> Nota: También figura `System.Web` y `System.Web.Services` (`2.0.0.0`, GAC) como dependencias transitivas típicas de `CrystalDecisions.*` en proyectos WinForms de VS2008.

### 2.2 Rastros históricos en `obj/` y referencias comentadas en código (informativo)

- **Artefactos residuales en `obj/` **[Confirmado en sistema de archivos / reflexión de solo lectura]**:**
  - `obj/Debug/TempPE/rpt_factura11.vb.dll` (`9.728 bytes`, `2022-10-08`): evidencia de un reporte previo `rpt_factura11` compilado bajo `JafethSoft1._0`, hoy eliminado del proyecto.
  - `obj/Release/TempPE/rpt_factura1.vb.dll` (`9.728 bytes`, `2017-04-19`): evidencia de un reporte previo `rpt_factura1` en compilación Release de 2017, hoy eliminado del proyecto.
  - `obj/Debug/JafethSoft1._0.frm_rpt_*.resources` y `obj/Release/JafethSoft1._0.frm_rpt_*.resources`: residuos de compilaciones anteriores al cambio de namespace de `JafethSoft1._0` a `JafethSoft1._2`.
- **Reportes/pantallas comentados en código fuente **[Confirmado en código VB.NET]**:**
  - `frm_esc.vb:443-446`: Menú `&Reportes -> ConsultasToolStripMenuItem` tiene comentado `'Dim consultas As New frm_reportes()` / `'consultas.ShowDialog()`. El formulario `frm_reportes` no existe en el proyecto.
  - `frm_ventascliente.vb:591-600`: Tras imprimir la factura seleccionada (`frm_rpt_factura`), prepara variables globales `swcli`, `fecha1`, `fecha2`, `cliente` y tiene comentado `'Dim repvencli As New frm_rpt_ventas_cli()` / `'repvencli.ShowDialog()`. El formulario/reporte `frm_rpt_ventas_cli` no existe en el proyecto.
  - `mdo_principal.vb:19`: Declara variable global `Public swcli, IMP, ok As Boolean`; `IMP` no tiene referencias funcionales en el resto del código.
- **Pantallas de consulta solo en pantalla (sin impresión) **[Confirmado en código VB.NET]**:**
  - `frm_consultas.vb`: buscador genérico en `DataGrid1`, sin botón de imprimir ni exportar.
  - `frm_diario.vb`: cuadre diario de ingresos (`con_adia`) y egresos (`cajamenor`) en pantalla, sin botón de imprimir ni exportar.

---

## 3. Fichas técnicas detalladas por reporte

---

### 3.1 Reporte 1: `rpt_egreso.rpt` — Recibo de Caja (ACTIVO)

#### A. Identificación y archivos **[Confirmado en código VB.NET + Extraído de metadatos binarios `.rpt`]**

| Atributo | Valor | Evidencia |
|---|---|---|
| Archivo de diseño | `legacy-vbnet/JafethSoft1.0/rpt_egreso.rpt` (`1.015.808 bytes`) | Sistema de archivos |
| Wrapper autogenerado | `rpt_egreso.vb` (`5.636 bytes`, 159 líneas, CLR `2.0.50727.9179`, `FullResourceName = "JafethSoft1._2.rpt_egreso.rpt"`) | Confirmado en código VB.NET |
| Formulario visor | `frm_rpt_egreso.vb` (22 líneas), `frm_rpt_egreso.Designer.vb` (60 líneas), `frm_rpt_egreso.resx`. Título ventana: `"Impresion de Egreso"`, `WindowState = Maximized`, `DisplayGroupTree = False` | Confirmado en código VB.NET |
| Herramienta creadora (`SummaryInfo`) | `Crystal Reports ActiveX Designer`, CodePage `1252` | Extraído de metadatos binarios `.rpt` |
| Creación / Último guardado / Revisión | Creado: `2017-06-15 20:47:37 UTC` \| Guardado: `2025-05-31 12:32:02 UTC` \| Revisión: `11` | Extraído de metadatos binarios `.rpt` |
| Datos guardados en `.rpt` | `HasSavedData = False`, `EnableSaveDataWithReport = False` | Extraído de metadatos binarios `.rpt` |
| Subreportes | `0` (no contiene subreportes) | Extraído de metadatos binarios `.rpt` |
| Secciones expuestas en wrapper `.vb` | `Section1` a `Section5` (5 secciones estándar) | Confirmado en código VB.NET |
| Parámetros expuestos en wrapper `.vb` | `0` (ninguna propiedad `Parameter_*`) | Confirmado en código VB.NET |

#### B. Flujo de invocación y alimentación de datos **[Confirmado en código VB.NET + Confirmado en esquema Access]**

- **Único punto de invocación:** `frm_cajamenor.vb:629-634`:
  ```vb
  Private Sub btn_imprimir_Click(...) Handles btn_imprimir.Click
      numfactura = Me.lbl_recibo.Text
      Dim rpt As New frm_rpt_egreso
      rpt.ShowDialog()
  End Sub
  ```
  - `btn_imprimir` se habilita tras grabar un nuevo egreso (`frm_cajamenor.vb:604`) o al consultar un egreso existente (`frm_cajamenor.vb:660`, **incluso si `estado = "ANULADO"`**).
  - Reutiliza la variable global `mdl_principal.numfactura` (`String`) para pasar el número de recibo de caja.
- **Carga de datos en `frm_rpt_egreso.vb:7-21`:**
  ```vb
  cmd_select.CommandText = " select * from cajamenor "
  cmd_select.CommandText &= " where numero = " & "'" & numfactura & "'"
  cmd_select.ExecuteNonQuery() ' <-- llamada redundante antes del Fill
  da_egre.SelectCommand = cmd_select
  ...
  da_egre.Fill(ds_fact, "egreso")
  reporte.SetDataSource(ds_fact.Tables("egreso"))
  Me.crv_factura.ReportSource = reporte
  Me.crv_factura.Show()
  ```
- **Modo de enlace:** Push model vía `DataTable` en memoria (`SetDataSource(ds_fact.Tables("egreso"))`). `SelectionFormula = ""` y `ViewTimeSelectionFormula = ""` en `CrystalReportViewer`; `RecordSelectionFormula = ""` en el `.rpt`.
- **Nota sobre `letras`:** El valor en letras (`cajamenor.letras`) se calcula previamente en `frm_cajamenor.vb` (`lbl_letras.Text`) y se persiste en la BD al grabar el egreso (`frm_cajamenor.vb:590-597`); el reporte solo lo lee de la tabla.

#### C. Metadatos extraídos del binario `.rpt` **[Extraído de metadatos binarios `.rpt`]**

- **Estructura OLE2 CFBF:**
  - `/Contents` (`2.980 bytes`), `/<0x05>SummaryInformation` (`469 bytes`), `/QESession` (`2.349 bytes`), `/ReportInfo` (`58 bytes`), `/CrystalReportDesignerStream` (`150 bytes`, texto UTF-16LE `"Informe principal"` / `"Vista previa de Informe principal"`).
  - `/Embedding 3` (`Ole` 20 B, `CompObj` 106 B `"Picture (Device Independent Bitmap)"` / `"StaticDib"`, `CONTENTS` `992.434 bytes`).
- **Conexión de diseño embebida (sobrescrita en runtime por `SetDataSource`):**
  - Tipo `CRQE`, Server/DB: `E:\Users\JORGE\Documents\Visual Studio 2008\Projects\JafethSoft1.0\JafethSoft1.0\bin\Debug\jafeth.mdb`.
- **Tabla y campos utilizados:** Tabla `cajamenor` (6 de 7 columnas de la tabla en `jafeth.mdb`; **`estado` NO está mapeada ni impresa en el reporte**):

| Campo en `.rpt` | Tipo Crystal | Tipo Access (`cajamenor`) | Objeto en reporte | Formato detectado |
|---|---|---|---|---|
| `{cajamenor.numero}` | `StringField` | Text(255) | `numero1` (`Arial 14pt Bold`, color `Red`) | Texto (`CanGrow=False`) |
| `{cajamenor.fecha}` | `DateTimeField` | DateTime | `fecha1` (`Arial 10pt Regular`) | `LongYear`, `LongMonth`, `NumericDay` (formato regional del SO) |
| `{cajamenor.nombre}` | `StringField` | Text(255) | `nombre1` (`Arial Narrow 11pt Regular`) | Texto (`CanGrow=False`) |
| `{cajamenor.valor}` | `Int32sField` | Long Integer | `valor1` (`Arial 14pt Bold`, sobre `Box5` fondo `Silver`) | `DecimalPlaces=0`, `CurrencySymbolFormat=FloatingSymbol`, `RoundToUnit`, `LeadingMinus` |
| `{cajamenor.concepto}` | `StringField` | Text(255) | `concepto1` (`Arial 10pt Regular`, `W=6720`, `H=600`) | Texto (`CanGrow=False`) |
| `{cajamenor.letras}` | `StringField` | Text(255) | `letras1` (`Arial 10pt Regular`, `W=6840`, `H=480`) | Texto (`CanGrow=False`) |
| *(No mapeada: `estado`)* | — | Text(255) | *(Ausente)* | — |

- **Fórmulas, parámetros, grupos, resúmenes y ordenamiento:** `0` `ParameterFields`, `0` `FormulaFields`, `0` `SummaryFields`, `0` `RunningTotalFields`, `0` `Groups`, `0` `SortFields`, `0` `SQLExpressionFields`.
- **Secciones y disposición:**
  - `Section1` (`ReportHeader`): `0 mm`, `Suppress = True`, 0 objetos.
  - `Section2` (`PageHeader`): **`5520 twips` (`97.37 mm`)**, `Suppress = False`, **25 objetos** (contiene el 100% del documento visual: 1 imagen, 3 cajas, 6 líneas, 9 etiquetas estáticas, 6 campos de BD).
  - `Section3` (`Detail`): `220 twips` (`3.88 mm`), `Suppress = True`, 0 objetos.
  - `Section4` (`ReportFooter`): `0 mm`, `Suppress = True`, 0 objetos.
  - `Section5` (`PageFooter`): `30 twips` (`0.53 mm`), `Suppress = True`, 0 objetos.
- **Textos estáticos literales en `Section2`:**
  - `Text1`: `"RECIBO DE CAJA"` (`Arial 12pt Bold`)
  - `Text2`: `"NO."` (`Arial 12pt Bold`)
  - `Text3`: `"FECHA:"` (`Arial 10pt Bold`)
  - `Text4`: `"PAGADO A:"` (`Arial Narrow 10pt Bold`)
  - `Text6`: `"POR CONCEPTO DE:"` (`Arial Narrow 10pt Bold`)
  - `Text7`: `"VALOR EN LETRAS:"` (`Arial Narrow 10pt Bold`)
  - `Text10`: `"APROBADO"` (`Arial Narrow 10pt Bold`)
  - `Text8`: `"FIRMA DEL BENEFICIARIO:"` (`Arial Narrow 10pt Bold`)
  - `Text9`: `"C.C. / NIT."` (`Arial Narrow 9pt Bold`)
- **Imagen embebida (`Picture1` / `Embedding 3`):**
  - BMP `841×295 px`, `32 bpp`, `992.434 bytes`, SHA-256 `d352493f80bb9e3db335ff2128c4de127f5e737802d46874197e13108c038224`.
  - Contenido visual verificado: logo **"Diseño e Impresión /ESTUDIO GRÁFICO PUBLICITARIO/"** (azul y negro, íconos sociales Facebook, Instagram, TikTok). Posición en reporte: `L=360, T=240, W=3240, H=960 twips` (~57.1 × 16.9 mm).

#### D. Formato de salida e impresión

- **[Extraído de metadatos binarios `.rpt`]**: `PaperSize = PaperLetter` (Carta, 215.9 × 279.4 mm), `PaperOrientation = Portrait`, `PrinterDuplex = Simplex`, `PaperSource = 261`, `PrinterName = ""` (usa impresora predeterminada de Windows). Área útil: `10182 × 14349 twips` (`179.6 × 253.1 mm`). Márgenes: Izq `6.3 mm` (`357 twips`), Der `30.0 mm` (`1701 twips`), Sup `6.3 mm` (`357 twips`), Inf `20.0 mm` (`1134 twips`). El bloque visual del recibo ocupa aprox. `125 mm` ancho × `93 mm` alto dentro del cuadrante superior izquierdo de la hoja Carta.
- **[No verificable sin muestra PDF / confirmación del usuario]**: Si en operación real se imprime en hoja Carta completa, papel precortado media carta o se recorta físicamente; si se imprime original + copia; y si el símbolo monetario/separadores exactos dependen del locale Windows del PC (`es-CO`).

#### E. Equivalencia conceptual propuesta (JasperReports/JRXML + REST PDF)

- **Plantilla JRXML (Fase posterior):** `reports/templates/recibo_egreso.jrxml`.
- **Diseño recomendado:** Mover el cuerpo del recibo a banda `title` o `detail` (único registro) en lugar de replicar el truco legacy de `PageHeader` con `Detail` suprimido; usar `isStretchWithOverflow` / `textAdjust="StretchHeight"` en `concepto` y `letras` para evitar truncamiento; soportar marca de agua condicional `"ANULADO"` cuando `estado = 'ANULADO'` (previa aprobación funcional).
- **Endpoint REST propuesto:** `GET /api/v1/egresos/{numero}/pdf` -> `Content-Type: application/pdf`, `Content-Disposition: inline; filename="recibo-egreso-{numero}.pdf"`.
- **Consulta PostgreSQL parametrizada:** `SELECT numero, nombre, valor, concepto, fecha, letras, estado FROM cajamenor WHERE numero = :numero`.

---

### 3.2 Reporte 2: `rpt_factura.rpt` — Cuenta de Cobro / Factura (ACTIVO)

#### A. Identificación y archivos **[Confirmado en código VB.NET + Extraído de metadatos binarios `.rpt`]**

| Atributo | Valor | Evidencia |
|---|---|---|
| Archivo de diseño | `legacy-vbnet/JafethSoft1.0/rpt_factura.rpt` (`1.179.648 bytes`) | Sistema de archivos |
| Wrapper autogenerado | `rpt_factura.vb` (`5.642 bytes`, 159 líneas, `FullResourceName = "JafethSoft1._2.rpt_factura.rpt"`) | Confirmado en código VB.NET |
| Formulario visor | `frm_rpt_factura.vb` (92 líneas, codificación Windows-1252, incluye `InitializeComponent` sin `.Designer.vb` separado), `frm_rpt_factura.resx` (`258.754 bytes` por ícono embebido). Título ventana: `"Impresion de factura"`, `WindowState = Maximized`, `DisplayGroupTree = False` | Confirmado en código VB.NET |
| Herramienta creadora (`SummaryInfo`) | `Crystal Reports ActiveX Designer`, CodePage `1252` | Extraído de metadatos binarios `.rpt` |
| Creación / Último guardado / Revisión | Creado: `2008-09-22 18:03:37 UTC` \| Guardado: `2025-05-31 12:32:04 UTC` \| Revisión: `119` | Extraído de metadatos binarios `.rpt` |
| Datos guardados en `.rpt` | `HasSavedData = False`, `EnableSaveDataWithReport = False` | Extraído de metadatos binarios `.rpt` |
| Subreportes | `0` | Extraído de metadatos binarios `.rpt` |
| Secciones expuestas en wrapper `.vb` | `Section1` a `Section5` (5 secciones estándar) | Confirmado en código VB.NET |
| Parámetros expuestos en wrapper `.vb` | `0` | Confirmado en código VB.NET |

#### B. Flujo de invocación y alimentación de datos **[Confirmado en código VB.NET + Confirmado en esquema Access]**

- **Puntos de invocación (4 formularios):**
  1. `frm_facturacion.vb:2198-2208` (`btn_imprimir_Click`, tooltip `"IMPRIMIR FACTURA"`): asigna `numfactura = Me.lbl_numfac.Text`. Contiene `If Me.txt_fpago.Text = "CONTADO" Then Dim rpt As New frm_rpt_factura ... Else Dim rpt As New frm_rpt_factura() ... End If` — **ambas ramas abren `frm_rpt_factura`**.
  2. `frm_abonos.vb:171-181` (`btn_abrirprovee_Click`, botón pequeño junto a `txt_factura`): si `txt_factura.TextLength > 0`, asigna `numfactura = Me.txt_factura.Text` y abre `frm_rpt_factura` (tiene comentado un `If Me.txt_fpago.Text = "CONTADO"` legacy).
  3. `frm_saldos.vb:78-82` (`btn_imprimir_Click`): asigna `numfactura = Me.lbl_nfac.Text` (tomado de la fila clicada en `DataGrid1`) y abre `frm_rpt_factura`.
  4. `frm_ventascliente.vb:586-590` (`btn_imprimir_Click_1`, tooltip `"IMPRIMIR"`): asigna `numfactura = Me.lbl_nfac.Text` y abre `frm_rpt_factura` (no valida si `lbl_nfac` está vacío).
- **Carga de datos en `frm_rpt_factura.vb:77-91`:**
  ```vb
  cmd_select.CommandText = " select * from con_repfactura "
  cmd_select.CommandText &= " where a.numero = " & "'" & numfactura & "'"
  cmd_select.ExecuteNonQuery() ' <-- llamada redundante antes del Fill
  da_fact.SelectCommand = cmd_select
  ...
  da_fact.Fill(ds_fact, "factura")
  reporte.SetDataSource(ds_fact.Tables("factura"))
  Me.crv_factura.ReportSource = reporte
  Me.crv_factura.Show()
  ```
- **Definición SQL real de la vista Access `con_repfactura` **[Confirmado en esquema Access]**:**
  ```sql
  SELECT a.numero, a.fecha, a.vencimiento, a.cliente, b.nombre, b.direccion, b.ciudad, b.telefono, b.ccoid,
         a.formapago, a.observaciones, d.producto, e.descripcion, d.cantidad, d.medida,
         d.precio_unit, d.precio_tot, a.son, f.TotAbonos
  FROM fact_maestro AS a, clientes AS b, fact_detalle AS d, productos AS e, con_abonos AS f
  WHERE d.producto=e.codigo
    AND a.cliente=b.codigo
    AND f.Factura=a.numero
    AND a.numero=d.numero;
  ```
  Donde `con_abonos` es:
  ```sql
  SELECT DISTINCTROW Abonos.Factura, Abonos.cliente, Abonos.totalf, Sum(Abonos.Monto) AS TotAbonos
  FROM Abonos
  GROUP BY Abonos.Factura, Abonos.cliente, Abonos.totalf;
  ```
- **Observación crítica sobre `con_repfactura`:** La vista no incluye `fact_maestro.estado`, realiza un `INNER JOIN` implícito contra `con_abonos` (si una factura no tuviera filas en `Abonos`, devolvería 0 filas), y repite el total de abonos `TotAbonos` y los datos de cabecera en cada fila de detalle (`fact_detalle`).

#### C. Metadatos extraídos del binario `.rpt` **[Extraído de metadatos binarios `.rpt`]**

- **Estructura OLE2 CFBF:**
  - `/Contents` (`5.962 bytes`), `/<0x05>SummaryInformation` (`469 bytes`), `/QESession` (`2.546 bytes`), `/ReportInfo` (`58 bytes`), `/CrystalReportDesignerStream` (`150 bytes`).
  - `/Embedding 11` (`CONTENTS` `992.434 bytes`, BMP `841×295` 32bpp — logo principal).
  - `/Embedding 9` (`CONTENTS` `147.894 bytes`, BMP `293×168` 24bpp — firma manuscrita).
- **Conexión de diseño embebida (sobrescrita en runtime):**
  - Tipo `CRQE`, Server/DB: `C:\Users\Jorge Luchetta\Desktop\Proyectos jafed\Jafed 23-06-2019\JafethSoft1.0\bin\Debug\jafeth.mdb`.
- **Campos de BD utilizados (19 de 19 columnas de `con_repfactura`):**
  - Cabecera (`Section2` / `PageHeader`): `numero` (`Arial 12pt Bold`, `Red`), `nombre`, `direccion`, `ciudad`, `cliente`, `ccoid`, `telefono` (`Arial 10pt Regular`), `fecha`, `formapago`, `vencimiento` (`Arial Narrow 12pt Regular`; fechas con `LongYear`, `LongMonth`, `LeadingZeroNumericDay`).
  - Detalle (`Section3` / `Detail`, altura `196 twips` = `3.46 mm`): `producto`, `descripcion`, `cantidad` (entero sin símbolo moneda), `medida`, `precio_unit` (entero, `FixedSymbol`, `NotNegative`), `precio_tot` (entero, `FixedSymbol`, `NotNegative`). Todos en `Arial 8pt Regular`, `CanGrow = False`.
  - Pie (`Section4` / `ReportFooter`, altura `1680 twips` = `29.63 mm`): `son` (`Arial 8pt Regular`), `observaciones` (`Arial 8pt Regular`), `TotAbonos` (`Arial 12pt Bold`, `DecimalPlaces=0`, `FixedSymbol`, `LeadingMinus`).
- **Fórmulas, Running Totals y campos especiales:**
  - **Running Total `RTotal0`:** `Sum({con_repfactura.precio_tot})` — mostrado en `RTotal01` (`Arial 12pt Bold`, `DecimalPlaces=0`, `FixedSymbol`, `NotNegative`) junto a `TOTAL:`.
  - **Formula Field `{@saldo}`:** `{#RTotal0} - {con_repfactura.TotAbonos}` — mostrado en `saldo1` (`Arial 12pt Bold`, `DecimalPlaces=0`, `FixedSymbol`, `LeadingMinus`) junto a `SALDO:`.
  - **SpecialVarField `PageNofM`:** `Field21` (`Times New Roman 10pt Regular`) en `ReportFooter`.
  - **SpecialVarField `PrintDate`:** `Fechadeimpresión1` (`Arial 8pt Regular`, `LongYear`, `ShortMonth`, `LeadingZeroNumericDay`) junto a `Impreso el:`.
  - `0` `ParameterFields`, `0` `SummaryFields`, `0` `Groups`, `0` `SortFields`, `0` `SQLExpressionFields`.
- **Secciones y elementos gráficos:**
  - `Section1` (`ReportHeader`): `0 mm`, `Suppress = True`, 0 objetos.
  - `Section2` (`PageHeader`): `3240 twips` (`57.15 mm`), `Suppress = False`, **34 objetos** (incluye `Box1` datos cliente, `Box2` cabecera tabla con relleno `Silver`, y dos líneas verticales `Line2` en `L=120` y `Line5` en `L=11160` que nacen en `T=3240` de `PageHeader` y se extienden hasta `Bottom=1484`/`1483` en `ReportFooter` para enmarcar lateralmente todo el detalle).
  - `Section3` (`Detail`): `196 twips` (`3.46 mm`), `Suppress = False`, **6 objetos**.
  - `Section4` (`ReportFooter`): `1680 twips` (`29.63 mm`), `Suppress = False`, **21 objetos** (cajas `Box3`, `Box4` observaciones, `Box5` autorizado + firma `Picture2`, líneas separadoras, totales y nota legal).
  - `Section5` (`PageFooter`): `2640 twips` (`46.57 mm`), `Suppress = True`, 0 objetos.
- **Textos estáticos literales relevantes:**
  - Encabezado emisor (`Text20`, `Futura Bk BT 12pt`, alineado derecha):
    ```text
    Regimen Simplificado
    Calle 40 No 43 - 106 B/quilla
    Cel:
    310 368 1485
    300 742 3239
    E-mail: moradeavilajafeth@yahoo.es
    ```
  - Subtítulo emisor (`Text21`, `Arial Rounded MT Bold 7.5pt`): `"JAFETH MORA DE AVILA NIT. 1007134092-1"`.
  - Título documento (`Text1`, `Times New Roman 11pt Bold`): `"CUENTA DE COBRO No."`.
  - Etiquetas cliente/venta: `"Nombre:"`, `"Codigo:"`, `"Direccion:"`, `"ID ó NIT:"`, `"Ciudad:"`, `"Telefono:"`, `"Fecha:"`, `"Forma pago:"`, `"Vencimiento:"`.
  - Columnas detalle: `"Cod Prod"`, `"Descripcion"`, `"Cant."`, `"Med."`, `"Precio unit"`, `"Valor total"`.
  - Pie y totales: `"SON:"`, `"TOTAL:"`, `"ABONÓ:"`, `"SALDO:"`, `"Observaciones:"`, `"Autorizado"`, `"Impreso el:"`.
  - Nota legal (`Text36`, `Century Gothic 7pt Regular`): `"La presente Cuenta de Cobro se asimila en todos sus efectos legales a una letra de cambio según articulo 774 del codigo de comercio"`.
- **Imágenes embebidas:**
  1. `Picture1` (`Embedding 11`): BMP `841×295 px`, 32 bpp, `992.434 bytes`, SHA-256 `d352493f80bb9e3db335ff2128c4de127f5e737802d46874197e13108c038224` — idéntico logo `"Diseño e Impresión /ESTUDIO GRÁFICO PUBLICITARIO/"` de `rpt_egreso.rpt`. Posición: `L=1440, T=360, W=3840, H=1080 twips` (~67.7 × 19.0 mm).
  2. `Picture2` (`Embedding 9`): BMP `293×168 px`, 24 bpp, `147.894 bytes`, SHA-256 `b00a173840b524c03961348e03a3fbab1609dd4ed81901101d669caaadbd224b` — **firma manuscrita digitalizada** ubicada en `ReportFooter` sobre la etiqueta `"Autorizado"` (`L=5880, T=600, W=2280, H=720 twips`, ~40.2 × 12.7 mm).
- **Fuentes tipográficas usadas (7 familias distintas):** `Arial`, `Arial Narrow`, `Times New Roman`, `Futura Bk BT`, `Arial Rounded MT Bold`, `Calibri`, `Century Gothic`.

#### D. Formato de salida e impresión

- **[Extraído de metadatos binarios `.rpt`]**: `PaperSize = DefaultPaperSize`, `PaperOrientation = Portrait`, `PaperSource = FormSource`, `PrinterDuplex = Default`, `PrinterName = ""`.
  - Área útil: **`11316 × 7789 twips` (`199.60 × 137.39 mm`)**.
  - Márgenes: Izq `10.00 mm` (`567 twips`), Der `6.30 mm` (`357 twips`), Sup `1.99 mm` (`113 twips`), **Inf `140.02 mm` (`7938 twips`)**.
  - Suma total: ancho `215.90 mm` × alto `279.40 mm` (Carta estándar) con la mitad inferior bloqueada por margen para forzar salto de página a **media carta** (~139.4 mm disponibles desde el borde superior). Con `PageHeader` (57.15 mm) + `ReportFooter` (29.63 mm) = 86.78 mm fijos, caben aprox. **14 ítems** de 3.46 mm por página de media carta antes de paginar **[Inferido]**.
- **[No verificable sin muestra PDF / confirmación del usuario]**: Si en el día a día imprimen en papel Carta completa (y cortan la mitad) o en papel físico Media Carta / formato continuo, número de copias requeridas, y cómo se comporta actualmente una cuenta de cobro multipágina (>14 ítems) con la línea vertical `Line2`/`Line5` y `PageNofM` en `ReportFooter`.

#### E. Equivalencia conceptual propuesta (JasperReports/JRXML + REST PDF)

- **Plantilla JRXML (Fase posterior):** `reports/templates/cuenta_cobro.jrxml` (con tamaño de página explícito a definir con el usuario: Media Carta `215.9 × 139.7 mm` o Carta completa con área superior equivalente).
- **Datos y cálculos:**
  - Datos de emisor (nombre, NIT, régimen, dirección, teléfonos, email, nota legal, logo, firma) **parametrizados** desde configuración de empresa en BD/aplicación, no hardcodeados en el JRXML.
  - `total` calculado en backend (`SUM(precio_tot)` en `BigDecimal`) y/o variable Jasper `SUM` consistente; `saldo = total - totalAbonos` calculado en backend y validado.
  - Consulta PostgreSQL parametrizada con `LEFT JOIN` a abonos agregados (`COALESCE(SUM(ab.monto), 0)`) para no perder facturas sin registros en `abonos`.
  - Soportar marca de agua condicional `"ANULADA"` cuando `fact_maestro.estado = 'ANULADA'` (a confirmar con el usuario).
- **Endpoint REST propuesto:** `GET /api/v1/facturas/{numero}/pdf` -> `Content-Type: application/pdf`, `Content-Disposition: inline; filename="cuenta-cobro-{numero}.pdf"`.

---

### 3.3 Reporte 3: `rpt_factura_cont.rpt` — Factura de Venta Contado (HUÉRFANO / INACTIVO)

#### A. Identificación y archivos **[Confirmado en código VB.NET + Extraído de metadatos binarios `.rpt`]**

| Atributo | Valor | Evidencia |
|---|---|---|
| Archivo de diseño | `legacy-vbnet/JafethSoft1.0/rpt_factura_cont.rpt` (`1.146.880 bytes`) | Sistema de archivos |
| Wrapper autogenerado | `rpt_factura_cont.vb` (`5.672 bytes`, 159 líneas, `FullResourceName = "JafethSoft1._2.rpt_factura_cont.rpt"`) | Confirmado en código VB.NET |
| Formulario visor | `frm_rpt_fact_cont.vb` (23 líneas), `frm_rpt_fact_cont.Designer.vb` (62 líneas), `frm_rpt_fact_cont.resx`. Título ventana: `"Imprimir factura"`, `WindowState = Maximized`, `DisplayGroupTree = False` | Confirmado en código VB.NET |
| Creación / Último guardado / Revisión | Creado: **`2008-09-22 18:03:37 UTC`** (mismo timestamp exacto que `rpt_factura.rpt` -> clon original) \| Guardado: `2025-05-31 12:38:02 UTC` \| Revisión: `89` | Extraído de metadatos binarios `.rpt` |
| Estado de invocación | **NO INVOCADO en ningún formulario del proyecto** | Confirmado en código VB.NET |

#### B. Flujo de invocación y anomalía detectada **[Confirmado en código VB.NET + Inferido]**

- `frm_rpt_fact_cont.vb:8-22` ejecuta la misma consulta que `frm_rpt_factura.vb`:
  ```vb
  cmd_select.CommandText = " select * from con_repfactura "
  cmd_select.CommandText &= " where a.numero = " & "'" & numfactura & "'"
  ...
  da_fact.Fill(ds_fact, "factura")
  reporte.SetDataSource(ds_fact.Tables("factura"))
  ```
- **[Inferido]**: Originalmente `frm_facturacion.vb:2200-2206` invocaba `frm_rpt_fact_cont` cuando `txt_fpago.Text = "CONTADO"` y `frm_rpt_factura` para crédito/abonos. Posteriormente el negocio unificó toda impresión en `frm_rpt_factura` (`CUENTA DE COBRO`), cambiando la rama `If` para instanciar también `frm_rpt_factura`, y dejó `frm_rpt_fact_cont` y `rpt_factura_cont.rpt` sin uso en el proyecto.

#### C. Diferencias confirmadas en metadatos binarios `.rpt` frente a `rpt_factura.rpt` **[Extraído de metadatos binarios `.rpt`]**

| Aspecto | `rpt_factura.rpt` (Activo) | `rpt_factura_cont.rpt` (Huérfano) |
|---|---|---|
| Título del documento (`Text1`) | `"CUENTA DE COBRO No."` | `"FACTURA DE VENTA No."` |
| Nota legal (`Text36`) | `"La presente Cuenta de Cobro se asimila..."` | `"La presente factura de venta se asimila..."` |
| Datos de contacto del emisor | `Text20` editable (`Futura Bk BT`, 1 dirección Barranquilla, 2 celulares: `310 368 1485` y `300 742 3239`) | `Picture2` (`Embedding 7`, BMP `322×130` 24bpp, `125.894 bytes`, SHA-256 `0737799e...`) con texto rasterizado: `Regimen Simplificado / Calle 40 No 43-106 B/quilla / Calle 6 No 9-39 Santo Tomas / Cel: 300 742 3239 / E-mail: moradeavilajafeth@yahoo.es` |
| Firma `Autorizado` (`Picture2` en footer) | **Sí** (firma manuscrita `293×168` + caja `Box5` + texto `"Autorizado"`) | **No** |
| Bloque `ABONÓ:` y `SALDO:` en footer | **Sí** (`TotAbonos1`, `saldo1`) | **No** (solo muestra `TOTAL:` = `{#RTotal0}`) |
| `Impreso el:` + `PrintDate` | **Sí** | **No** |
| Campo 19 en esquema embebido | `{con_repfactura.TotAbonos}` (`NumberField`) | **`{con_repfactura.abono}` (`Int32sField`) — INCOMPATIBLE con `jafeth.mdb` actual** |
| Fórmula `{@saldo}` | `{#RTotal0} - {con_repfactura.TotAbonos}` (usada en `saldo1`) | `{#RTotal0} - {con_repfactura.abono}` (definida en DataDefinition, no colocada en secciones) |
| Conexión de diseño embebida | `C:\Users\Jorge Luchetta\...\bin\Debug\jafeth.mdb` | `E:\Users\JORGE\...\bin\jafeth.mdb` |
| Imagen logo principal | `Embedding 11` (BMP `841×295`, mismo SHA-256) | `Embedding 10` (BMP `841×295`, mismo SHA-256) |
| Papel y márgenes | Idénticos (`199.6 × 137.39 mm`, margen inf `140.02 mm`) | Idénticos (`199.6 × 137.39 mm`, margen inf `140.02 mm`) |

#### D. Recomendación conceptual para migración

- **NO migrar `rpt_factura_cont.rpt` por defecto** hasta confirmar con el usuario que efectivamente está obsoleto y descartado. En caso de que el negocio requiera diferenciar en el futuro "Factura de Venta" vs "Cuenta de Cobro" (o formato sin bloque Abono/Saldo para ventas de contado), se recomienda resolverlo mediante un parámetro o variante controlada de la plantilla principal `cuenta_cobro.jrxml`, evitando duplicación de código y divergencia de esquemas.

---

## 4. Riesgos técnicos y dificultades de migración a JasperReports/PDF

| # | Riesgo / Dificultad | Severidad | Evidencia y explicación técnica | Mitigación recomendada (para fases posteriores) |
|---|---|---|---|---|
| 1 | **Sin conversión automática `.rpt` -> `.jrxml`** | Alta | Crystal Reports (`.rpt` OLE2 propietario) y JasperReports (`.jrxml` XML) tienen modelos de bandas, coordenadas (twips vs puntos/px) y motores de fórmulas incompatibles. | Rediseñar manualmente los 2 JRXML activos (`recibo_egreso.jrxml` y `cuenta_cobro.jrxml`) usando las coordenadas exactas extraídas como referencia, y validar visualmente contra PDFs reales del usuario. |
| 2 | **Fuentes tipográficas Windows/comerciales en servidor Linux/JVM** | Alta | `rpt_factura.rpt` utiliza 7 familias (`Futura Bk BT`, `Arial Rounded MT Bold`, `Century Gothic`, `Calibri`, `Arial Narrow`, `Arial`, `Times New Roman`). Ninguna viene instalada por defecto en contenedores Linux OpenJDK; si faltan, JasperReports sustituye por SansSerif/DejaVu y provoca desbordes y cortes de texto. | Empaquetar **JasperReports Font Extensions** (`.jar` con `fonts.xml` + `.ttf`) usando fuentes libres métricamente compatibles (ej. Liberation Sans/Serif, Carlito, Jost/Questrial) o licencias válidas aportadas por el usuario, con aprobación visual previa. |
| 3 | **Layout media carta mediante margen inferior de 140 mm** | Media-Alta | En `rpt_factura.rpt`, el tamaño de hoja es `DefaultPaperSize` (Carta) con `bottomMargin = 140.02 mm`. En generación PDF web, un PDF Carta con la mitad inferior en blanco se ve extraño en pantalla y puede desperdiciar papel o escalar mal al imprimir desde el navegador. | Confirmar con el usuario el papel físico real (¿Carta completa o Media Carta?) y definir el tamaño de página JRXML explícito acorde al uso operativo real. |
| 4 | **Líneas verticales cruzando bandas (`PageHeader` -> `ReportFooter`)** | Media | `Line2` y `Line5` en `rpt_factura.rpt` nacen en `PageHeader` y atraviesan `Detail` hasta `ReportFooter`. En JRXML las líneas no cruzan bandas directamente. | Modelar el recuadro de tabla con bordes izquierdo/derecho en los elementos de `detail` (o `frame` con `stretchType="ContainerHeight"`) o en banda `background` si el alto de tabla es fijo. |
| 5 | **Incompatibilidad SQL Jet (`where a.numero =`) e inyección SQL** | Alta | `frm_rpt_factura.vb` filtra `con_repfactura` usando alias interno `a.numero` (inválido en PostgreSQL) y concatena `numfactura` en texto plano. | Reemplazar por consultas SQL/JPA parametrizadas explícitas sobre tablas normalizadas en PostgreSQL (`WHERE fm.numero = :numero`). |
| 6 | **`INNER JOIN` con `con_abonos` en `con_repfactura`** | Alta | Si en PostgreSQL existe una factura sin filas en `abonos`, un `INNER JOIN` retornaría 0 registros e impediría generar el PDF. | Usar `LEFT JOIN` contra la agregación de abonos con `COALESCE(SUM(ab.monto), 0)` y verificar en migración de datos si todas las facturas históricas tienen registro en `Abonos`. |
| 7 | **Impresión de documentos ANULADOS sin indicación visual** | Alta | Ni `rpt_egreso.rpt` ni `rpt_factura.rpt` imprimen el campo `estado` ni una marca de agua, aunque los formularios permiten pulsar `Imprimir` tras consultar un recibo o factura en estado `ANULADO`/`ANULADA`. | Definir regla con el usuario: o bloquear descarga de PDF de documentos anulados, o estampar marca de agua diagonal `"ANULADO"` / `"ANULADA"` de forma obligatoria en JRXML. |
| 8 | **Datos fiscales/comerciales hardcodeados y posiblemente desactualizados** | Media-Alta | NIT, direcciones, teléfonos, correo, texto `"Regimen Simplificado"` (terminología derogada en Colombia, hoy `"No responsable de IVA"`) y leyenda legal Art. 774 están fijos en el `.rpt`. | Extraer datos del emisor a una tabla de configuración de empresa (`configuracion_empresa`) y pasarlos como parámetros tipados al JRXML; validar textos legales vigentes con el usuario. |
| 9 | **Truncamiento de texto por `CanGrow = False`** | Media | Todos los campos (`descripcion`, `concepto`, `son`, `letras`, `observaciones`) tienen `CanGrow = False` en Crystal Reports. | Evaluar activar ajuste de alto dinámico (`StretchHeight`) en campos de texto largo en JRXML, verificando que no rompa el encuadre en media hoja. |
| 10 | **Imágenes BMP sin compresión (~1 MB por archivo)** | Baja | Los logos y firmas incrustados en los `.rpt` pesan ~1 MB en formato BMP sin compresión, lo que inflaría innecesariamente cada PDF generado. | Convertir/solicitar logo y firma en PNG optimizado (o SVG/PNG de alta resolución con transparencia) para generar PDFs livianos (<100 KB). |
| 11 | **Estado global no thread-safe (`numfactura`)** | Media (resuelto por diseño web) | En VB.NET los visores leen la variable global mutable `mdl_principal.numfactura`. | En backend Spring Boot, cada petición HTTP recibe `{numero}` como parámetro de ruta/consulta de forma stateless, con autorización validada en backend. |
| 12 | **Inconsistencia `rpt_factura_cont.rpt` (`abono` vs `TotAbonos`)** | Baja (si se descarta) | El reporte huérfano referencia una columna inexistente en `con_repfactura`. | Confirmar descarte definitivo con el usuario antes de Fase 2. |

---

## 5. Información no verificable e insumos requeridos al usuario

Aunque la lectura sobre copias en el motor Crystal Reports 10.5 permitió verificar coordenadas, fuentes, fórmulas, textos fijos e imágenes embebidas, **los siguientes puntos son NO verificables desde los binarios y requieren confirmación e insumos del usuario antes de diseñar los JRXML**:

### 5.1 Insumos documentales y gráficos solicitados
1. **Muestras PDF o escaneos reales de impresión actual (al menos 2 por reporte activo):**
   - `rpt_factura.rpt` (`CUENTA DE COBRO`): una con pocos ítems (1–5 líneas) y, si aplica, una con muchos ítems (>14 líneas, para validar salto de página) y con abonos parciales (`ABONÓ` > 0 y `SALDO` > 0).
   - `rpt_egreso.rpt` (`RECIBO DE CAJA`): una muestra reciente impresa desde el sistema en producción.
2. **Logo corporativo oficial vigente:** confirmar si el logo embebido extraído (`"Diseño e Impresión /ESTUDIO GRÁFICO PUBLICITARIO/"`) sigue vigente y, de ser posible, proveer el archivo original en alta resolución (PNG/SVG).
3. **Firma digitalizada `"Autorizado"`:** confirmar si se debe conservar la firma manuscrita actualmente embebida en `rpt_factura.rpt` y, en caso afirmativo, entregar la imagen oficial autorizada (o confirmar si puede reutilizarse la extraída del reporte original).

### 5.2 Preguntas funcionales y operativas abiertas
1. **Descarte de `rpt_factura_cont.rpt`:** Confirmar si `rpt_factura_cont.rpt` (`FACTURA DE VENTA No.`) está definitivamente fuera de uso y puede excluirse de la migración, o si existe algún caso donde deba reactivarse.
2. **Papel físico e impresoras en operación:**
   - ¿`rpt_factura` (`CUENTA DE COBRO`) se imprime actualmente en **hoja Carta completa** (dejando la mitad inferior en blanco o recortándola) o en **papel físico Media Carta / formato continuo**?
   - ¿`rpt_egreso` (`RECIBO DE CAJA`) se imprime en hoja Carta, media carta o tirilla?
   - ¿Se imprime 1 copia o múltiples copias (ej. Original / Copia) en una misma hoja o en páginas separadas?
3. **Vigencia de datos del emisor y textos legales:**
   - Confirmar razón social/nombre (`JAFETH MORA DE AVILA`), `NIT. 1007134092-1`, dirección (`Calle 40 No 43 - 106 B/quilla` — confirmar si la sede de `Santo Tomas` que aparece solo en `rpt_factura_cont` ya no aplica), teléfonos (`310 368 1485`, `300 742 3239`) y correo (`moradeavilajafeth@yahoo.es`).
   - Confirmar si se mantiene `"Regimen Simplificado"`, `"CUENTA DE COBRO No."` y la leyenda del `"articulo 774 del codigo de comercio"`, o si desean actualizarlos a la normativa vigente (ej. `"No responsable de IVA"`).
4. **Formato de moneda y fechas en los PDFs:**
   - Confirmar formato esperado en Colombia (`es-CO`): ej. `$ 1.250.000` (sin decimales, punto de miles) y formato de fecha (`dd/MM/yyyy` o fecha larga como `"15 de junio de 2025"`).
5. **Comportamiento para documentos ANULADOS:**
   - Cuando una factura o recibo de caja menor esté `ANULADA`/`ANULADO`, ¿debe permitirse generar el PDF con marca de agua `"ANULADO"` o bloquearse la impresión?
6. **Reportes nuevos / comentados fuera del alcance actual:**
   - Confirmar que los reportes comentados e inexistentes en VB.NET (`frm_rpt_ventas_cli`, `frm_reportes`) y las consultas de solo pantalla (`frm_diario`, `frm_saldos`, `frm_ventascliente`) **no** requieren reporte PDF en el MVP de paridad funcional (o si alguno se priorizará como mejora posterior).
