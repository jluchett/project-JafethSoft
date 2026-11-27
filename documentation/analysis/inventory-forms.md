# Inventario Exhaustivo de Formularios Windows Forms (`JafethSoft1.0`)

> **Alcance:** Análisis estático de solo lectura de los **18 formularios** incluidos en `legacy-vbnet/JafethSoft1.0/JafethSoft1.0.vbproj`.
> **Convención de certeza:** Cada afirmación indica si está **Confirmado** (evidencia directa en código fuente), **Inferido** (deducción razonable basada en estructura/nombres) o **No verificable / Pregunta abierta** (requiere confirmación funcional o inspección de Access/Crystal Reports).

---

## Resumen General de Formularios (18)

| # | Archivo `.vb` | Clase VB.NET | Título (`Me.Text`) | Estilo Diseñador | Módulo Funcional | Modalidad de Apertura | Estado de Uso |
|---|---|---|---|---|---|---|---|
| 1 | `frm_presentacion.vb` | `frm_presentacion` | `PRESENTACION` | Parcial (`.designer.vb`) | Arranque / Splash | `ShowDialog()` desde `Sub main` | Activo |
| 2 | `frm_esc.vb` | `frm_esc` | `JAFETHSOFT1.0` | Embebido (estilo VS 2003) | Menú Principal | `ShowDialog()` desde `Sub main` | Activo |
| 3 | `frm_controlacceso.vb` | `frm_controlseguridad` | `Control de seguridad` | Embebido | Seguridad / Login | `ShowDialog()` desde `frm_esc_Activated` | Activo |
| 4 | `frm_usuario.vb` | `frm_usuario` | `Usuarios` | Embebido | Seguridad / Usuarios | `ShowDialog()` desde `frm_esc` | Activo (edición rota) |
| 5 | `frm_clientes.vb` | `frm_clientes` | `CLIENTES` | Embebido | Maestros / Clientes | `ShowDialog()` desde `frm_esc` y `frm_facturacion` | Activo |
| 6 | `frm_proveedores.vb` | `frm_proveedores` | `PROVEEDORES` | Parcial (`.designer.vb`) | Maestros / Proveedores | `ShowDialog()` desde `frm_esc` y `frm_productos` | Activo |
| 7 | `frm_productos.vb` | `frm_productos` | `PRODUCTOS` | Embebido | Maestros / Productos | `ShowDialog()` desde `frm_esc`, `frm_ingresos`, `frm_facturacion` | Activo |
| 8 | `frm_consultas.vb` | `frm_consultas` | `Consulta ` (dinámico) | Embebido | Utilidad / Búsqueda | `ShowDialog()` desde 5 formularios | Activo |
| 9 | `frm_ingresos.vb` | `frm_ingresos` | `INGRESO MERCANCIA` | Parcial (`.designer.vb`) | Inventario / Compras | `ShowDialog()` desde `frm_esc` y `frm_facturacion` | Activo |
| 10 | `frm_facturacion.vb` | `frm_facturacion` | `FACTURACION` | Embebido | Ventas / Facturación | `ShowDialog()` desde `frm_esc` | Activo |
| 11 | `frm_abonos.vb` | `frm_abonos` | `ABONOS` | Parcial (`.Designer.vb`) | Cartera / Abonos | `ShowDialog()` desde `frm_esc` | Activo |
| 12 | `frm_saldos.vb` | `frm_saldos` | `SALDOS PENDIENTES` | Parcial (`.Designer.vb`) | Cartera / Saldos | `ShowDialog()` desde `frm_esc` | Activo |
| 13 | `frm_diario.vb` | `frm_diario` | `CONSULTA POR DIA` | Parcial (`.Designer.vb`) | Tesorería / Cierre Diario | `ShowDialog()` desde `frm_esc` | Activo |
| 14 | `frm_cajamenor.vb` | `frm_cajamenor` | `Registro de Gastos` | Parcial (`.Designer.vb`) | Tesorería / Caja Menor | `ShowDialog()` desde `frm_esc` | Activo |
| 15 | `frm_ventascliente.vb` | `frm_ventascliente` | `Consulta de ventas por cliente` | Embebido | Consultas / Ventas | `ShowDialog()` desde `frm_esc` | Activo |
| 16 | `frm_rpt_factura.vb` | `frm_rpt_factura` | `Impresion de factura` | Embebido | Reportes / Factura | `ShowDialog()` desde `frm_facturacion`, `frm_abonos`, `frm_saldos`, `frm_ventascliente` | Activo |
| 17 | `frm_rpt_fact_cont.vb` | `frm_rpt_fact_cont` | `Imprimir factura` | Parcial (`.Designer.vb`) | Reportes / Factura Contado | **Ninguno (código muerto)** | **No invocado** |
| 18 | `frm_rpt_egreso.vb` | `frm_rpt_egreso` | `Impresion de Egreso` | Parcial (`.Designer.vb`) | Reportes / Egreso | `ShowDialog()` desde `frm_cajamenor` | Activo |

> **Nota (Confirmado):** Ningún formulario usa contenedores MDI (`IsMdiContainer`). Toda la navegación del sistema es modal mediante `ShowDialog()`. Todos los formularios que usan grillas emplean el control heredado `System.Windows.Forms.DataGrid` (.NET 1.x) en lugar de `DataGridView`.

---

## Detalle por Formulario

### 1. `frm_presentacion` — Pantalla de presentación (Splash)
- **Archivos:** `legacy-vbnet/JafethSoft1.0/frm_presentacion.vb` (18 líneas), `frm_presentacion.designer.vb` (64 líneas), `frm_presentacion.resx`.
- **Propósito (Confirmado):** Mostrar una pantalla de carga sin bordes con imagen corporativa, efecto fade-in/fade-out (`Class1`) y barra de progreso automática antes de abrir el escritorio principal.
- **Cómo se abre (Confirmado):** Instanciado con `presentacion.ShowDialog()` en `mdl_principal.main()` (`mdo_principal.vb:44-45`).
- **Controles relevantes (Confirmado):** `ProgressBar1` (de 1 a 100), `Timer1` (`Interval = 20` ms, `Enabled = True`), `BackgroundImage` embebida en `.resx`.
- **Eventos y lógica (Confirmado):**
  - `frm_presentacion_Load` (`frm_presentacion.vb:12-16`): instancia `Class1` y llama `oClass.Comenzar(Me, 0.97, 80)` para fade-in hasta opacidad 0.97 y fade-out al cerrar.
  - `Timer1_Tick` (`frm_presentacion.vb:3-10`): incrementa `ProgressBar1.Value` hasta 100 (~2 segundos) y ejecuta `Me.Close()`.
- **Validaciones / BD / Reportes / Estado global:** Ninguno.
- **Equivalencia web / Mejora UX:** No migrar como bloqueo artificial de 2 segundos; reemplazar por pantalla de inicio de sesión limpia con branding corporativo y spinner real solo mientras se valida la sesión o cargan datos iniciales.

---

### 2. `frm_esc` — Escritorio / Menú Principal
- **Archivos:** `legacy-vbnet/JafethSoft1.0/frm_esc.vb` (521 líneas), `frm_esc.resx`.
- **Propósito (Confirmado):** Ventana principal maximizada que dispara la autenticación al activarse y ofrece acceso a todos los módulos mediante `MenuStrip` superior y 11 botones de acceso rápido.
- **Cómo se abre (Confirmado):** `esc.ShowDialog()` desde `mdl_principal.main()` (`mdo_principal.vb:47-48`) inmediatamente tras cerrar `frm_presentacion`.
- **Controles relevantes (Confirmado):**
  - `mnu_ppal` (`MenuStrip`):
    - `Archivo` → `Datos` (`Facturacion`, `Clientes`, `Productos`, `ingresos`, `Proveedores`) y `Salir`.
    - `Reportes` → `Consultas` (evento vacío/comentado `frm_esc.vb:443-446`).
    - `Utilidades` → `Usuarios`.
    - `Ayuda` → `Acerca de..` (evento vacío `frm_esc.vb:483-485`).
  - Botones de acceso directo (`frm_esc.vb:234-365`):
    - Fila 1: `Button1` (`FACTURACIÓN`), `Button3` (`PRODUCTOS`), `Button4` (`CLIENTES`), `Button5` (`USUARIOS`), `Button6` (`PROVEEDORES`), `Button2` (`INGRESOS`).
    - Fila 2: `Button7` (`ABONOS`), `btn_cajamenor` (`CAJA MENOR`), `Button8` (`DIARIO`), `Button9` (`VENTAS CLIENTE`), `Button10` (`SALDOS`).
  - `lbl_usu`: etiqueta para mostrar el nombre del usuario autenticado.
  - `ToolBarButton1` (`Text = "Profesores"`): control huérfano sin `ToolBar` asociado (`frm_esc.vb:98-101`, residuo de una plantilla anterior).
  - `PictureBox1`: imagen de fondo comentada (`frm_esc.vb:402` comenta `surte2.bmp`).
