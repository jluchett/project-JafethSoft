---
name: winforms-analysis
description: Inspecciona formularios Windows Forms (.vb, .Designer.vb, .resx), inventaría controles, grids, eventos, navegación MDI/modal y flujos de trabajo de usuario, y diseña especificaciones funcionales para su equivalente web moderno sin pérdida de capacidad operativa. Usar cuando el usuario pida analizar pantallas WinForms, extraer campos y validaciones de formularios, mapear navegación entre ventanas o rediseñar interfaces de escritorio hacia web.
---

# Análisis de Formularios Windows Forms y Diseño de Equivalencia Web

## Alcance
* **Incluye:** Inspección conjunta de `.vb`, `.Designer.vb` y `.resx`; inventario exhaustivo de controles, grids, menús, diálogos y componentes de terceros; reconstrucción de navegación (MDI, modales, asistentes); trazabilidad evento → lógica → datos → estado; y especificación funcional de la interfaz web equivalente con mejoras UX.
* **Excluye:** Modificación de los formularios originales en VB.NET, ingeniería inversa profunda de código no visual/COM (cubierta por `vbnet-legacy-analysis`) e implementación final de código React/CSS (cubierta por `react-uiux` y `design-system`).

## Reglas Críticas (Invariantes)
1. **Cero traducción mecánica 1:1 (Workflow-First, No Pixel-Porting):** Nunca convertir mecánicamente un formulario WinForms a una página web replicando su distribución física sin comprender el flujo de trabajo real del usuario. Rediseñar agrupaciones, pasos y controles para aprovechar la web sin sacrificar ni una sola capacidad funcional, regla de negocio o dato requerido.
2. **Lectura obligatoria de la tríada de archivos:** Nunca analizar un formulario leyendo únicamente `.vb` o `.Designer.vb` por separado. Inspeccionar siempre juntos:
   * `.Designer.vb` (jerarquía de controles, `TabIndex`, `MaxLength`, `ReadOnly`, `Enabled`, `Visible`, enlaces de datos y `Handles`).
   * `.vb` (mutaciones dinámicas en `Load`/`Shown`, validaciones, manejo de eventos y flujo de estado).
   * `.resx` (etiquetas, textos de ayuda, iconos, imágenes embebidas y recursos localizados).
3. **Preservación de ergonomía y velocidad operativa:** En aplicaciones de escritorio de oficina, los usuarios dependen de la navegación rápida por teclado (`TabIndex`, `Enter` como tabulador, `AcceptButton`, `CancelButton`, teclas de función `F1–F12`). Toda propuesta web debe conservar atajos clave y eficiencia de captura sin obligar a clics innecesarios.
4. **Inmutabilidad y trazabilidad:** No modificar archivos de origen. Cada formulario y acción relevante debe quedar vinculado con su ID correspondiente en la matriz de trazabilidad (`migration-validation`).
5. **Visibilidad de estado implícito:** Identificar cómo el formulario distingue modos operativos (ej. `Nuevo`, `Edición`, `Consulta`, `Solo Lectura`, cambios sin guardar/`IsDirty`) mediante variables privadas o estado de controles, y explicitarlo en la especificación web.

## Procedimiento de Ejecución

### Fase 1: Inspección Integral de la Tríada (`.Designer.vb` + `.vb` + `.resx`)
* **Configuración del formulario:** Registrar título (`Text`), tamaño/posición inicial, propiedades de ventana (`FormBorderStyle`, `MaximizeBox`, `ControlBox`), botones por defecto (`AcceptButton`, `CancelButton`), captura global de teclado (`KeyPreview`) y orden de tabulación (`TabIndex`).
* **Inicialización dinámica:** Revisar `Form_Load` y `Form_Shown` para detectar controles que cambian de visibilidad, habilitación, origen de datos o permisos según el usuario o parámetros de entrada al abrirse.

