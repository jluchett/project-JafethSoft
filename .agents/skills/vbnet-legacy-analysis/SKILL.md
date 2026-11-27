---
name: vbnet-legacy-analysis
description: Analiza código fuente heredado en Visual Basic .NET 2008 (.sln, .vbproj, .vb, .Designer.vb, .resx, App.config) mediante ingeniería inversa estática para extraer reglas de negocio, flujos de eventos, acceso a datos ADO.NET/OleDb, dependencias COM/Crystal Reports y efectos secundarios verificables. Usar cuando el usuario pida auditar, documentar, entender o preparar la migración de una aplicación legacy VB.NET.
---

# Análisis e Ingeniería Inversa de Código Heredado VB.NET 2008

## Alcance
* **Incluye:** Inspección de soluciones y proyectos (`.sln`, `.vbproj`), configuración (`App.config`, `My.Settings`), formularios WinForms (`*.vb` y `*.Designer.vb`), módulos globales (`Module`), clases, acceso a datos (`OleDb`, `SqlClient`, `DataSet`/`TableAdapter`), invocaciones a Crystal Reports, interoperabilidad COM/Win32, extracción de reglas de negocio y detección de trampas semánticas de VB.NET.
* **Excluye:** Modificación o refactorización del código fuente original en VB.NET, ejecución de cambios sobre bases de datos productivas y suposición de reglas de negocio no respaldadas por evidencia en el código.

## Reglas Críticas (Invariantes)
1. **Inmutabilidad absoluta del código fuente legado:** Tratar la solución VB.NET 2008 como estrictamente de solo lectura. Prohibido editar, formatear, renombrar o eliminar archivos `.sln`, `.vbproj`, `.vb`, `.Designer.vb` o `.resx` de origen.
2. **Clasificación epistémica obligatoria:** Toda regla, flujo o efecto secundario extraído debe etiquetarse explícitamente como:
   * **`[CONFIRMADO]`:** Comportamiento probado directamente mediante lectura completa de la ruta de ejecución en el código.
   * **`[INFERIDO]`:** Comportamiento deducido por nombres de variables, estructura parcial o convenciones, sujeto a validación funcional.
   * **`[DESCONOCIDO]`:** Comportamiento opaco que depende de triggers/procedimientos almacenados externos, DLLs compiladas sin fuente, archivos externos o estado en tiempo de ejecución no visible.
3. **Cero equivalencia ingenua VB.NET ↔ Java / SQL:** Nunca asumir traducción 1:1 de tipos, operadores o funciones estándar. Documentar explícitamente coerciones implícitas (`Option Strict Off`), comparaciones de texto (`Option Compare Text`), redondeo bancario (`Math.Round`), valores por defecto de `Nothing` y mutaciones por referencia (`ByRef`).
4. **Preservación de lógica aparentemente duplicada:** Nunca descartar ni unificar manejadores de eventos o rutinas copiadas entre formularios sin auditar línea por línea si difieren en variables globales de `Module`, parámetros ocultos o efectos secundarios.
5. **Trazabilidad exacta a evidencia:** Toda afirmación técnica debe incluir su referencia precisa: `Archivo.vb :: Clase/Módulo :: Método/Evento (Líneas X–Y)`.

## Procedimiento de Ejecución

### Fase 1: Inspección de Solución, Proyecto y Configuración
* **Estructura y compilación:** Examinar `.sln` y cada `.vbproj` para identificar versión de .NET Framework (`v2.0` / `v3.5`), formulario de inicio (`StartupObject`), referencias de ensamblados, librerías de terceros y referencias COM (`Interop.*`).
* **Directivas del compilador (Crítico):** Verificar a nivel de proyecto y cabecera de archivo:
  * `Option Strict On/Off` (si está `Off`, existen conversiones implícitas silenciosas en tiempo de ejecución).
  * `Option Explicit On/Off` (si está `Off`, pueden existir variables creadas implícitamente al vuelo).
  * `Option Compare Binary/Text` (si está `Text`, operadores como `=` y `Like` son insensibles a mayúsculas/minúsculas y acentos).
* **Configuración y recursos:** Inventariar cadenas de conexión y claves en `App.config` / `Web.config`, propiedades en `My.Settings`, archivos `.resx` y constantes globales.

### Fase 2: Mapeo de Artefactos, Eventos y Estado Compartido
* **Separación código vs. diseñador:** Analizar `*.Designer.vb` exclusivamente para verificar qué controles existen, sus propiedades restrictivas (`MaxLength`, `ReadOnly`, `Enabled`, `Visible`), orígenes enlazados (`DataSource`, `BindingSource`) y enlaces de eventos (`Handles Control.Evento`, `AddHandler`).
* **Grafo de llamadas desde puntos de entrada:** Trazar la ejecución desde `Sub Main`, `Form_Load`, `Form_Shown`, eventos `Click`, cambios de selección (`SelectedIndexChanged`), validación (`Validating`), teclas (`KeyDown`) y temporizadores (`Timer.Tick`).
* **Estado mutable global:** Identificar todas las variables `Public` o `Friend` declaradas dentro de bloques `Module` o propiedades `Shared` en clases, documentando qué formularios las escriben y cuáles las leen (acoplamiento oculto).

