# Dependencias Técnicas y Matriz de Riesgos (`JafethSoft1.0`)

> **Fuente:** Inspección de `JafethSoft1.0.sln`, `JafethSoft1.0.vbproj`, `JafethSoft1.0.vbproj.user`, `bin/Debug/JafethSoft1.2.exe.manifest`, `ruta.ini` y los 20 archivos fuente `.vb` de `legacy-vbnet/JafethSoft1.0/`.

---

## 1. Plataforma y Configuración de Compilación (Confirmado)

| Propiedad | Valor confirmado | Evidencia |
|---|---|---|
| IDE / Formato solución | Visual Studio 2008 (Solution Format 10.00) | `legacy-vbnet/JafethSoft1.0.sln:2-3` |
| MSBuild / Framework | ToolsVersion `3.5`, .NET Framework `v3.5` (CLR `2.0.50727`) | `JafethSoft1.0.vbproj:2,15`; `JafethSoft1.2.exe.manifest:42` |
| Arquitectura objetivo | **`x86` (32 bits obligatoria)** en Debug y Release | `JafethSoft1.0.vbproj:50,60` |
| Tipo de salida | `WinExe` (`JafethSoft1.2.exe`), `StartupObject = Sub Main` | `JafethSoft1.0.vbproj:9-12,14` |
| Reglas compilador | `OptionExplicit=On`, `OptionCompare=Binary`, **`OptionStrict=Off`**, `OptionInfer=On` | `JafethSoft1.0.vbproj:16-19` |
| Despliegue original | ClickOnce (`GenerateManifests=true`, `SignManifests=false`) + proyecto `Setup\Setup.vdproj` (no incluido en copia) | `JafethSoft1.0.vbproj:23-40`; `JafethSoft1.0.sln:6` |
| Cultura de respaldo | `es-ES` (recursos satélite Crystal en carpeta `es\`) | `JafethSoft1.0.vbproj.user:13`; `JafethSoft1.2.exe.manifest:61-106` |

---

## 2. Inventario de Referencias y Ensamblados (`JafethSoft1.0.vbproj:62-90`)

### 2.1 Ensamblados .NET Framework Base (Confirmado)
- `System`
- `System.Configuration`
- `System.Data` (usado para `DataSet`, `DataTable`, `System.Data.OleDb`)
- `System.Data.DataSetExtensions` (.NET 3.5)
- `System.Core` (.NET 3.5)
- `System.Deployment`
- `System.Drawing`
- `System.Windows.Forms`
- `System.Xml` y `System.Xml.Linq` (.NET 3.5)
- `System.Web` y `System.Web.Services` (`v2.0.0.0`, con `HintPath` absoluto a `C:\WINDOWS\assembly\GAC_MSIL\System.Web.Services\2.0.0.0__b03f5f7f11d50a3a\System.Web.Services.dll`, líneas 74-78). **Confirmado:** No hay llamadas HTTP, SOAP ni ASP.NET en el código fuente; estas dos referencias son dependencias transitivas estándar exigidas por Crystal Reports for VS 2008.

### 2.2 Crystal Reports for Visual Studio 2008 (Confirmado)
Se referencian 6 ensamblados de versión **`10.5.3700.0`** (`PublicKeyToken=692fbea5521e1304`), con ruta de desarrollador en `JafethSoft1.0.vbproj.user:3` (`C:\Program Files (x86)\Business Objects\Common\2.8\managed\`):
- `CrystalDecisions.CrystalReports.Engine`
- `CrystalDecisions.Enterprise.Framework`
- `CrystalDecisions.Enterprise.InfoStore`
- `CrystalDecisions.ReportSource`
- `CrystalDecisions.Shared`
- `CrystalDecisions.Windows.Forms` (control `CrystalReportViewer` en `frm_rpt_factura`, `frm_rpt_fact_cont`, `frm_rpt_egreso`)

### 2.3 Controles de Terceros, COM, APIs Externas o Hardware (Confirmado)
- **Controles UI de terceros:** **NINGUNO** fuera de `CrystalDecisions.Windows.Forms.CrystalReportViewer`. Todas las pantallas usan controles estándar de `System.Windows.Forms` (incluyendo el control heredado `DataGrid` de .NET 1.x en 7 formularios).
- **Llamadas Win32 P/Invoke (`Declare` / `DllImport`), ActiveX/OCX, COM directos:** **NINGUNO** en el código VB.NET.
- **APIs externas, web services, correo SMTP, facturación electrónica, lectores/impresoras fiscales/POS directos:** **NINGUNO** en el código fuente. Toda la impresión pasa exclusivamente por el visor interactivo `CrystalReportViewer`.

---

## 3. Dependencias de Datos, Configuración y Sistema Operativo

### 3.1 Motor Microsoft Access / Jet 4.0 OLEDB (Confirmado)
- **Cadena de conexión (`mdo_principal.vb:39`):**
  ```vb
  conexion.ConnectionString = "provider=microsoft.jet.oledb.4.0;data source=" & rutareal & "\jafeth.mdb"
  ```
- **Implicaciones técnicas:**
  - Requiere motor Microsoft Jet 4.0 OLEDB (solo disponible en Windows 32 bits, motivo del `PlatformTarget=x86`).
  - Utiliza SQL dialecto Access/Jet en texto plano: funciones `val(...)`, `datevalue(...)`, comodines `%` (OLEDB ANSI), alias implícitos en vistas (`con_repfactura` usa `WHERE a.numero = ...`).
  - **Objetos de BD referenciados en código VB.NET (Confirmado):**
    - **Tablas (10):** `tbl_usuarios`, `tbl_perfiles`, `clientes`, `proveedores`, `productos`, `transportadoras`, `movimientos`, `grid_ingresos`, `fact_maestro`, `fact_detalle`, `Abonos`, `cajamenor` → **12 tablas** en total. *(Nota: `vendedores` aparece solo en código comentado en `frm_facturacion.vb:1843`.)*
    - **Consultas/Vistas guardadas en Access (10):** `con_consecutivo`, `con_movi`, `con_griding`, `con_maestroFact`, `con_existencia` (comentado en llamadas), `con_abonos`, `con_detabonos`, `con_deben`, `con_adia`, `con_saldos`, `con_repfactura` → **11 consultas/vistas** en total (10 activas + `con_existencia` en método no invocado).

### 3.2 Archivo Externo `ruta.ini` y E/S Legada VB6 (Confirmado)
- `mdo_principal.vb:35-38` usa `FreeFile()`, `FileOpen(filenumber, "ruta.ini", OpenMode.Input)`, `Input(...)`, `FileClose(...)` buscando `ruta.ini` de forma relativa al directorio de trabajo actual.
- En `legacy-vbnet/` existen dos copias con rutas de máquina distintas (`C:\Program Files (x86)\JLSoft\JafethSoft` en raíz y `C:\Users\Jorge L\Desktop\Jafed31-05-2025\JafethSoft1.0\bin\Debug` en `bin/Debug/`).

### 3.3 Dependencias del Entorno Windows (Confirmado)
- **`SendKeys.Send`** (`mdo_principal.vb:55,58,61`): envía `{tab}` y `+{tab}` al sistema operativo Windows en `saltar()`. En entornos modernos/web es irrelevante; la navegación con Enter/Tab se maneja nativamente en React/HTML.
- **Formato regional del sistema operativo (Locale Windows):**
  - `Format(CDec(...), "C")` (`frm_facturacion`, `frm_abonos`, `frm_saldos`, `frm_diario`, `frm_ventascliente`) depende de la configuración regional de moneda del equipo Windows.
  - `Now`, `Today`, `DateTimePicker.Value.ToString` insertados como cadenas en SQL (`'" & Now & "'`) y evaluados por `datevalue('...')` dependen críticamente de que el formato de fecha de Windows (`dd/MM/yyyy` vs `MM/dd/yyyy`) coincida con el esperado por Microsoft Jet.
  - `Val(...)` (función VB6) siempre espera punto decimal `.` y trunca al primer carácter no numérico (por ejemplo, `Val("$ 100.000")` devuelve `0`!).
  - `Asc(...)` en `encrip()` depende de la página de códigos ANSI local (Windows-1252).
- **Codificación mixta de archivos fuente (Confirmado):** 10 archivos `.vb` están en Windows-1252 y el resto en UTF-8.

---

## 4. Matriz de Riesgos Técnicos y de Seguridad

| ID | Categoría | Severidad | Descripción y Evidencia Confirmada | Recomendación en Migración Web (Java + React + PostgreSQL) |
|---|---|---|---|---|
| RSK-01 | Seguridad / SQL Injection | **Crítica** | **100% de las consultas SQL** se construyen concatenando directamente `TextBox.Text`, `InputBox` y variables globales (ej. `frm_controlacceso.vb:206`, `frm_consultas.vb:199-201`, `frm_facturacion.vb:2079-2175`, `frm_usuario.vb:476-495`, `frm_cajamenor.vb:590-597`). Incluso una comilla simple `'` en un nombre de cliente o concepto rompe el SQL. | Uso estricto de JPA/Hibernate y consultas parametrizadas (`PreparedStatement` / JPQL / Criteria) en Spring Boot; prohibición de SQL dinámico concatenado. |
| RSK-02 | Seguridad / Contraseñas | **Crítica** | `encrip()` (`mdo_principal.vb:23-32`) aplica un desplazamiento fijo `ChrW(127 + Asc(c))`, trivialmente reversible, sin salt ni hash. Además `frm_usuario.vb:571` carga la clave cifrada en el control de contraseña al consultar. | Migrar contraseñas a **BCrypt** (o Argon2id) con `Spring Security`. Nunca retornar hashes al frontend. Definir plan de migración/rotación de contraseñas existentes desde `jafeth.mdb`. |
| RSK-03 | Seguridad / Autorización | **Crítica** | No existe autorización por rol en el sistema excepto `perfil <> "01"` en 2 botones de `frm_usuario`. Cualquier usuario puede anular facturas, anular egresos, eliminar clientes/productos/proveedores o cambiar precios. | Implementar RBAC en backend con Spring Security (`@PreAuthorize`), validando permisos en cada endpoint REST (no solo ocultando botones en React). |
| RSK-04 | Seguridad / Login | **Alta** | `frm_controlacceso.vb:202-231` revela si un código de usuario existe y muestra su nombre completo antes de pedir contraseña; `CANTINTENTO` no se aplica (sin bloqueo por fuerza bruta). | Endpoint único `POST /api/auth/login` con mensaje genérico de error, JWT/sesión segura con expiración y rate limiting / bloqueo temporal tras intentos fallidos. |
| RSK-05 | Integridad de Datos / Transacciones | **Crítica** | `frm_facturacion.vb:2079-2178` (4 tablas: `fact_maestro`, `Abonos`, `fact_detalle`, `movimientos`) y `frm_ingresos.vb:310-367` (2 tablas) ejecutan múltiples `INSERT` independientes **sin transacción** (`OleDbTransaction`) y, en el caso de facturación y abonos, **sin `Try/Catch`**. Un fallo a mitad deja facturas sin detalle, sin abono o sin movimiento de stock. | Envolver toda operación compuesta en `@Transactional` de Spring sobre PostgreSQL con claves foráneas y restricciones `CHECK`. |
| RSK-06 | Concurrencia / Consecutivos | **Alta** | Consecutivos en `frm_clientes:553`, `frm_facturacion:1138`, `frm_ingresos:12` y `frm_cajamenor:12` usan `SELECT MAX(VAL(...)) + 1` fuera de transacción. En entorno web multiusuario provocará duplicados o errores de clave primaria. | Usar `SEQUENCE` / `GENERATED BY DEFAULT AS IDENTITY` de PostgreSQL o tabla de secuencias con bloqueo pesimista (`SELECT ... FOR UPDATE`), inicializada sobre el `MAX` migrado. |
| RSK-07 | Integridad de Datos / Tipos y Locales | **Alta** | Fechas y montos se guardan como cadenas formateadas según el SO (`'" & Now & "'`, `frm_abonos.vb:139` guarda `Format(..., "C")`), acumuladores de montos usan `Integer` (32 bits, tope ~2.14 mil millones COP) y `OptionStrict=Off` oculta errores de conversión. | Tipos nativos en PostgreSQL (`BIGINT` o `NUMERIC(14,2)` para dinero, `TIMESTAMPTZ`/`DATE` para fechas) y `BigDecimal` / `LocalDate` / `OffsetDateTime` en Java; formateo exclusivamente en capa de presentación/reporte. |
| RSK-08 | Arquitectura / Estado Global | **Alta** | `mdo_principal.vb` comparte una única instancia de `conexion`, `cmd_*`, `ds_datos`, `dr_buscar`, `enlacebase` y `numfactura` entre todos los formularios, causando colisiones al abrir formularios anidados. | Arquitectura web stateless: pool de conexiones (HikariCP), servicios Spring sin estado mutable y parámetros explícitos en URLs/payloads REST. |
| RSK-09 | Integridad Funcional / Reglas Legacy | **Alta** | Anulación de facturas no revierte inventario ni abonos; desajuste `"Unid"` vs `"Und"`/`"UND"` graba movimientos en `0`; bloqueos easter-egg en facturas 3000/3500/4000; edición de usuarios rota (`ok = False`). | Resolver y validar cada regla con el usuario durante Fase 1/2 antes de implementar; documentar explícitamente las correcciones frente al comportamiento legado en la matriz de trazabilidad. |
| RSK-10 | Obsolescencia Tecnológica | **Media** | Dependencia total de .NET 3.5, x86, Jet 4.0 OLEDB y Crystal Reports 10.5 (sin soporte oficial ni compatibilidad nativa en 64 bits/Linux/web). | Justifica plenamente el reemplazo por Java 21 + Spring Boot + PostgreSQL + React + JasperReports (PDF). |