### Fase 2: Inventario de Controles, Grids y Componentes Especiales
Catalogar todos los elementos interactivos e informativos del formulario:
* **Controles de entrada y selección:** `TextBox`, `MaskedTextBox`, `NumericUpDown`, `DateTimePicker`, `ComboBox` (incluyendo modo `DropDown` vs `DropDownList` y carga de ítems), `ListBox`, `CheckBox`, `RadioButton`.
* **Contenedores y organización visual:** `TabControl` (pestañas y lógica al cambiar de pestaña `SelectedIndexChanged`), `GroupBox`, `Panel`, `SplitContainer`, `FlowLayoutPanel`.
* **Grids de datos (`DataGridView` y terceros):** Documentar columnas visibles/ocultas, columnas calculadas, edición directa en celda vs. solo lectura, eventos de celda (`CellClick`, `CellDoubleClick`, `CellEndEdit`, `CellValidating`), ordenamiento y formato condicional por fila/celda.
* **Comandos, diálogos y componentes externos:** `MenuStrip`, `ToolStrip`, `ContextMenuStrip` (menús contextuales con clic derecho, frecuentemente ocultos a simple vista), `OpenFileDialog`, `SaveFileDialog`, `PrintDialog`, `MessageBox`, `CrystalReportViewer` y controles de terceros (DevExpress, Infragistics, Telerik, ActiveX).

### Fase 3: Reconstrucción de Navegación, Modalidad y Flujos de Trabajo
* **Topología de ventanas:** Identificar si el formulario opera como contenedor MDI (`IsMdiContainer`), ventana hija MDI (`MdiParent`), formulario independiente (`Show()`) o diálogo bloqueante (`ShowDialog()`).
* **Paso de contexto entre pantallas:** Documentar qué parámetros recibe el formulario al abrirse (constructores sobrecargados, propiedades públicas asignadas antes de `ShowDialog()`) y qué devuelve al cerrarse (`DialogResult.OK/Cancel`, propiedades de retorno o refresco del formulario padre).
* **Secuencias de trabajo (*User Journeys*):** Reconstruir el flujo completo de tareas (ej. *Buscar registro → Abrir detalle modal → Editar ítems en grid → Confirmar → Imprimir comprobante*), identificando cuellos de botella o ventanas encadenadas innecesarias en el diseño original.

### Fase 4: Relación Evento → Lógica → Datos → Cambio de Estado
Para cada acción del usuario, trazar la cadena completa de ejecución:
1. **Disparador UI:** Control y evento exacto (`btnGuardar_Click`, `txtCodigo_Validating`, `dgvDetalle_CellDoubleClick`, `Form_KeyDown`).
2. **Validaciones previas:** Comprobaciones de obligatoriedad, formato, rangos, stock/saldo o existencia en BD antes de ejecutar la acción.
3. **Operación y persistencia:** Métodos invocados, consultas SQL (`SELECT`, `INSERT`, `UPDATE`, `DELETE`), transacciones y actualización de variables o controles.
4. **Transición de estado UI:** Qué controles se bloquean/desbloquean, qué mensajes se muestran, si se limpia el formulario o si se cierra la ventana.

### Fase 5: Diseño de Equivalencia Web y Mejoras UX
Traducir la ficha funcional del formulario a una propuesta web moderna alineada con `react-uiux` y `design-system`:
* **Consolidación o descomposición inteligente:** Decidir con criterio UX si el formulario debe convertirse en una vista completa, una ruta maestro-detalle, un panel lateral (*Drawer*), un modal de confirmación o un asistente por pasos (*Stepper*).
* **Mejoras de usabilidad sin pérdida funcional:** Reemplazar `ComboBox` saturados por selectores con búsqueda asíncrona (*Combobox/Autocomplete*), transformar `DataGridView` extensos en tablas con filtros persistentes y paginación, y sustituir cadenas de `MessageBox` por validaciones en línea y notificaciones claras.

## Matriz de Transformación UX (WinForms → Web Moderna)

