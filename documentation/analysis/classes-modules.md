# Estructura de la Solución, Clases, Módulos y Mapa de Navegación (`JafethSoft1.0`)

> **Fuente:** Análisis estático de solo lectura sobre `legacy-vbnet/`.

---

## 1. Estructura Completa de la Solución

### 1.1 Archivo de Solución (`legacy-vbnet/JafethSoft1.0.sln`)
- **Formato:** Visual Studio Solution File `Format Version 10.00` (`# Visual Studio 2008`) — **Confirmado** (`JafethSoft1.0.sln:2-3`).
- **Proyectos declarados:**
  1. `JafethSoft1.0` (`JafethSoft1.0\JafethSoft1.0.vbproj`, GUID `{B0681543-34AD-4F47-9D61-E3EA99E3F2BA}`) — **Presente y analizado**.
  2. `Setup` (`Setup\Setup.vdproj`, GUID `{E68E7C5D-BB04-4EFD-81FA-E65FF4AD3746}`) — **Ausente en `legacy-vbnet/`** (proyecto instalador Visual Studio Deployment no incluido en la copia recibida; no afecta al análisis funcional ni a la migración web).
- **Configuraciones de solución:** `Debug|Any CPU` y `Release|Any CPU` (`JafethSoft1.0.sln:10-11`).

### 1.2 Archivo de Proyecto (`legacy-vbnet/JafethSoft1.0/JafethSoft1.0.vbproj`)
- **Herramienta / Framework:** MSBuild `ToolsVersion="3.5"`, `TargetFrameworkVersion="v3.5"`, `ProductVersion="9.0.21022"` (`JafethSoft1.0.vbproj:2, 6, 15`).
- **Identidad de salida:**
  - `OutputType`: `WinExe` (`JafethSoft1.0.vbproj:9`).
  - `StartupObject`: `Sub Main` (`JafethSoft1.0.vbproj:10`).
  - `MyType`: `WindowsFormsWithCustomSubMain` (`JafethSoft1.0.vbproj:14`).
  - `RootNamespace`: `JafethSoft1._2` (`JafethSoft1.0.vbproj:11`).
  - `AssemblyName`: `JafethSoft1.2` (`JafethSoft1.0.vbproj:12`), `ApplicationVersion`: `1.2.0.0` (línea 38), mientras `AssemblyInfo.vb:11,14,34-35` conserva `JafethSoft1.0` y versión `1.0.0.0` con copyright `2017` — **Confirmado**.
  - `PlatformTarget`: **`x86`** tanto en Debug como en Release (`JafethSoft1.0.vbproj:50, 60`), obligatorio por el driver Microsoft Jet 4.0 OLEDB (32 bits).
- **Opciones del compilador VB.NET (`JafethSoft1.0.vbproj:16-19`):**
  - `OptionExplicit = On`
  - `OptionCompare = Binary`
  - `OptionStrict = Off` (permite conversiones implícitas y late binding, origen de múltiples riesgos de tipo en tiempo de ejecución)
  - `OptionInfer = On`
- **Publicación ClickOnce:** `GenerateManifests = true`, `SignManifests = false`, certificado referenciado `JafethSoft1.0_TemporaryKey.pfx` (no presente en la carpeta).
- **Icono:** `diamondg.ico`.

### 1.3 Archivos `My Project/*` y `.vbproj.user`
- **`My Project/Application.myapp`:** `<MySubMain>false</MySubMain>`, `<MainForm>Form1</MainForm>` (no usado porque `StartupObject = Sub Main` y `MyType = WindowsFormsWithCustomSubMain`).
- **`My Project/Application.Designer.vb`:** Archivo autogenerado vacío (solo `Option Strict On` / `Option Explicit On`).
- **`My Project/AssemblyInfo.vb`:** `AssemblyTitle("JafethSoft1.0")`, `AssemblyProduct("JafethSoft1.0")`, `AssemblyCopyright("Copyright ©  2017")`, `ComVisible(False)`, `AssemblyVersion("1.0.0.0")`.
- **`My Project/Resources.resx` / `Resources.Designer.vb`:** Sin recursos de usuario explícitos definidos en `Resources.Designer.vb` (los iconos/imágenes de botones y fondos viven en cada `<form>.resx`).
- **`My Project/Settings.settings` / `Settings.Designer.vb`:** Vacío (sin settings configurados; la configuración externa se limita a `ruta.ini`).
- **`JafethSoft1.0.vbproj.user`:** Define `<ReferencePath>C:\Program Files (x86)\Business Objects\Common\2.8\managed\</ReferencePath>` y `<FallbackCulture>es-ES</FallbackCulture>`.