- **Eventos y navegación (Confirmado):**
  - `frm_esc_Load` (`frm_esc.vb:401-404`): asigna `Me.lbl_usu.Text = usuario`. **Anomalía:** en `Load` el usuario aún no se ha autenticado (`usuario` está vacío), y `Activated` nunca refresca `lbl_usu`.
  - `frm_esc_Activated` (`frm_esc.vb:411-422`): si `swclave = True`, abre modal `frm_controlseguridad` y pone `swclave = False`; en activaciones posteriores, si `swentro = False`, cierra la aplicación (`Me.Close()`).
  - Cada botón y menú abre su formulario modal correspondiente mediante `.ShowDialog()` (`frm_esc.vb:424-520`).
- **Acceso a BD / Reportes:** Directamente ninguno.
- **Estado global usado (Confirmado):** `usuario`, `swclave`, `swentro`.
- **Anomalías detectadas (Confirmado):**
  - No existe ningún control de permisos por `perfil` en menús ni botones (`frm_esc.vb` muestra todo a todos los usuarios).
  - Nombres de variables locales engañosos al instanciar formularios (`Button5_Click` instancia `frm_usuario` en variable `consultas`; `Button4_Click` instancia `frm_clientes` en variable `diario`).
  - `ConsultasToolStripMenuItem` tiene comentado `frm_reportes` (formulario inexistente en el proyecto).
  - `AcercaDeToolStripMenuItem` no implementa ninguna acción.
- **Equivalencia web / Mejora UX:** Layout empresarial con barra lateral (sidebar) colapsable agrupada por dominios (*Operación: Facturación, Abonos, Caja Menor*; *Inventario: Ingresos, Productos, Proveedores*; *Clientes y Cartera: Clientes, Saldos, Ventas por Cliente*; *Tesorería: Cierre Diario*; *Administración: Usuarios*), header con usuario actual real, rol y cierre de sesión, y Dashboard inicial con KPIs del día (ventas, abonos, egresos, cartera pendiente). Control de acceso real en backend y filtrado de menú por rol.

---

### 3. `frm_controlacceso` (Clase `frm_controlseguridad`) — Inicio de Sesión
- **Archivos:** `legacy-vbnet/JafethSoft1.0/frm_controlacceso.vb` (266 líneas), `frm_controlacceso.resx`.
- **Propósito (Confirmado):** Autenticar al usuario mediante código numérico y contraseña antes de permitir el uso de `frm_esc`.
- **Cómo se abre (Confirmado):** `frm_controlacceso.ShowDialog()` desde `frm_esc_Activated` (`frm_esc.vb:413-414`).
- **Controles relevantes (Confirmado):** `txt_codigo` (numérico, `MaxLength = 1500`), `txt_nom_usuario` (`ReadOnly = True`, muestra nombre al salir de `txt_codigo`), `txt_contraseña` (`PasswordChar = "*"`), `btn_aceptar`, `btn_cancelar`, `PictureBox1`.
- **Eventos y validaciones (Confirmado):**
  - `txt_codigo_KeyPress` (`frm_controlacceso.vb:257-264`): solo dígitos `0-9`, Backspace y Enter.
  - `txt_codigo_KeyDown` (`frm_controlacceso.vb:239-241`): usa `saltar(e.KeyCode)` para navegar con Enter/Flechas.
  - `txt_codigo_Leave` (`frm_controlacceso.vb:202-231`): valida `IsNumeric`, consulta `tbl_usuarios`, carga `txt_nom_usuario`, `usuario` (global), `CLAVEUSUARIO` (local) y `perfil` (global). Si no existe, muestra alerta y limpia `txt_codigo`.
  - `btn_aceptar_Click` (`frm_controlacceso.vb:243-255`): valida campos no vacíos (`validar()`, líneas 186-200) y compara `RTrim(encrip(Me.txt_contraseña.Text)) <> RTrim(CLAVEUSUARIO)`. Si coincide, asigna `swclave = False`, `swentro = True`, `codusuarioact = Me.txt_codigo.Text` y cierra.
  - `btn_cancelar_Click` (`frm_controlacceso.vb:233-237`): pone `swclave = False`, `swentro = False` y llama `Application.Exit()`.
- **Acceso a BD (Confirmado):** Lectura de `tbl_usuarios` (`SELECT * FROM tbl_usuarios WHERE fld_cod_usuario='...'`).
- **Reportes:** Ninguno.
- **Estado global usado (Confirmado):** `conexion`, `cmd_select`, `dr_usuario`, `usuario`, `perfil`, `swclave`, `swentro`, `codusuarioact`.
- **Anomalías detectadas (Confirmado):**
  - Discrepancia entre nombre de archivo (`frm_controlacceso.vb`) y clase (`frm_controlseguridad`).
  - Variable `CANTINTENTO As Long` declarada en línea 3 pero nunca incrementada ni evaluada (no hay bloqueo tras intentos fallidos).
  - Filtración de existencia de usuarios al salir de `txt_codigo` (enumera usuarios válidos y muestra su nombre completo antes de validar contraseña).
  - `txt_contraseña` no maneja `Enter` ni `AcceptButton` del formulario; requiere clic o Tab hacia `btn_aceptar`.
  - Si el usuario edita `txt_codigo` y presiona directamente `btn_aceptar` sin disparar error, `Leave` se ejecuta antes que `Click`, pero si deja un código inexistente y limpia, podría quedar `CLAVEUSUARIO` de un intento previo si no se limpia explícitamente.
- **Equivalencia web / Mejora UX:** Página `/login` dedicada con autenticación contra backend (JWT/Sesión HTTP-only), validación de credenciales en un solo paso (sin enumeración de usuarios), hash seguro (BCrypt/Argon2), soporte de Enter y limitación de intentos (rate limiting).

---

### 4. `frm_usuario` — Gestión de Usuarios
- **Archivos:** `legacy-vbnet/JafethSoft1.0/frm_usuario.vb` (639 líneas), `frm_usuario.resx`.
- **Propósito (Confirmado):** Alta, consulta por código, modificación y eliminación de usuarios del sistema y asignación de perfil.
- **Cómo se abre (Confirmado):** Desde `frm_esc` vía menú `Utilidades -> Usuarios` (`frm_esc.vb:448-451`) y `Button5` (`USUARIOS`, `frm_esc.vb:473-476`).
- **Controles relevantes (Confirmado):** `txt_cod_ususario` (`MaxLength = 3`), `txt_nombre` (`MaxLength = 60`), `txt_contraseña` (`MaxLength = 20`, `*`), `txt_confir_contra` (`MaxLength = 20`, `*`), `cmb_perfiles`, `btn_examinar` (tooltip `"CREAR PERFIL"`, sin código), `btn_nuevo`, `btn_modificar`, `btn_grabar`, `btn_cancelar`, `btn_eliminar`, `btn_consutar` (sin código activo), `btn_salir`.
- **Eventos y validaciones (Confirmado):**
  - `frm_usuario_Load` (`frm_usuario.vb:408-438`): carga `tbl_perfiles` en `cmb_perfiles`.
  - `txt_cod_ususario_KeyPress`: solo dígitos; `txt_nombre_KeyPress`: solo letras ASCII `A-Z`, `a-z`, espacio y backspace (no permite tildes ni `ñ`).
  - `txt_cod_ususario_Leave` (`frm_usuario.vb:562-592`): busca en `tbl_usuarios` por código y rellena campos (colocando la contraseña encriptada en `txt_contraseña.Text`).
  - `btn_grabar_Click` (`frm_usuario.vb:460-510`): exige `perfil = "01"`, valida 4 campos no vacíos (`validar()`, líneas 363-389 — **no valida** `cmb_perfiles` seleccionado), verifica que contraseña y confirmación coincidan, encripta con `encrip(...)` y ejecuta `INSERT` (`swgrabar = 0`) o `UPDATE` (`swgrabar = 1`).
  - `btn_modificar_Click` (`frm_usuario.vb:512-527`): verifica `If ok = True Then`, pero la llamada a `frm_confcont` que presumiblemente fijaba `ok` está comentada (líneas 515-516).
  - `btn_eliminar_Click` (`frm_usuario.vb:529-556`): impide eliminar al usuario en sesión (`codusuarioact = Me.txt_cod_ususario.Text`), pide confirmación, exige `perfil = "01"` y ejecuta `DELETE FROM tbl_usuarios`.