### Fase 3: Auditoría de Acceso a Datos, SQL y Dependencias Externas
* **Capa de datos ADO.NET:** Localizar instancias de `OleDbConnection`, `OleDbCommand`, `OleDbDataAdapter`, `SqlConnection`, `DataSet` tipados (`.xsd`), `DataTable` y `DataRow`.
* **Extracción de SQL:** Reconstruir consultas SQL embebidas (incluyendo SQL concatenado dinámicamente con variables), llamadas a procedimientos almacenados (`CommandType.StoredProcedure`) y manejo explícito de transacciones (`BeginTransaction`, `Commit`, `Rollback`).
* **Dependencias periféricas e informes:** Identificar llamadas a Crystal Reports (`ReportDocument`, `CrystalReportViewer`, rutas de `.rpt` y parámetros pasados), impresión directa (`PrintDocument`), automatización Office (`Excel.Application`, `Word.Application`), operaciones de archivos (`System.IO`, `My.Computer.FileSystem`) y llamadas API Win32 (`Declare Function` / `DllImport`).

### Fase 4: Extracción de Reglas de Negocio y Efectos Secundarios
* **Reglas y cálculos:** Aislar validaciones de entrada, fórmulas aritméticas, reglas de redondeo, generación de consecutivos/folios y máquinas de estado implícitas en banderas booleanas o cadenas.
* **Control de errores heredado:** Auditar bloques `Try...Catch` (detectando bloques `Catch` vacíos que ocultan errores silenciosamente) y patrones heredados de VB6 como `On Error Resume Next` o `On Error GoTo`, que alteran el flujo normal ante excepciones.
* **Efectos secundarios:** Documentar toda mutación provocada por cada evento: inserciones/actualizaciones/borrados en BD, escritura de archivos, lanzamiento de impresión/PDF y cambios en variables globales.

### Fase 5: Registro de Trampas Semánticas y Validación Epistémica
* Revisar cada regla extraída frente a la matriz de trampas semánticas de VB.NET para señalar riesgos de migración hacia Java / Spring Boot / PostgreSQL.
* Clasificar todos los hallazgos en `[CONFIRMADO]`, `[INFERIDO]` o `[DESCONOCIDO]` y formular preguntas concretas para resolver cada punto inferido o desconocido antes de codificar el nuevo sistema.

## Matriz de Trampas Semánticas (VB.NET 2008 → Java / PostgreSQL)

| Construcción VB.NET 2008 | Comportamiento Real en VB.NET | Riesgo al Migrar a Java / PostgreSQL |
| :--- | :--- | :--- |
| `Nothing` en tipos por valor (`Integer`, `Date`, `Boolean`) | Equivale al valor por defecto (`0`, `#01/01/0001#`, `False`), no a referencia nula. | Confundir `NULL` de base de datos con `0` o fechas centinela si no se usa `Nullable(Of T)` / `DBNull.Value`. |
| `Math.Round(valor, 2)` | Usa redondeo bancario (*Round-to-Even* / `MidpointRounding.ToEven`) por defecto. | Diferencias de centavos frente a `RoundingMode.HALF_UP` en Java o `ROUND()` en PostgreSQL. |
| `Option Compare Text` | `cadenaA = cadenaB` ignora mayúsculas/minúsculas; `"" = Nothing` evalúa a `True`. | Fallos de búsqueda o validación en Java (`equals` sensible a mayúsculas y lanza NPE sobre `null`). |
| `Mid(s, pos, len)` / `InStr(s, sub)` | Índices **basados en 1** (`1` es el primer carácter); `InStr` retorna `0` si no encuentra. | Errores *off-by-one* al traducir a `String.substring()` o `indexOf()` (basados en 0) en Java. |
| Parámetros `ByRef` (implícito en algunos eventos/rutinas) | Modificar el parámetro dentro del método altera la variable original del llamador. | En Java los argumentos se pasan por valor; una mutación interna se pierde si no se retorna explícitamente. |
| `On Error Resume Next` | Ignora la excepción y continúa ejecutando la instrucción siguiente como si nada hubiera fallado. | Traducirlo con un `try/catch` global aborta el flujo prematuramente en lugar de omitir solo la línea fallida. |
| Variables `Public` en `Module` | Actúan como estado global mutable compartido en toda la sesión de escritorio. | En backend web multiusuario (`Spring Boot`), el estado global rompe el aislamiento entre sesiones concurrentes. |
| Operador `/` vs `\` y `&` vs `+` | `/` siempre divide en punto flotante (`Double`), `\` es división entera; `&` fuerza concatenación de strings. | Coerciones numéricas o concatenaciones inesperadas cuando `Option Strict` está desactivado. |

## Entregables que Debe Generar el Agente
1. **Inventario Técnico de Solución:** Resumen de proyectos, framework, directivas (`Option Strict/Compare`), cadenas de conexión, configuraciones y librerías/COM detectadas.
2. **Mapa de Formularios, Módulos y Grafo de Llamadas:** Estructura de pantallas, controles clave, estado global compartido (`Module`) y secuencia de llamadas por evento.
3. **Catálogo de Reglas de Negocio y Efectos Secundarios:** Listado estructurado de reglas, validaciones, fórmulas y mutaciones en BD, cada una con su etiqueta (`[CONFIRMADO]`, `[INFERIDO]`, `[DESCONOCIDO]`) y cita exacta (`Archivo.vb :: Método :: Líneas`).
4. **Inventario de Datos, SQL y Reportes:** Consultas SQL extraídas, tablas/procedimientos tocados, invocaciones a Crystal Reports (`.rpt` y parámetros) y operaciones de archivos/impresión.
5. **Registro de Riesgos Semánticos y Preguntas Abiertas:** Alertas sobre comportamientos sutiles de VB.NET 2008 y cuestionario puntual para validar puntos `[INFERIDO]` o `[DESCONOCIDO]` con el arquitecto o usuario experto.