### 1.4 Archivo de Configuración Externa (`ruta.ini`)
- **Confirmado:** Existen **dos** archivos `ruta.ini` en `legacy-vbnet/`:
  1. `legacy-vbnet/ruta.ini` (línea 1): `C:\Program Files (x86)\JLSoft\JafethSoft`
  2. `legacy-vbnet/JafethSoft1.0/bin/Debug/ruta.ini` (línea 1): `C:\Users\Jorge L\Desktop\Jafed31-05-2025\JafethSoft1.0\bin\Debug`
- **Uso en código (`mdo_principal.vb:35-39`):** `Sub main()` abre `"ruta.ini"` desde el directorio de trabajo actual, lee la primera línea en `rutareal` y arma la cadena de conexión `provider=microsoft.jet.oledb.4.0;data source=<rutareal>\jafeth.mdb`.

### 1.5 Clases Generadas de Reportes Crystal Reports
- `rpt_factura.vb` → `Public Class rpt_factura Inherits ReportClass` (recurso `JafethSoft1._2.rpt_factura.rpt`).
- `rpt_factura_cont.vb` → `Public Class rpt_factura_cont Inherits ReportClass` (recurso `JafethSoft1._2.rpt_factura_cont.rpt`).
- `rpt_egreso.vb` → `Public Class rpt_egreso Inherits ReportClass` (recurso `JafethSoft1._2.rpt_egreso.rpt`).
- Los 3 son wrappers autogenerados por `CrystalDecisions.VSDesigner.CodeGen.ReportCodeGenerator` sin lógica personalizada.

### 1.6 Evidencia de Evolución Histórica del Proyecto (Inferido con alta evidencia)
- **9 formularios** (`frm_clientes`, `frm_consultas`, `frm_controlacceso`, `frm_esc`, `frm_facturacion`, `frm_productos`, `frm_rpt_factura`, `frm_usuario`, `frm_ventascliente`) tienen el código de diseñador embebido en `#Region " Código generado por el Diseñador de Windows Forms "` y codificación **Windows-1252**, característico de un proyecto creado originalmente en **Visual Studio .NET 2002/2003** y migrado a VS 2008.
- **9 formularios** (`frm_abonos`, `frm_cajamenor`, `frm_diario`, `frm_ingresos`, `frm_presentacion`, `frm_proveedores`, `frm_rpt_egreso`, `frm_rpt_fact_cont`, `frm_saldos`) usan clases parciales con archivo `.Designer.vb` separado y UTF-8, añadidos posteriormente en VS 2005/2008 (hay fechas quemadas de diseño de 2012 y 2014 en `frm_diario.Designer.vb:113` y `frm_cajamenor.Designer.vb:83`).

---

## 2. Análisis de `Class1.vb`

- **Archivo:** `legacy-vbnet/JafethSoft1.0/Class1.vb` (104 líneas).
- **Propósito (Confirmado):** Proveer una animación de transparencia (*fade-in* al mostrar el formulario y *fade-out* al cerrarlo) mediante un temporizador multihilo (`System.Threading.Timer`).
- **Único consumidor confirmado:** `frm_presentacion.vb:13-15` (`oClass.Comenzar(Me, 0.97, 80)`).
- **Miembros y comportamiento (Confirmado):**
  - Campos privados: `tmr As System.Threading.Timer`, `WithEvents mForm As Form`, `mAccion As Boolean` (`True` = Fade-In, `False` = Fade-Out), `mIntervalo As Integer`, `mMaxTransparencia As Single`.
  - `Comenzar(frm, MaxTransparencia=1, Intervalo=50)` (líneas 39-49): enlaza el formulario y fija `Opacity = 0`.
  - `mForm_Load` (líneas 74-78): reafirma `Opacity = 0`.
  - `mForm_Shown` (líneas 81-84): inicia `aplicar_Fade(True)`.
  - `mform_FormClosing` (líneas 87-96): si `Opacity <> 0`, cancela el cierre (`e.Cancel = True`) e inicia `aplicar_Fade(False)`.
  - `TimerEvent` (líneas 67-71): desde hilo de ThreadPool invoca `mForm.BeginInvoke(New deleg_Valor(AddressOf Transparencia), 0.08)` para actualizar UI de forma segura.
  - `Transparencia(x)` (líneas 17-36): incrementa/decrementa `Opacity` en pasos de `0.08`; al alcanzar `>= mMaxTransparencia` libera el timer; al alcanzar `<= 0` cierra el formulario (`mForm.Close()`) y libera el timer.