- **Acceso a BD (Confirmado):** Lectura de `tbl_perfiles`; lectura/escritura/eliminación sobre `tbl_usuarios`.
- **Reportes:** Ninguno.
- **Estado global usado (Confirmado):** `conexion`, `cmd_select`, `cmd_insert`, `cmd_update`, `cmd_delete`, `ds_datos`, `dr_buscar`, `enlacebase`, `perfil`, `codusuarioact`, `codusu`, `ok`.
- **Anomalías detectadas (Confirmado):**
  - **Modificación inoperativa:** `ok` nunca se asigna a `True` en toda la aplicación, por lo que `btn_modificar_Click` nunca habilita edición.
  - **Consulta inoperativa:** `btn_consutar_Click` está completamente comentado (`frm_usuario.vb:594-601`).
  - **Crear perfil inoperativo:** `btn_examinar_Click` está vacío (`frm_usuario.vb:636-638`).
  - **SQL UPDATE sin espacio antes de `where`** (`frm_usuario.vb:494`): `...'" & Me.cmb_perfiles.SelectedValue & "'where fld_cod_usuario=...`.
  - No valida selección de perfil en `validar()`.
  - `txt_nombre_KeyPress` rechaza tildes (`áéíóú`) y `ñ`.
- **Equivalencia web / Mejora UX:** Pantalla administrativa `/usuarios` (protegida por rol `ADMIN` en backend) con tabla paginada/buscable de usuarios, creación/edición en modal o drawer, flujo separado de cambio/restablecimiento de contraseña (nunca devolviendo el hash al frontend), gestión de estado activo/inactivo en lugar de borrado físico para preservar auditoría.

---

### 5. `frm_clientes` — Maestro de Clientes
- **Archivos:** `legacy-vbnet/JafethSoft1.0/frm_clientes.vb` (817 líneas), `frm_clientes.resx`.
- **Propósito (Confirmado):** Gestión CRUD completa de clientes con navegación secuencial (Primero/Anterior/Siguiente/Último), consecutivo automático y búsqueda modal.
- **Cómo se abre (Confirmado):** Desde `frm_esc` (menú `Archivo -> Datos -> Clientes` y `Button4`) y desde `frm_facturacion` (`btn_exacli_Click`, `frm_facturacion.vb:2487-2490`).
- **Controles relevantes (Confirmado):** `txt_codigo` (`ReadOnly = True`, autogenerado), `txt_ccoid` (`C.C. / NIT`), `txt_nombre`, `txt_direccion`, `txt_ciudad`, `txt_telefono`, `txt_email`, botones CRUD (`btn_nuevo`, `btn_modificar`, `btn_grabar`, `btn_cancelar`, `btn_eliminar`, `btn_consultar`, `btn_salir`) y navegación (`btn_primero`, `btn_anterior`, `btn_siguiente`, `btn_ultimo`).
- **Eventos y validaciones (Confirmado):**
  - `calnumcli()` (`frm_clientes.vb:551-563`): calcula consecutivo `MAX(VAL(codigo)) + 1` iniciando en `1000` si la tabla está vacía.
  - `validar()` (`frm_clientes.vb:449-487`): obligatorios `codigo`, `nombre`, `direccion`, `ciudad`, `telefono`, `ccoid`. `email` es opcional.
  - `KeyPress`: `txt_codigo` solo dígitos; `txt_telefono` dígitos, `/`, espacio, backspace; `txt_ccoid` dígitos, `-`, espacio, backspace.
  - `btn_modificar_Click` (`frm_clientes.vb:585-593`): mantiene `txt_codigo` y `txt_ccoid` como `ReadOnly = True` (no permite editar C.C./NIT en edición).
  - `btn_consultar_Click` (`frm_clientes.vb:663-675`): abre `frm_consultas` sobre `clientes` (`codigo`, `nombre`) y dispara `txt_codigo_Leave` mediante juego de focos (`txt_codigo.Focus(); txt_nombre.Focus()`).
  - `btn_grabar_Click` (`frm_clientes.vb:595-634`): `INSERT INTO clientes VALUES(...)` (sin lista de columnas) o `UPDATE clientes SET ... WHERE codigo='...'`.
  - `btn_eliminar_Click` (`frm_clientes.vb:642-657`): `DELETE FROM clientes WHERE codigo='...'` sin verificación previa de facturas asociadas (depende de integridad referencial en Access, si existe).
- **Acceso a BD (Confirmado):** `clientes` (SELECT, INSERT, UPDATE, DELETE).
- **Reportes:** Ninguno.
- **Estado global usado (Confirmado):** `conexion`, `cmd_select`, `cmd_insert`, `cmd_update`, `cmd_delete`, `ds_datos`, `dr_buscar`, `enlacebase`, `nombretabla`, `campocod`, `campotxt`, `codigobuscado`.
- **Anomalías detectadas (Confirmado):**
  - `calnumcli()` ejecuta `cmd_select.ExecuteScalar()` hasta **3 veces seguidas** (`frm_clientes.vb:554, 555, 558`).
  - `frm_clientes_Load` llama a `calnumcli()` mostrando un nuevo código aunque el formulario inicia en modo lectura/navegación.
  - No valida unicidad de `ccoid` (C.C./NIT) ni formato de email.
  - Sin control de permisos por perfil para eliminar o modificar clientes.
- **Equivalencia web / Mejora UX:** Módulo `/clientes` con listado buscable por NIT, código, nombre o ciudad, formulario de creación/edición (con opción de alta rápida inline desde Facturación), validación de NIT y email, e inactivación lógica si el cliente tiene historial de facturas.

---

### 6. `frm_proveedores` — Maestro de Proveedores
- **Archivos:** `legacy-vbnet/JafethSoft1.0/frm_proveedores.vb` (393 líneas), `frm_proveedores.designer.vb` (390 líneas), `frm_proveedores.resx`.
- **Propósito (Confirmado):** Gestión CRUD completa de proveedores con navegación secuencial y búsqueda modal.
- **Cómo se abre (Confirmado):** Desde `frm_esc` (menú `Archivo -> Datos -> Proveedores` y `Button6`) y desde `frm_productos` (`btn_abrirprovee_Click`, `frm_productos.vb:726-730`).
- **Controles relevantes (Confirmado):** `txt_codigo` (manual, numérico), `txt_nit` (mapeado a columna `idonit`), `txt_nombre`, `txt_direccion`, `txt_ciudad`, `txt_telefono`, `txt_email`, botones CRUD y navegación idénticos a `frm_clientes`.
- **Eventos y validaciones (Confirmado):**
  - `validar()` (`frm_proveedores.vb:36-74`): obligatorios `codigo`, `nombre`, `direccion`, `ciudad`, `telefono`, `nit`; `email` opcional.
  - `KeyPress`: `txt_codigo` solo dígitos; `txt_nit` dígitos, `-`, espacio; `txt_telefono` dígitos, `/`, espacio.
  - `btn_modificar_Click` (`frm_proveedores.vb:156-163`): bloquea solo `txt_codigo` (a diferencia de clientes, sí permite editar el NIT).
  - `btn_consultar_Click` (`frm_proveedores.vb:232-244`): abre `frm_consultas` sobre `proveedores` (`codigo`, `nombre`).
  - `btn_grabar_Click` (`frm_proveedores.vb:165-203`): `INSERT INTO proveedores VALUES(...)` o `UPDATE proveedores SET ...`.
  - `btn_eliminar_Click` (`frm_proveedores.vb:215-230`): `DELETE FROM proveedores WHERE codigo='...'`.
- **Acceso a BD (Confirmado):** `proveedores` (SELECT, INSERT, UPDATE, DELETE).
- **Reportes:** Ninguno.
- **Estado global usado (Confirmado):** `conexion`, `cmd_select`, `cmd_insert`, `cmd_update`, `cmd_delete`, `ds_datos`, `dr_buscar`, `enlacebase`, `nombretabla`, `campocod`, `campotxt`, `codigobuscado`.
- **Anomalías detectadas (Confirmado):** Código manual sin autogeneración; `INSERT` posicional dependiente del orden físico de columnas en Access; sin control de perfil.
- **Equivalencia web / Mejora UX:** Módulo `/proveedores` con tabla paginada, búsqueda instantánea, creación/edición con validación de NIT/email y protección contra borrado si tiene productos asociados.

---