| Patrón en Windows Forms | Equivalente Web Recomendado | Consideración Crítica para No Perder Capacidad |
| :--- | :--- | :--- |
| **Contenedor MDI + `MenuStrip` / `ToolStrip`** | `AppShell` con barra lateral (`Sidebar`), barra superior (`Topbar`) y navegación por rutas URL | Permitir abrir múltiples registros en pestañas del navegador o vistas divididas si el usuario compara pantallas simultáneamente. |
| **Cadena de `ShowDialog()` (Modales anidados)** | Vista dedicada de detalle o panel lateral (`Drawer`) + modal único para confirmaciones críticas | Evitar modales sobre modales en web; conservar el contexto del listado mediante parámetros de URL (`searchParams`). |
| **`DataGridView` con edición en línea y menús contextuales** | Tabla empresarial con acciones por fila explícitas, edición inline o formulario lateral | Hacer visibles las acciones que antes estaban ocultas en `ContextMenuStrip` (clic derecho) y mantener navegación con teclado. |
| **`TabControl` con decenas de campos dispersos** | Secciones estructuradas con anclas, acordeones o asistente por pasos (`Stepper`) | Mantener visibilidad clara de errores de validación en pestañas/pasos inactivos para que el usuario sepa dónde corregir. |
| **`ComboBox` cargado con cientos/miles de registros** | Selector con búsqueda incremental (*Autocomplete / Async Select*) | Permitir búsqueda tanto por código/ID exacto como por descripción, tal como hacen los operadores expertos en escritorio. |
| **`AcceptButton` / `CancelButton` y teclas `F1–F12`** | Atajos de teclado accesibles (`Enter` para enviar, `Escape` para cerrar, atajos documentados) | Asegurar que `Enter` en campos de búsqueda ejecute el filtro sin disparar envíos accidentales de formularios. |
| **`CrystalReportViewer` / `PrintDocument`** | Previsualización PDF en visor integrado o descarga directa (`jasperreports-pdf`) | Mantener opciones de impresión rápida y exportación con los mismos filtros aplicados en pantalla. |

## Entregable Estandarizado por Formulario
Generar una ficha estructurada con las siguientes **10 secciones obligatorias** para cada formulario analizado:

1. **Identificación y Propósito:** Nombre técnico (`frmNombre`), título visible, rol funcional dentro del sistema y objetivo de negocio que resuelve.
2. **Usuarios y Contexto de Uso:** Perfiles/roles que lo operan, frecuencia de uso (esporádico vs. captura intensiva diaria) y permisos requeridos.
3. **Inventario de Campos y Controles:** Tabla con `Control WinForms`, `Etiqueta (.resx)`, `Tipo de Dato`, `Obligatorio`, `Longitud/Rango`, `Estado Inicial` (`Enabled`/`ReadOnly`/`Visible`) y `Control Web Equivalente`.
4. **Acciones y Eventos:** Catálogo de botones, menús, atajos de teclado y eventos relevantes (`Click`, `Validating`, `DoubleClick`, `KeyDown`) con su comportamiento asociado.
5. **Validaciones:** Reglas de validación a nivel de campo (en tiempo real / `Validating`) y a nivel de formulario antes de guardar o procesar, incluyendo mensajes exactos.
6. **Fuentes de Datos:** Tablas, vistas, consultas SQL o procedimientos almacenados que alimentan el formulario, combos y grids, así como las entidades que modifica.
7. **Salidas y Reportes:** Efectos visibles, archivos generados, reportes Crystal Reports vinculados (`.rpt` y parámetros) o impresiones directas.
8. **Dependencias y Navegación:** Formulario padre que lo invoca, parámetros de entrada recibidos, formularios hijos/modales que abre, estado global compartido (`Module`) y valores devueltos.
9. **Reglas de Negocio y Modos de Estado:** Cálculos, automatismos entre controles (ej. cascada de combos, autocalculados) y comportamiento según estado (`Nuevo`, `Edición`, `Consulta`).
10. **Propuesta Web y Criterios de Aceptación:** Diseño de pantalla web equivalente (layout, componentes, mejoras UX justificadas) y criterios de aceptación observables (*Dado / Cuando / Entonces*) que garanticen cero pérdida de capacidad funcional.