- **Implicación para la migración:** Efecto puramente estético de escritorio; **no requiere migración** (en web se resuelve con transiciones CSS estándar si se desea).

---

## 3. Análisis de `mdo_principal.vb` (`Module mdl_principal`)

- **Archivo:** `legacy-vbnet/JafethSoft1.0/mdo_principal.vb` (65 líneas).
- **Nota de nomenclatura (Confirmado):** El archivo se llama `mdo_principal.vb` pero el módulo se declara como `Module mdl_principal` (línea 3).

### 3.1 Inventario de Variables Globales Compartidas

| Variable | Tipo | Línea | Escrita en | Leída en | Observaciones |
|---|---|---|---|---|---|
| `enlacebase` | `BindingManagerBase` | 4 | `frm_clientes`, `frm_productos`, `frm_proveedores` | Los mismos + `frm_usuario:442` | Estado global mutable de navegación de registros; riesgo si dos formularios maestros se abren anidados (ej. `frm_productos` abre `frm_proveedores` y **sobrescribe** `enlacebase`). |
| `conexion` | `OleDbConnection` | 5 | `mdl_principal.main` | Todos los formularios con BD | **Única conexión compartida globalmente** que cada formulario abre y cierra manualmente. |
| `cmd_select` | `OleDbCommand` | 6 | Todos los formularios con lectura | Todos los formularios con lectura | Comando SQL compartido globalmente. |
| `cmd_update` | `OleDbCommand` | 7 | `frm_usuario`, `frm_clientes`, `frm_productos`, `frm_proveedores`, `frm_facturacion`, `frm_cajamenor` | Los mismos | Comando UPDATE global. |
| `cmd_insert` | `OleDbCommand` | 8 | `frm_usuario`, `frm_clientes`, `frm_productos`, `frm_proveedores`, `frm_ingresos`, `frm_facturacion`, `frm_abonos`, `frm_cajamenor` | Los mismos | Comando INSERT global. |
| `cmd_delete` | `OleDbCommand` | 9 | `frm_usuario`, `frm_clientes`, `frm_productos`, `frm_proveedores` | Los mismos | Comando DELETE global. |
| `ds_datos` | `DataSet` | 10 | `frm_usuario`, `frm_clientes`, `frm_productos`, `frm_proveedores`, `frm_ingresos`, `frm_facturacion`, `frm_abonos`, `frm_saldos`, `frm_ventascliente` | Los mismos | `DataSet` global compartido donde cada pantalla crea/limpia tablas por nombre (`tbl_clientes`, `tbl_prod`, `grid`, etc.). |
| `dr_buscar` | `OleDbDataReader` | 11 | `frm_usuario`, `frm_clientes`, `frm_productos`, `frm_proveedores`, `frm_ingresos`, `frm_facturacion`, `frm_abonos`, `frm_cajamenor` | Los mismos | `DataReader` global. |
| `dr_usuario` | `OleDbDataReader` | 15 | `frm_controlacceso` | `frm_controlacceso` | Solo usado en login. |
| `swclave` | `Boolean` (`True`) | 12 | `frm_esc:415`, `frm_controlacceso:234,249` | `frm_esc:412` | Controla que el login aparezca una sola vez al activar `frm_esc`. |
| `swentro` | `Boolean` (`False`) | 13 | `frm_controlacceso:235,250` | `frm_esc:417` | Indica si el login fue exitoso. |
| `perfil` | `String` | 14 | `frm_controlacceso:213` | `frm_usuario:461,539` | Código de perfil del usuario (`"01"` = administrador). **Solo se valida en `frm_usuario`.** |
| `codusuarioact` | `String` | 14 | `frm_controlacceso:251` | `frm_usuario:534`, `frm_ingresos:351`, `frm_facturacion:2169` | Código del usuario autenticado (usado como auditoría en `movimientos` y para evitar auto-eliminación). |
| `usuario` | `String` | 16 | `frm_controlacceso:211` | `frm_esc:403` (antes del login!), `frm_ingresos:93` | Nombre del usuario autenticado. |
| `numfactura` | `String` | 14 | `frm_facturacion:2199`, `frm_abonos:173`, `frm_saldos:79`, `frm_ventascliente:587`, `frm_cajamenor:630` | `frm_rpt_factura:80`, `frm_rpt_fact_cont:11`, `frm_rpt_egreso:10` | Parámetro global para pasar el número de factura (o recibo de egreso en caja menor) a los visores de reportes. |
| `codigobuscado` | `String` | 16 | `frm_consultas:228,259` | `frm_clientes`, `frm_proveedores`, `frm_productos`, `frm_ingresos`, `frm_facturacion` | Valor retornado por el modal `frm_consultas`. |
| `campocod`, `campotxt`, `nombretabla` | `String` | 17 | Formularios que invocan `frm_consultas` | `frm_consultas:199-201,238-257` | Parámetros de entrada para configurar la consulta dinámica en `frm_consultas`. |
| `codusu` | `String` | 16 | `frm_usuario:514` | **Ninguno** | Preparado para `frm_confcont` (comentado). |
| `ok` | `Boolean` | 19 | **Ninguno** (siempre `False`) | `frm_usuario:517` | **Bug:** al no asignarse nunca a `True`, impide modificar usuarios. |
| `fecha1`, `fecha2`, `cliente`, `swcli` | `String` / `Boolean` | 18-19 | `frm_ventascliente:591-598` | **Ninguno** | Preparados para `frm_rpt_ventas_cli` (comentado). |
| `prod`, `vendedor`, `IMP`, `swanul` | `String` / `Boolean` | 18-20 | **Ninguno** | **Ninguno** | Variables globales muertas (no usadas). |
| `rutareal`, `filenumber` | `String` / `Integer` | 21-22 | `mdl_principal.main` | `mdl_principal.main` | Ruta de la carpeta de `jafeth.mdb` leída desde `ruta.ini`. |