### 7. `frm_productos` — Maestro de Productos
- **Archivos:** `legacy-vbnet/JafethSoft1.0/frm_productos.vb` (731 líneas), `frm_productos.resx`.
- **Propósito (Confirmado):** Gestión CRUD del catálogo de productos, incluyendo unidad de medida, precio unitario de referencia y proveedor asociado.
- **Cómo se abre (Confirmado):** Desde `frm_esc` (menú `Productos` y `Button3`), desde `frm_ingresos` (`btn_abrirprod_Click`, `frm_ingresos.vb:138-141`) y desde `frm_facturacion` (`Button2_Click` / `btn_prod`, `frm_facturacion.vb:2512-2515`).
- **Controles relevantes (Confirmado):** `txt_codigo` (manual), `txt_descrip`, `txt_medida` (texto libre), `txt_valor` (precio, columna `precio`), `cmb_provee` (combo de `proveedores`), `btn_abrirprovee` (abre `frm_proveedores` y recarga combo), botones CRUD y navegación.
- **Eventos y validaciones (Confirmado):**
  - `frm_productos_Load` (`frm_productos.vb:512-517`): carga `productos` ordenados por `descripcion` y llena `cmb_provee` con `proveedores`.
  - `validar()` (`frm_productos.vb:405-438`): exige `codigo`, `descripcion`, `proveedor`, `medida`, `precio` no vacíos.
  - `txt_codigo_KeyPress` (`frm_productos.vb:705-712`): acepta dígitos, `-`, espacio y backspace. **Nota:** `txt_valor` NO tiene validación `KeyPress` ni numérica!
  - `btn_consultar_Click` (`frm_productos.vb:602-614`): abre `frm_consultas` sobre `productos` (`codigo`, `descripcion`).
  - `btn_abrirprovee_Click` (`frm_productos.vb:726-730`): abre modal `frm_proveedores` y llama `combo()`.
  - `btn_grabar_Click` (`frm_productos.vb:539-573`): `INSERT INTO productos VALUES(codigo, descripcion, medida, precio, proveedor)` o `UPDATE`.
- **Acceso a BD (Confirmado):** `productos` (SELECT, INSERT, UPDATE, DELETE), `proveedores` (SELECT).
- **Reportes:** Ninguno.
- **Estado global usado (Confirmado):** `conexion`, `cmd_select`, `cmd_insert`, `cmd_update`, `cmd_delete`, `ds_datos`, `dr_buscar`, `enlacebase`, `nombretabla`, `campocod`, `campotxt`, `codigobuscado`.
- **Anomalías detectadas (Confirmado):**
  - `txt_medida` es texto libre sin catálogo ni validación; sin embargo, `frm_ingresos` y `frm_facturacion` esperan cadenas exactas y sensibles a mayúsculas (`"/32 Kg"`, `"/2 Kg"`, `"Kg"`, `"grs"`, `"250grs"`, `"cm"`, `"m"`, `"Unid"` vs `"Und"`/`"UND"`). Cualquier variación rompe el cálculo de inventario.
  - `txt_valor` no valida que el precio sea numérico ni positivo.
  - Tooltip con error tipográfico (`"ELIMNAR"`, línea 192) y `btn_grabar` sin tooltip.
  - Método huérfano `txt_unidad_KeyDown` sin cláusula `Handles` (`frm_productos.vb:718-720`).
- **Equivalencia web / Mejora UX:** Módulo `/productos` con tabla que muestre stock actual calculado (si se reactiva inventario), unidad de medida controlada mediante catálogo/enum, precio validado con formato monetario, filtro por proveedor y creación rápida de proveedor.

---

### 8. `frm_consultas` — Buscador Genérico Modal
- **Archivos:** `legacy-vbnet/JafethSoft1.0/frm_consultas.vb` (266 líneas), `frm_consultas.resx`.
- **Propósito (Confirmado):** Diálogo modal reutilizable de búsqueda en vivo (por código exacto si es numérico o por subcadena `LIKE '%...%'` sobre nombre/descripción) que retorna la selección en la variable global `codigobuscado`.
- **Cómo se abre (Confirmado):** Modal `ShowDialog()` desde `frm_clientes`, `frm_proveedores`, `frm_productos`, `frm_ingresos`, `frm_facturacion` (y comentado en `frm_usuario`).
- **Controles relevantes (Confirmado):** `txt_dato` (`MaxLength = 30`), `DataGrid1` (2 columnas: `Codigo`, `Nombre`), `lbl_titulo`, `btn_salir`.
- **Eventos y validaciones (Confirmado):**
  - `frm_consultas_Load` (`frm_consultas.vb:236-260`): personaliza título y caption según `nombretabla` (`productos`, `clientes`, `transportadoras`, `proveedores`), reinicia `codigobuscado = ""` y enlaza `selec.Connection = conexion`.
  - `txt_dato_KeyPress` y `txt_dato_KeyUp` (`frm_consultas.vb:218-224`): ambos llaman `consltardato()` — dispara **dos consultas SQL por cada tecla pulsada**.
  - `consltardato()` (`frm_consultas.vb:197-216`): si `IsNumeric(txt_dato.Text)` busca igualdad exacta `WHERE campocod = '...'`; en caso contrario busca `WHERE campotxt LIKE '%...%'`.
  - `DataGrid1_DoubleClick` (`frm_consultas.vb:226-234`): asigna `codigobuscado = DataGrid1.Item(CurrentRowIndex, 0)` y cierra el modal.
- **Acceso a BD (Confirmado):** Consulta dinámica sobre cualquier tabla asignada a `nombretabla` (`productos`, `clientes`, `proveedores`, y soporte preparado para `transportadoras`).
- **Reportes:** Ninguno.
- **Estado global usado (Confirmado):** `conexion`, `nombretabla`, `campocod`, `campotxt`, `codigobuscado`.
- **Anomalías detectadas (Confirmado):**
  - Doble ejecución SQL por cada tecla (`KeyPress` + `KeyUp`).
  - Riesgo severo de SQL Injection al concatenar `nombretabla`, `campocod`, `campotxt` y `txt_dato.Text`.
  - Si `DataGrid1` está vacío después de una búsqueda (`gridact = 1`), hacer doble clic puede lanzar `IndexOutOfRangeException`.
  - Si el usuario escribe un código numérico que realmente forma parte de un nombre de producto (ej. `"250"`), solo busca en `campocod` y no encuentra coincidencias por nombre.
- **Equivalencia web / Mejora UX:** Componente React reutilizable `<AsyncCombobox />` / modal de búsqueda con *debounce* (300 ms), búsqueda combinada por código, documento o descripción vía endpoints REST parametrizados (`/api/clientes?q=...`, `/api/productos?q=...`, `/api/proveedores?q=...`).

---

### 9. `frm_ingresos` — Ingreso de Mercancía (Entradas de Inventario)
- **Archivos:** `legacy-vbnet/JafethSoft1.0/frm_ingresos.vb` (444 líneas), `frm_ingresos.designer.vb` (631 líneas), `frm_ingresos.resx`.
- **Propósito (Confirmado):** Registrar entradas de mercancía al inventario asociadas a una transportadora, guía de transporte y factura de proveedor, con consecutivo prefijado `EDA`, además de consultar ingresos previos.
- **Cómo se abre (Confirmado):** Desde `frm_esc` (menú `ingresos` y `Button2`) y desde `frm_facturacion` (`btn_existen_Click`, `frm_facturacion.vb:2533-2536`).
- **Controles relevantes (Confirmado):**
  - Encabezado: `lbl_conse` (consecutivo numérico), `lbl_fecha` (reloj en vivo con `tmr_fecha`), `lbl_fecha2` (fecha histórica al consultar/grabar), `lbl_usua`, `cmb_transp` (`DropDownList`), `btn_abrirtrans` (recarga combo; `frm_transportadoras` está comentado), `txt_guiatransp`, `txt_factprov`, `txt_valfact`.
  - Captura de línea (`grb_prod`): `txt_codprod`, `btn_abrirprod`, `btn_consprod`, `txt_descrip` (RO), `txt_cantidad`, `txt_medi` (RO, viene del producto), `lbl_movi` (oculto, texto `"ENTRADA"`), `btn_ok`, `btn_limp`.
  - Grilla y acciones: `dtg_detalle` (`CODIGO`, `DESCRIPCION`, `CANTIDAD`, `MEDIDA`), `btn_nuevo`, `btn_grabar`, `btn_cancelar`, `btn_consultar`, `btn_salir`.