### 3.2 Procedimientos y Funciones de `mdl_principal`

1. **`encrip(ByVal tex As String)`** (`mdo_principal.vb:23-32`) — **Confirmado:**
   - Cifrado por desplazamiento ASCII trivial (César fijo): recorre cada carácter `i = 1..Len(tex)`, obtiene `a = Asc(Mid(tex, i, 1))`, suma `b = 127 + a`, convierte a carácter Unicode con `ChrW(b)` y concatena.
   - Sin tipo de retorno explícito (`Object` implícito por `Option Strict Off`).
   - Completamente reversible (`Chr(AscW(c) - 127)`), determinista, sin salt, sensible a la página de códigos ANSI de Windows (`Asc` usa la codificación del SO, usualmente Windows-1252).
2. **`Sub main()`** (`mdo_principal.vb:34-50`) — **Confirmado:**
   - Abre `"ruta.ini"` mediante `FileOpen`/`Input`/`FileClose` (sin `Try/Catch`; falla de inmediato si `ruta.ini` no existe en el directorio de trabajo).
   - Construye `conexion.ConnectionString = "provider=microsoft.jet.oledb.4.0;data source=" & rutareal & "\jafeth.mdb"`.
   - Asigna `conexion` a `cmd_select`, `cmd_insert`, `cmd_update`, `cmd_delete`.
   - Muestra secuencialmente `frm_presentacion.ShowDialog()` y luego `frm_esc.ShowDialog()`.
3. **`saltar(ByVal tecla As Integer) As Boolean`** (`mdo_principal.vb:52-64`) — **Confirmado:**
   - Emula navegación por teclado tipo terminal: `Enter` y `Down` envían `{tab}` vía `SendKeys.Send`; `Up` envía `+{tab}`.

---

## 4. Mapa de Navegación y Dependencias