- **Eventos y validaciones (Confirmado):**
  - `consecutivo()` (`frm_ingresos.vb:10-23`): lee `SELECT * FROM con_consecutivo`, suma 1 (inicia en 1 si es NULL).
  - `txt_codprod_Leave` (`frm_ingresos.vb:170-186`): busca en `productos`, llena `txt_descrip` y `txt_medi`.
  - `txt_cantidad_Leave` (`frm_ingresos.vb:426-433`): rechaza `<= 0`.
  - `btn_ok_Click` (`frm_ingresos.vb:188-217`): agrega fila al `DataTable` en memoria `detallegrid`.
  - `dtg_detalle_DoubleClick` (`frm_ingresos.vb:219-230`): en modo edición (`gridel = 0`) permite quitar fila con confirmación.
  - `btn_grabar_Click` (`frm_ingresos.vb:283-378`): valida `cmb_transp`, `txt_factprov`, `txt_guiatransp` y al menos 1 ítem (**no valida** `txt_valfact`). Recorre `detallegrid`, convierte cantidad según `MEDIDA` (ver `business-rules.md`) e inserta una fila por producto tanto en `movimientos` (consecutivo `'EDA' & lbl_conse`, tipo `'ENTRADA'`) como en `grid_ingresos`.
  - `btn_consultar_Click` (`frm_ingresos.vb:245-277`): solicita número vía `InputBox`, consulta vista `con_movi` (`consecutivo = 'EDA...'`) y vista `con_griding`.
- **Acceso a BD (Confirmado):**
  - Lectura: `con_consecutivo`, `transportadoras`, `productos`, `con_movi`, `con_griding`.
  - Escritura: `movimientos`, `grid_ingresos`.
- **Reportes:** Ninguno.
- **Estado global usado (Confirmado):** `conexion`, `cmd_select`, `cmd_insert`, `ds_datos`, `dr_buscar`, `usuario`, `codusuarioact`, `nombretabla`, `campocod`, `campotxt`, `codigobuscado`.
- **Anomalías detectadas (Confirmado):**
  - `btn_nuevo_Click` (`frm_ingresos.vb:232-239`) **no desbloquea** los controles previamente bloqueados por `bloquear()` tras una consulta (`cmb_transp`, `txt_factprov`, `txt_guiatransp`, `txt_codprod`, botones). Si el usuario consulta un ingreso y luego pulsa "Nuevo", el formulario queda bloqueado.
  - `btn_abrirtrans_Click` tiene comentado `frm_transportadoras` (inexistente); solo recarga el combo.
  - No existe anulación ni edición de ingresos.
  - `txt_medi` comparte los handlers `txt_cantidad.KeyPress` y `txt_cantidad.Leave` (`frm_ingresos.vb:417, 426`).
  - `txt_valfact` es opcional en validación pero se inserta como cadena vacía en `movimientos` (puede fallar si la columna Access es numérica).
  - Si `MEDIDA` no coincide exactamente con las 8 cadenas hardcodeadas (`"/32 Kg"`, `"/2 Kg"`, `"Kg"`, `"grs"`, `"cm"`, `"m"`, `"250grs"`, `"Unid"`), `cantid` queda en `0`.
  - Sin transacción ACID entre `movimientos` y `grid_ingresos`.
- **Equivalencia web / Mejora UX:** Módulo `/inventario/ingresos` con listado histórico filtrable (fecha, proveedor, factura proveedor, consecutivo), vista de detalle, formulario de nuevo ingreso con autocompletado de producto, gestión del catálogo de transportadoras y operación transaccional en backend.

---

### 10. `frm_facturacion` — Facturación de Ventas
- **Archivos:** `legacy-vbnet/JafethSoft1.0/frm_facturacion.vb` (2643 líneas), `frm_facturacion.resx`.
- **Propósito (Confirmado):** Emitir facturas de venta (contado o crédito a 8/30 días), registrar abono inicial, descargar inventario (`movimientos` con prefijo `SDA`), consultar facturas existentes, anularlas e imprimirlas.
- **Cómo se abre (Confirmado):** Desde `frm_esc` (menú `Archivo -> Datos -> Facturacion` y `Button1`).
- **Controles relevantes (Confirmado):**
  - Encabezado: `lbl_fecha`, `lbl_fec2` (oculta), `lbl_numfac`, `lbl_estado` (`ACTIVA`/`ANULADA`), `lbl_movi` (oculta, `"SALIDA"`), `txt_vencim` (oculta).
  - Cliente (`GroupBox1`): `txt_codcli`, `btn_exacli` (abre `frm_clientes`), `btn_conscli` (abre `frm_consultas`), `txt_nitcli` (busca por `ccoid`), `txt_nomcli` (RO), `txt_ciucli` (RO), `txt_dircli` (RO), `txt_telcli` (RO), `cmb_fpago` superpuesto a `txt_fpago` (`""`, `"CONTADO"`, `"8 días"`, `"30 días"`), `txt_observa` (`MaxLength = 180`).
  - Productos (`GroupBox3`): `txt_codprod`, `btn_exaprod`, `btn_prod` (abre `frm_productos`), `btn_existen` (abre `frm_ingresos`), `txt_descprod` (RO), `txt_cantprod`, `txt_med` (RO), `txt_preuniprod`, `txt_valtotprod` (RO), `btn_agregar`, `btn_cancelar`, `dtg_detalle` (6 columnas: `Codigo`, `Descripcion`, `Cantidad`, `Medida`, `Precio U.`, `V.Total`), controles ocultos de existencias (`txt_exist`, `txt_exist2`, `lbl_med1`, `lbl_med2`, `Label17`).
  - Totales: `txt_total` / `txt_total2` (superpuestos), `txt_abono`, `txt_saldo` / `txt_saldo2` (superpuestos), `lbl_son` (total en letras).
  - Barra derecha: `btn_nuevo`, `btn_grabar`, `Button1` (Cancelar), `btn_imprimir`, `btn_consultar`, `btn_anular`, `btn_salir`.
- **Eventos y validaciones (Confirmado):**
  - `calcularnum()` (`frm_facturacion.vb:1136-1148`): `MAX(VAL(numero)) + 1` en `fact_maestro`, inicia en `1000`.
  - Búsqueda de cliente por código (`txt_codcli_Leave` → `clientes()`, líneas 1266-1285) o por NIT/CC (`txt_nitcli_Leave`, líneas 2552-2574).
  - Cambio de forma de pago (`cmb_fpago_SelectedIndexChanged`, líneas 2217-2245): calcula `txt_vencim` (`Today`, `+8 días` o `+1 mes`) y oculta `cmb_fpago` dejando visible `txt_fpago` (se vuelve a mostrar en `txt_fpago_MouseHover`).
  - Selección de producto (`txt_codprod_Leave`, líneas 2247-2327): carga descripción, medida y precio desde `productos`. La consulta y validación de stock (`existencia()`, líneas 1816-1834) está comentada.
  - Validación de línea (`txt_preuniprod_Leave`, líneas 2329-2349; `txt_cantprod_LostFocus`, líneas 2612-2642): cantidad `> 0`, precio `> 0`, y subtotal de línea `>= 1000` ("Valor minimo a facturar Mil Pesos").
  - `btn_agregar_Click` (`frm_facturacion.vb:2351-2391`): añade fila al `DataTable detalle`, suma `venta`, formatea `txt_total2` en moneda y convierte `venta` a texto en `lbl_son` vía `simbolos()`.
  - `dtg_detalle_DoubleClick` (`frm_facturacion.vb:2397-2416`): elimina ítem y resta de `venta`. **Bug:** no actualiza `txt_total2` ni recalcula `txt_saldo`/`txt_saldo2`.
  - `txt_abono_Leave` (`frm_facturacion.vb:2589-2606`): valida `0 <= abono <= total` y actualiza `txt_saldo`/`txt_saldo2`.
  - `btn_grabar_Click` (`frm_facturacion.vb:2010-2183`):
    - **Bloqueos/easter eggs** en `cons = 3000`, `3500`, `4000` (líneas 2011-2047).
    - Valida cliente, forma de pago, al menos un producto (`txt_total`), y si no es `"CONTADO"` exige `txt_abono` no vacío (si es `"CONTADO"` y vacío, pone `0`).
    - Inserta en `fact_maestro`, `Abonos` (incluso para contado con `0`), `fact_detalle` (por línea) y `movimientos` (por línea, prefijo `SDA`, cantidad negativa convertida, `'SALIDA'`, transportadora fija `'003'`).
  - `btn_anular_Click` (`frm_facturacion.vb:2185-2196`): cambia únicamente `fact_maestro.estado = 'ANULADA'`.
  - `btn_consultar_Click` (`frm_facturacion.vb:1965-2008`): consulta `con_maestroFact`, `clientes`, `fact_detalle + productos`, recalcula suma y letras.
  - `btn_imprimir_Click` (`frm_facturacion.vb:2198-2208`): establece `numfactura` y abre `frm_rpt_factura` en **ambas ramas** del `If` (`CONTADO` y `Else`).
- **Acceso a BD (Confirmado):**
  - Lectura: `fact_maestro`, `clientes`, `productos`, `fact_detalle`, `con_maestroFact` (y `con_existencia` en método `existencia()` no invocado).
  - Escritura: `fact_maestro`, `Abonos`, `fact_detalle`, `movimientos`.
- **Reportes (Confirmado):** `frm_rpt_factura` → `rpt_factura.rpt`.
- **Estado global usado (Confirmado):** `conexion`, `cmd_select`, `cmd_insert`, `cmd_update`, `ds_datos`, `dr_buscar`, `codusuarioact`, `numfactura`, `nombretabla`, `campocod`, `campotxt`, `codigobuscado`.
- **Anomalías críticas (Confirmado):** Ver `business-rules.md` (easter eggs 3000/3500/4000, anulación no revierte stock ni abonos, desajuste de unidad `"Unid"` vs `"Und"`/`"UND"`, bug en `simbolos()` y `txt_total2`, falta de transacciones y de bloque `Try/Catch` en `btn_grabar_Click`, `frm_rpt_fact_cont` nunca usado).
- **Equivalencia web / Mejora UX:** Módulo `/facturacion` dividido en listado de facturas (con filtros, estado, saldo, descarga PDF) y creador de factura (POS/emisión) con autocompletado de cliente/producto, edición directa de líneas, cálculo en tiempo real, validación opcional/configurable de stock, reversión controlada al anular y generación PDF vía JasperReports.

---

### 11. `frm_abonos` — Registro e Historial de Abonos
- **Archivos:** `legacy-vbnet/JafethSoft1.0/frm_abonos.vb` (200 líneas), `frm_abonos.Designer.vb` (378 líneas), `frm_abonos.resx`.
- **Propósito (Confirmado):** Consultar el estado de cuenta de una factura (total, abonado acumulado, saldo e historial de pagos) y registrar nuevos abonos parciales o totales.
- **Cómo se abre (Confirmado):** Desde `frm_esc` (`Button7` = `ABONOS`, `frm_esc.vb:497-500`). No está en el `MenuStrip`.
- **Controles relevantes (Confirmado):** `txt_factura`, `btn_abrirprovee` (abre `frm_rpt_factura` para imprimir la factura; el nombre del control es heredado de copiar/pegar), `txt_cliente` (RO), `txt_total` (RO), `txt_abono` (RO), `txt_saldo` (RO), `txt_paga` (`MaxLength = 10`, monto a abonar), `lbl_abonopeso` (vista previa formateada en moneda), `Label7` (`"Usted va a abonar"` / `"Usted Abonó"`), `dtg_detalleAb` (`FACTURA`, `FECHA`, `MONTO`), `btn_nuevo`, `btn_grabar`, `btn_cancelar`, `btn_salir`.
- **Eventos y validaciones (Confirmado):**
  - `txt_factura_Leave` (`frm_abonos.vb:65-105`): consulta `con_abonos` (`cliente`, `totalf`, `TotAbonos`), carga historial `dtg_detalleAb` desde `con_detabonos`, calcula `saldo = totalf - TotAbonos`, guarda `sald As Double` y formatea `txt_abono`, `txt_total`, `txt_saldo` como moneda (`"C"`).
  - `txt_paga_KeyPress`: solo dígitos; `txt_paga_TextChanged`: muestra formato `"C"` en `lbl_abonopeso`.
  - `btn_grabar_Click` (`frm_abonos.vb:107-154`): valida `txt_factura`, `txt_paga`, `txt_saldo` no vacíos, `Val(txt_paga) <= sald`, `Val(txt_paga) > 0`. Inserta en `Abonos(factura, cliente, total, monto, fecha)`.
  - `btn_abrirprovee_Click` (`frm_abonos.vb:171-181`): abre `frm_rpt_factura` para `numfactura = txt_factura.Text`.
- **Acceso a BD (Confirmado):** Lectura de `con_abonos`, `con_detabonos`; inserción en `Abonos`.
- **Reportes (Confirmado):** `frm_rpt_factura` → `rpt_factura.rpt`.
- **Estado global usado (Confirmado):** `conexion`, `cmd_select`, `cmd_insert`, `ds_datos`, `dr_buscar`, `numfactura`.
- **Anomalías detectadas (Confirmado):**
  - **Bug de formato en INSERT (`frm_abonos.vb:139`):** inserta `Me.txt_total.Text` que fue formateado como moneda (`"$ 100.000,00"`) en línea 85 en lugar del valor numérico sin formato.
  - No valida si la factura está `ANULADA` antes de permitir registrar un abono (depende de si `con_abonos` filtra anuladas — **No verificable** desde VB.NET, confirmar en Access).
  - No recarga `dtg_detalleAb` ni actualiza `txt_abono`/`txt_saldo` después de grabar (solo mueve foco `txt_factura.Focus(); txt_saldo.Focus()` lo cual vuelve a disparar `txt_factura_Leave` como efecto secundario si `txt_factura` ya estaba en foco, aunque está `ReadOnly = True`).
  - No registra `codusuarioact` (usuario que recibió el abono) ni método de pago (efectivo/transferencia).
  - Sin manejo `Try/Catch` en `btn_grabar_Click`.
- **Equivalencia web / Mejora UX:** Módulo `/cartera/abonos` (y acceso directo desde el detalle de factura y desde Saldos Pendientes) con búsqueda de factura por número o cliente, bloqueo de abonos sobre facturas anuladas o ya saldadas, registro de usuario y medio de pago, actualización inmediata del saldo e impresión de factura/comprobante de abono.

---

### 12. `frm_saldos` — Consulta de Saldos Pendientes (Cartera)
- **Archivos:** `legacy-vbnet/JafethSoft1.0/frm_saldos.vb` (87 líneas), `frm_saldos.Designer.vb` (340 líneas), `frm_saldos.resx`.
- **Propósito (Confirmado):** Consultar facturas con saldo pendiente por cobrar (filtradas por rango de fechas o todas), visualizar conteo y sumatoria total de saldos, y reimprimir la factura seleccionada.
- **Cómo se abre (Confirmado):** Desde `frm_esc` (`Button10` = `SALDOS`, `frm_esc.vb:517-520`). No está en el `MenuStrip`.
- **Controles relevantes (Confirmado):** `DateTimePicker1` (`Desde`), `DateTimePicker2` (`Hasta`), `btn_consultar`, `btn_todos`, `lbl_nfac` (factura seleccionada), `btn_imprimir`, `DataGrid1` (6 columnas: `FACTURA`, `FECHA`, `CLIENTE`, `TOT. FACTURA`, `TOT. ABONOS`, `SALDO`), `lbl_cantfact`, `txt_total`, `btn_salir`.
- **Eventos y validaciones (Confirmado):**
  - `frm_saldos_Load`: inicializa ambos pickers en `Today`.
  - `btn_consultar_Click` (`frm_saldos.vb:10-40`): ejecuta `SELECT * FROM con_deben WHERE fecha >= datevalue(dtp1 + 5h) AND fecha <= datevalue(dtp2 + 1d)`, suma la columna índice 5 (`SALDO`) en entero `acum`, muestra conteo y total formateado en moneda.
  - `btn_todos_Click` (`frm_saldos.vb:46-76`): ejecuta `SELECT * FROM con_deben` sin filtro de fecha y suma columna 5.
  - `DataGrid1_Click` (`frm_saldos.vb:84-86`): captura columna 0 en `lbl_nfac`.
  - `btn_imprimir_Click` (`frm_saldos.vb:78-82`): asigna `numfactura = lbl_nfac.Text` y abre `frm_rpt_factura`.
- **Acceso a BD (Confirmado):** Lectura de vista/consulta Access `con_deben`.
- **Reportes (Confirmado):** `frm_rpt_factura` → `rpt_factura.rpt`.
- **Estado global usado (Confirmado):** `conexion`, `cmd_select`, `ds_datos`, `numfactura`.
- **Anomalías detectadas (Confirmado):**
  - `btn_imprimir_Click` no valida si el usuario seleccionó una factura (`lbl_nfac` inicia en `"0"`).
  - `DataGrid1_Click` falla con `IndexOutOfRangeException` si la grilla está vacía.
  - Acumulador `acum As Integer` (32-bit, riesgo de overflow o pérdida de decimales).
  - Rango de fechas usa `.AddHours(5)` y `.AddDays(1)` con `datevalue(...)` dependiente de la configuración regional del SO.
  - `txt_total` no es `ReadOnly = True` en el diseñador.