```mermaid
flowchart TD
    Main["Sub main() (mdo_principal.vb)"] --> Splash["frm_presentacion"]
    Splash --> Class1["Class1 (Fade Timer)"]
    Main --> Esc["frm_esc (Menú Principal)"]
    Esc -->|"Activated (swclave=True)"| Login["frm_controlseguridad (frm_controlacceso.vb)"]

    Esc -->|"Menú / Btn1"| Fact["frm_facturacion"]
    Esc -->|"Menú / Btn2"| Ing["frm_ingresos"]
    Esc -->|"Menú / Btn3"| Prod["frm_productos"]
    Esc -->|"Menú / Btn4"| Cli["frm_clientes"]
    Esc -->|"Menú / Btn5"| Usu["frm_usuario"]
    Esc -->|"Menú / Btn6"| Prov["frm_proveedores"]
    Esc -->|"Btn7"| Abon["frm_abonos"]
    Esc -->|"btn_cajamenor"| Caja["frm_cajamenor"]
    Esc -->|"Btn8"| Diario["frm_diario"]
    Esc -->|"Btn9"| VCli["frm_ventascliente"]
    Esc -->|"Btn10"| Saldos["frm_saldos"]

    Fact -->|"btn_exacli"| Cli
    Fact -->|"btn_prod"| Prod
    Fact -->|"btn_existen"| Ing
    Fact -->|"btn_conscli / btn_exaprod"| Cons["frm_consultas"]
    Fact -->|"btn_imprimir"| RptFact["frm_rpt_factura"]

    Ing -->|"btn_abrirprod"| Prod
    Ing -->|"btn_consprod"| Cons

    Prod -->|"btn_abrirprovee"| Prov
    Prod -->|"btn_consultar"| Cons

    Cli -->|"btn_consultar"| Cons
    Prov -->|"btn_consultar"| Cons

    Abon -->|"btn_abrirprovee"| RptFact
    Saldos -->|"btn_imprimir"| RptFact
    VCli -->|"btn_imprimir"| RptFact
    Caja -->|"btn_imprimir"| RptEgr["frm_rpt_egreso"]

    RptFact --> CR1["rpt_factura.rpt"]
    RptEgr --> CR2["rpt_egreso.rpt"]
    DeadRpt["frm_rpt_fact_cont (NO INVOCADO)"] --> CR3["rpt_factura_cont.rpt"]
```

### 4.1 Formularios Referenciados en Comentarios pero Inexistentes en la Solución (Confirmado)
| Nombre comentado | Ubicación de referencia | Propósito inferido |
|---|---|---|
| `frm_reportes` | `frm_esc.vb:444-445` (`ConsultasToolStripMenuItem_Click`) | Menú de reportes/consultas generales que nunca se incorporó o se eliminó. |
| `frm_confcont` | `frm_usuario.vb:515-516` (`btn_modificar_Click`) | Diálogo de confirmación de contraseña actual antes de editar un usuario (su ausencia dejó `ok = False` permanentemente). |
| `frm_transportadoras` | `frm_ingresos.vb:133-134` (`btn_abrirtrans_Click`) | CRUD de catálogo `transportadoras` (actualmente no existe pantalla para crear transportadoras en el sistema). |
| `frm_rpt_ventas_cli` | `frm_ventascliente.vb:599-600` (`btn_imprimir_Click_1`) | Reporte consolidado de ventas por cliente en rango de fechas. |

### 4.2 Riesgo de Acoplamiento en Ventanas Anidadas (Confirmado)
Debido a que `conexion`, `cmd_*`, `ds_datos`, `dr_buscar` y `enlacebase` son variables globales compartidas en `mdl_principal`:
- Abrir `frm_proveedores` desde `frm_productos` (`frm_productos.vb:727`) sobrescribe la variable global `enlacebase`. Si el usuario estaba navegando en `frm_productos` con los botones Primero/Siguiente y luego entra a `frm_proveedores`, al regresar `enlacebase` apunta al `BindingContext` de `frm_proveedores` (ya destruido) y `ResumeBinding()` / `Position` en `frm_productos` puede fallar.
- Mismo riesgo al abrir `frm_clientes`, `frm_productos` o `frm_ingresos` desde `frm_facturacion` (comparten además la tabla `"grid"` dentro del `DataSet` global `ds_datos` en `frm_facturacion.vb:1254` y `frm_ingresos.vb:68`).