- **Equivalencia web / Mejora UX:** Pantalla `/cartera/saldos` con filtros por cliente, rango de fechas y antigüedad de cartera, acción directa "Registrar Abono" y "Ver/Descargar Factura PDF" en cada fila, exportación a Excel/PDF y KPIs de cartera total.

---

### 13. `frm_diario` — Consulta de Flujo Diario (Ingresos vs Egresos)
- **Archivos:** `legacy-vbnet/JafethSoft1.0/frm_diario.vb` (106 líneas), `frm_diario.Designer.vb` (445 líneas), `frm_diario.resx`.
- **Propósito (Confirmado):** Mostrar el cuadre diario o por rango de fechas comparando los ingresos recaudados (abonos desde `con_adia`) frente a los gastos activos de caja menor (`cajamenor`), calculando el saldo neto del periodo.
- **Cómo se abre (Confirmado):** Desde `frm_esc` (`Button8` = `DIARIO`, `frm_esc.vb:507-510`). No está en el `MenuStrip`.
- **Controles relevantes (Confirmado):** `rbt_hoy`, `rbt_camdia` (`CAMBIAR DIA`), `dtp_inicial`, `dtp_final`, `btn_ok`, `dtg_abonos` (`INGRESOS`), `dtg_egresos` (`EGRESOS`), `lbl_cantfact`, `txt_abonos`, `lbl_egresos`, `txt_gastos`, resumen superior (`GroupBox4`: `txt_ingresos`, `txt_egresos`, `txt_total`).
- **Eventos y validaciones (Confirmado):**
  - `rbt_hoy_CheckedChanged` (`frm_diario.vb:91-98`): fija `dtp_inicial = Today`, `dtp_final = Today` y los deshabilita.
  - `rbt_camdia_CheckedChanged` (`frm_diario.vb:100-105`): habilita ambos pickers.
  - `btn_ok_Click` (`frm_diario.vb:52-90`): carga `con_adia` (columnas `Factura, fecha, cliente, monto`) y `cajamenor` (columnas `numero, fecha, nombre, valor` donde `estado = 'ACTIVO'`), ambos filtrados por `datevalue(dtp_inicial + 5h)` a `datevalue(dtp_final + 1d)`. Suma `acum` (ingresos), `acum2` (egresos) y calcula `txt_total = acum - acum2`.
- **Acceso a BD (Confirmado):** Lectura de `con_adia` y `cajamenor`.
- **Reportes:** Ninguno (ni botón de imprimir).
- **Estado global usado (Confirmado):** `conexion`, `cmd_select` (usa un `ds_data` local).
- **Anomalías detectadas (Confirmado):**
  - `frm_diario_Load` está vacío y en el diseñador ambos `DateTimePicker` tienen fecha quemada `2012-05-01` (`frm_diario.Designer.vb:113, 123`) y ningún `RadioButton` está marcado por defecto.
  - Cuando no hay ingresos (o egresos), `txt_ingresos` (o `txt_egresos`) queda en blanco `""` mientras `txt_abonos` (o `txt_gastos`) muestra `"$0"`.
  - No tiene botón `Salir` (se cierra solo con la `X` de la ventana).
  - No valida `dtp_inicial <= dtp_final`.
  - `TableStyles` de ambas grillas están comentados (muestra nombres crudos de columnas).
- **Equivalencia web / Mejora UX:** Pantalla `/tesoreria/diario` con selector rápido ("Hoy", "Ayer", "Últimos 7 días", "Rango personalizado"), tarjetas KPI (Ingresos, Egresos, Neto de Caja), dos tablas detalladas con links a factura/recibo y opción de exportar reporte de cierre de caja a PDF.

---

### 14. `frm_cajamenor` — Caja Menor / Registro de Gastos (Egresos)
- **Archivos:** `legacy-vbnet/JafethSoft1.0/frm_cajamenor.vb` (714 líneas), `frm_cajamenor.Designer.vb` (350 líneas), `frm_cajamenor.resx`.
- **Propósito (Confirmado):** Emitir recibos de egreso de caja menor con consecutivo automático, conversión del monto a letras, consulta histórica, anulación lógica (`ANULADO`) e impresión de comprobante.
- **Cómo se abre (Confirmado):** Desde `frm_esc` (`btn_cajamenor` = `CAJA MENOR`, `frm_esc.vb:502-505`). No está en el `MenuStrip`.
- **Controles relevantes (Confirmado):** `lbl_recibo` (consecutivo), `lbl_fecha` (reloj en vivo con `Timer1`), `lbl_fecha2` (fecha de recibo consultado), `lbl_estado` (`ACTIVO`/`ANULADO`), `txt_pagadoa`, `txt_valor`, `lbl_letras`, `txt_concepto` (multilínea), `btn_nuevo`, `btn_grabar`, `btn_cancelar`, `btn_imprimir`, `btn_consultar`, `btn_anular`, `btn_salir`.
- **Eventos y validaciones (Confirmado):**
  - `consecutivo()` (`frm_cajamenor.vb:10-22`): `MAX(VAL(numero)) + 1` en `cajamenor`, inicia en `1`.
  - `txt_valor_KeyPress`: solo dígitos; `txt_valor_LostFocus` (`frm_cajamenor.vb:687-700`): exige `Val(txt_valor) >= 1000` y ejecuta `simbolos()` para llenar `lbl_letras`.
  - `btn_grabar_Click` (`frm_cajamenor.vb:569-614`): exige `txt_pagadoa`, `txt_valor`, `txt_concepto` no vacíos; inserta en `cajamenor(numero, nombre, valor, concepto, fecha, letras, estado)`.
  - `btn_consultar_Click` (`frm_cajamenor.vb:636-672`): solicita número por `InputBox`, lee `cajamenor`, muestra estado en verde/rojo y recalcula `simbolos()`.
  - `btn_anular_Click` (`frm_cajamenor.vb:702-713`): pide confirmación y ejecuta `UPDATE cajamenor SET estado = 'ANULADO' WHERE numero = '...'`.
  - `btn_imprimir_Click` (`frm_cajamenor.vb:629-634`): asigna `numfactura = lbl_recibo.Text` y abre `frm_rpt_egreso`.
- **Acceso a BD (Confirmado):** `cajamenor` (SELECT, INSERT, UPDATE).
- **Reportes (Confirmado):** `frm_rpt_egreso` → `rpt_egreso.rpt`.
- **Estado global usado (Confirmado):** `conexion`, `cmd_select`, `cmd_insert`, `cmd_update`, `dr_buscar`, `numfactura` (reutilizada para pasar el número de recibo de egreso).
- **Anomalías detectadas (Confirmado):**
  - `btn_anular` nunca se deshabilita al iniciar el formulario ni al crear un recibo nuevo (se puede pulsar Anular sobre un consecutivo aún no guardado).
  - `btn_grabar_Click` no vuelve a validar `Val(txt_valor) >= 1000` ni llama `simbolos()` si el usuario hizo clic directo sin perder foco previamente en `txt_valor` (podría guardar `"..."` en el campo letras).
  - Código de `simbolos()` duplicado de `frm_facturacion` con errores ortográficos propios (`"SIECIENTOS"`, `"DOCIENTOS"`, `"TRECIENTOS"`, `"ONCEMIL"`, `"UNMIL"`, `"VENTI"`).
  - `Me.txt_pagadoa.ReadOnly = True/False` aparece duplicado en 5 lugares (`frm_cajamenor.vb:540-541, 559-560, 606-607, 623-624, 661-662`).
  - No registra qué usuario creó ni anuló el egreso.
- **Equivalencia web / Mejora UX:** Módulo `/tesoreria/caja-menor` con listado de egresos filtrable por fecha, beneficiario y estado, creación con conversión robusta número-a-letras en backend, anulación con motivo y auditoría de usuario, y descarga PDF del comprobante de egreso.

---

### 15. `frm_ventascliente` — Consulta de Ventas por Cliente
- **Archivos:** `legacy-vbnet/JafethSoft1.0/frm_ventascliente.vb` (611 líneas), `frm_ventascliente.resx`.
- **Propósito (Confirmado):** Consultar las facturas emitidas en un rango de fechas para todos los clientes o un cliente específico, mostrando total facturado, abonado y saldo por factura, conteo de facturas y sumatoria de ventas, además de reimprimir la factura seleccionada.
- **Cómo se abre (Confirmado):** Desde `frm_esc` (`Button9` = `VENTAS CLIENTE`, `frm_esc.vb:512-515`). No está en el `MenuStrip`.
- **Controles relevantes (Confirmado):** `rb_todos`, `rb_selcli` (`Seleccionar`), `cmb_clientes`, `DateTimePicker1` (`Desde`), `DateTimePicker2` (`Hasta`), `lbl_difer` (texto manual de diferencia entre fechas), `btn_consultar`, `btn_cancelar`, `lbl_nfac`, `btn_imprimir`, `btn_salir`, `DataGrid1` (6 columnas: `FACTURA`, `FECHA`, `CLIENTE`, `TOTAL FACT.`, `TOT. ABONOS`, `SALDO`), `lbl_cantfact`, `txt_total`.
- **Eventos y validaciones (Confirmado):**
  - `frm_ventascliente_Load` (`frm_ventascliente.vb:436-451`): carga `clientes` ordenados por `nombre`, selecciona `rb_todos`, fija `MaxDate = Today` (y `Today.AddHours(1)` en `DateTimePicker2`).
  - `DateTimePicker1_CloseUp`: ajusta `DateTimePicker2.MinDate = DateTimePicker1.Value`.
  - `DateTimePicker2_CloseUp` (`frm_ventascliente.vb:467-536`): calcula manualmente texto de diferencia en días/meses/años en `lbl_difer`.
  - `btn_consultar_Click_1` (`frm_ventascliente.vb:538-573`): consulta vista `con_saldos` filtrando por `datevalue(dtp1 + 5h)` a `datevalue(dtp2 + 1d)` y, si `rb_selcli` está activo, `AND Cliente = '<nombre>'`. Suma columna 3 (`TOTAL FACT.`).
  - `DataGrid1_Click`: guarda columna 0 en `lbl_nfac`.
  - `btn_imprimir_Click_1` (`frm_ventascliente.vb:586-601`): imprime la factura individual seleccionada con `frm_rpt_factura`. Luego llena globales `swcli`, `fecha1`, `fecha2`, `cliente` para un reporte consolidado comentado (`frm_rpt_ventas_cli`).
- **Acceso a BD (Confirmado):** Lectura de `clientes` y vista `con_saldos`.
- **Reportes (Confirmado):** `frm_rpt_factura` → `rpt_factura.rpt`. (Reporte consolidado `frm_rpt_ventas_cli` comentado/inexistente).
- **Estado global usado (Confirmado):** `conexion`, `cmd_select`, `ds_datos`, `numfactura`, `swcli`, `fecha1`, `fecha2`, `cliente`.
- **Anomalías detectadas (Confirmado):**
  - Filtra por **nombre** del cliente (`Cliente = Me.cmb_clientes.Text`) en vez de código; falla si hay homónimos o comillas simples en el nombre.
  - No valida si el usuario seleccionó un cliente cuando `rb_selcli.Checked = True`.
  - `DateTimePicker2_CloseUp` no cubre casos donde `año1 <> año2` con meses o días distintos (deja `lbl_difer` sin actualizar) y asume meses fijos de 30 días.
  - `btn_imprimir_Click_1` no valida que `lbl_nfac <> "0"`.
- **Equivalencia web / Mejora UX:** Pantalla `/reportes/ventas-cliente` con filtro por cliente (por ID con autocompletado), rango de fechas, estado de factura, totales de facturado/recaudado/saldo, descarga PDF individual de cada factura y exportación del resumen consolidado (recuperando la intención del reporte comentado).

---

### 16. `frm_rpt_factura` — Visor Crystal Report de Factura
- **Archivos:** `legacy-vbnet/JafethSoft1.0/frm_rpt_factura.vb` (92 líneas), `frm_rpt_factura.resx`.
- **Propósito (Confirmado):** Cargar los datos de la factura indicada en la variable global `numfactura` desde la consulta `con_repfactura` y renderizar el reporte `rpt_factura.rpt` en `CrystalReportViewer`.
- **Cómo se abre (Confirmado):** Modal maximizado desde `frm_facturacion`, `frm_abonos`, `frm_saldos`, `frm_ventascliente`.
- **Controles relevantes (Confirmado):** `crv_factura` (`CrystalDecisions.Windows.Forms.CrystalReportViewer`, `DisplayGroupTree = False`).
- **Eventos y lógica (Confirmado):** `frm_rpt_factura_Load` (`frm_rpt_factura.vb:77-91`): ejecuta `SELECT * FROM con_repfactura WHERE a.numero = '<numfactura>'`, llena `ds_fact.Tables("factura")`, enlaza `reporte.SetDataSource(...)` (`rpt_factura`) y muestra en `crv_factura`.
- **Acceso a BD (Confirmado):** Lectura de vista/consulta `con_repfactura` (notar el alias interno `a.numero` requerido por la definición de la consulta en Access).
- **Reportes (Confirmado):** `rpt_factura.rpt` (clase generada `rpt_factura`).
- **Estado global usado (Confirmado):** `conexion`, `cmd_select`, `numfactura`.
- **Anomalías detectadas (Confirmado):** Ejecuta `cmd_select.ExecuteNonQuery()` innecesariamente antes de `da_fact.Fill(...)` (línea 81). Sin manejo `Try/Catch`.
- **Equivalencia web / Mejora UX:** Endpoint REST `GET /api/facturas/{numero}/pdf` que genera PDF con JasperReports (`rpt_factura.jrxml`) y lo visualiza en modal/nueva pestaña del navegador o descarga directa.

---

### 17. `frm_rpt_fact_cont` — Visor Crystal Report de Factura Contado (NO INVOCADO)
- **Archivos:** `legacy-vbnet/JafethSoft1.0/frm_rpt_fact_cont.vb` (23 líneas), `frm_rpt_fact_cont.Designer.vb` (62 líneas), `frm_rpt_fact_cont.resx`.
- **Propósito (Confirmado):** Visor dedicado para el reporte `rpt_factura_cont.rpt` usando la misma consulta `SELECT * FROM con_repfactura WHERE a.numero = '<numfactura>'`.
- **Cómo se abre (Confirmado):** **Actualmente no es invocado desde ningún archivo del proyecto.** En `frm_facturacion.btn_imprimir_Click` (`frm_facturacion.vb:2200-2206`), tanto la rama `CONTADO` como la rama `Else` instancian `frm_rpt_factura`.
- **Controles / BD / Reportes (Confirmado):** `crv_factura` (`CrystalReportViewer`), lectura de `con_repfactura`, reporte `rpt_factura_cont.rpt`.
- **Estado global usado (Confirmado):** `conexion`, `cmd_select`, `numfactura`.
- **Pregunta abierta:** ¿El negocio requiere actualmente un formato impreso diferenciado para facturas de `CONTADO` (`rpt_factura_cont.rpt`) respecto a facturas a crédito (`rpt_factura.rpt`), o se unificó intencionalmente en un solo formato?
- **Equivalencia web:** Si se confirma que está obsoleto, no migrar; si se requiere diferencia visual (ej. ocultar sección de saldo/abono en contado), parametrizar la plantilla JasperReports única o crear plantilla específica según decisión de negocio.

---

### 18. `frm_rpt_egreso` — Visor Crystal Report de Comprobante de Egreso
- **Archivos:** `legacy-vbnet/JafethSoft1.0/frm_rpt_egreso.vb` (22 líneas), `frm_rpt_egreso.Designer.vb` (60 líneas), `frm_rpt_egreso.resx`.
- **Propósito (Confirmado):** Cargar el registro del recibo de caja menor identificado por la variable global `numfactura` y renderizar `rpt_egreso.rpt` en `CrystalReportViewer`.
- **Cómo se abre (Confirmado):** Modal maximizado desde `frm_cajamenor.btn_imprimir_Click` (`frm_cajamenor.vb:629-634`).
- **Controles relevantes (Confirmado):** `crv_factura` (`CrystalReportViewer`).
- **Eventos y lógica (Confirmado):** `frm_rpt_egreso_Load` (`frm_rpt_egreso.vb:7-21`): ejecuta `SELECT * FROM cajamenor WHERE numero = '<numfactura>'`, llena `ds_fact.Tables("egreso")`, enlaza `rpt_egreso` y lo muestra.
- **Acceso a BD (Confirmado):** Lectura de `cajamenor`.
- **Reportes (Confirmado):** `rpt_egreso.rpt` (clase generada `rpt_egreso`).
- **Estado global usado (Confirmado):** `conexion`, `cmd_select`, `numfactura`.
- **Anomalías detectadas (Confirmado):** Reutiliza la variable global `numfactura` para el número de recibo de egreso; ejecuta `cmd_select.ExecuteNonQuery()` innecesariamente (línea 11); sin `Try/Catch`.
- **Equivalencia web / Mejora UX:** Endpoint REST `GET /api/egresos/{numero}/pdf` generado con JasperReports (`rpt_egreso.jrxml`).
