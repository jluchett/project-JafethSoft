---
name: jasperreports-pdf
description: Analiza reportes de Crystal Reports (.rpt), extrae su estructura, consultas y fórmulas, y diseña plantillas JasperReports (.jrxml) con generación PDF en backend Java. Usar cuando el usuario pida migrar reportes Crystal Reports, crear o depurar plantillas JRXML, configurar subreportes, resolver fuentes en PDF o implementar exportación de reportes en Java/Spring Boot.
---

# Migración de Crystal Reports a JasperReports PDF

## Alcance
* **Incluye:** Ingeniería inversa de archivos `.rpt`, mapeo de bandas y fórmulas a `.jrxml`, optimización de consultas SQL y contratos de datos, empaquetado de fuentes (*Font Extensions*), integración de exportación PDF en backend Java y conciliación visual/numérica frente a Crystal Reports.
* **Excluye:** Conversión automática 1:1 de `.rpt` a `.jrxml` y retiro o sustitución de reportes vigentes en producción sin aprobación explícita.

## Reglas Críticas (Invariantes)
1. **Reingeniería explícita (sin conversión mágica):** Nunca afirmar que existe conversión automática fiel de `.rpt` a `.jrxml`. Crystal Reports y JasperReports poseen motores de bandas, evaluación de fórmulas y paginación distintos; todo `.jrxml` se rediseña y verifica manualmente.
2. **Seguridad SQL estricta (Zero SQL Injection):** Usar exclusivamente parámetros tipados de Jasper (`$P{nombreParam}`) compilados como `PreparedStatement`. Prohibido usar `$P!{...}` con entrada directa del usuario; reservar `$P!{...}` únicamente para fragmentos estructurales validados contra una lista blanca en backend.
3. **Font Extensions obligatorias:** Nunca depender de fuentes instaladas en el sistema operativo del servidor (ej. `Arial` o `Calibri` ausentes en contenedores Linux, provocando truncamientos y desbordes). Empaquetar fuentes con licencia verificada en el classpath mediante `jasperreports_extension.properties` y su XML de definición tipográfica.
4. **Respeto a activos corporativos:** Esperar logotipos oficiales, dimensiones de papel y estándares visuales del usuario antes de cerrar el diseño final; utilizar marcadores neutros provisionales si aún no se entregan.
5. **Coexistencia y aprobación de corte:** No reemplazar ni desactivar el reporte Crystal Reports vigente hasta completar la conciliación con casos representativos y recibir aprobación explícita.

## Procedimiento de Ejecución

### Fase 1: Inventario e Ingeniería Inversa del `.rpt`
Documentar la anatomía completa del reporte origen antes de escribir JRXML:
* **Metadatos y origen de datos:** Tablas, vistas, procedimientos almacenados o comandos SQL embebidos.
* **Parámetros y filtros:** Nombre, tipo de dato, obligatoriedad, valores por defecto y rangos.
* **Estructura y cálculos:** Grupos y niveles de ordenamiento, campos de fórmula (`@Formula`), totales acumulados (`Running Totals` / `#RTotal`), totales generales y expresiones de supresión condicional (`Suppress`).
* **Dependencias y formato:** Subreportes incrustados (y parámetros vinculados entre maestro y subreporte), imágenes, códigos de barras y fuentes tipográficas empleadas.

### Fase 2: Desacoplamiento de Datos y Semántica
* **Mover complejidad a la capa de datos:** Trasladar cálculos complejos, uniones y reglas de negocio desde fórmulas visuales hacia consultas SQL optimizadas (CTEs, `CASE`, `COALESCE`, funciones de ventana) o DTOs en Java (`JRBeanCollectionDataSource`), manteniendo el JRXML enfocado en presentación.
* **Tipado estricto de campos:** Mapear montos financieros a `java.math.BigDecimal`, fechas puras a `java.time.LocalDate` (o `java.sql.Date`), marcas de tiempo con zona horaria a `java.time.OffsetDateTime` / `java.sql.Timestamp` y conteos a `Integer`/`Long`.
* **Manejo explícito de nulos:** Definir comportamiento ante `NULL` (`isBlankWhenNull="true"` o valores por defecto controlados) para evitar textos `"null"` impresos en el PDF.

### Fase 3: Especificación Física, Tipografía y Activos
* **Geometría de página:** Fijar tamaño estándar (`LETTER`, `A4` u otro requerido) en puntos (`72 pt = 1 pulgada`), orientación (`Portrait` / `Landscape`) y márgenes exactos descontando el área útil (`columnWidth = pageWidth - leftMargin - rightMargin`).
* **Tipografía y licenciamiento:** Validar licencias de uso en servidor (preferir familias libres métricamente compatibles como *Liberation Sans* / *Carlito* o fuentes corporativas licenciadas) y configurar el paquete **Font Extension** para incrustar los `.ttf` dentro del PDF (`isPdfEmbedded="true"`).
* **Activos gráficos:** Incorporar logotipos en formato vectorial (SVG) o PNG de alta resolución (`300 DPI`) gestionados mediante parámetros o rutas relativas del classpath, nunca rutas absolutas del disco local.

### Fase 4: Diseño de Plantilla `.jrxml`
* **Estructuración por bandas:** Mapear cada sección del reporte evitando bandas innecesariamente altas y manteniendo alineación estricta en rejilla (sin solapamientos de elementos, ya que degradan la exportación).
* **Control de flujo y paginación:**
  * Configurar `textAdjust="StretchHeight"` en campos de texto variable para evitar truncamientos.
  * Usar `splitType="Prevent"` en bandas de detalle/grupo cuando deba evitarse partir un bloque lógico entre dos páginas.
  * Configurar `isReprintHeaderOnEachPage="true"` en encabezados de grupo cuando una tabla o grupo abarque múltiples páginas.
* **Variables y estilos:** Declarar variables acumuladoras (`<variable>`) con su `resetType` (`Report`, `Page`, `Group`) y centralizar tipografías, bordes y colores en bloques `<style>` y `<conditionalStyle>`.

### Fase 5: Implementación de Exportación PDF en Backend Java
* **Precompilación de plantillas:** Compilar `.jrxml` a `.jasper` en tiempo de build (ej. `jasperreports-maven-plugin`) o cachear `JasperReport` en memoria al arrancar la aplicación; evitar recompilar XML en cada petición HTTP.
* **Inyección contextual determinista:** Pasar explícitamente `JRParameter.REPORT_LOCALE` y `JRParameter.REPORT_TIME_ZONE` al mapa de parámetros para garantizar separadores decimales, símbolos de moneda y fechas consistentes independientemente de la configuración regional del servidor.
* **Exportación y streaming:** Generar el PDF mediante `JRPdfExporter` escribiendo hacia `OutputStream` o `byte[]` con configuración de metadatos y compresión adecuada, liberando conexiones de base de datos en bloques `try-with-resources`.

### Fase 6: Validación, Conciliación y Bitácora de Diferencias
1. **Pruebas de casos borde:**
   * Dataset vacío (`whenNoDataType="AllSectionsNoDetail"` con banda `No Data` informativa).
   * Dataset mínimo (1 registro) y dataset multipágina (100+ registros con textos largos y saltos de grupo).
   * Valores monetarios máximos y negativos para verificar que no haya desbordamiento horizontal (`###`).
2. **Conciliación contra Crystal Reports:** Ejecutar el mismo conjunto de parámetros y datos representativos en Crystal Reports y JasperReports, verificando línea por línea conteos, subtotales por grupo, totales generales, encabezados, pies y numeración de páginas (`Página X de Y`).
3. **Registro de diferencias:** Documentar en una bitácora formal las variaciones detectadas clasificándolas en **Aceptadas** (ej. ajustes tipográficos o redondeo corregido) y **Pendientes** (bloqueantes antes del pase a producción).

## Matriz de Equivalencia (Crystal Reports → JasperReports)

| Concepto en Crystal Reports | Equivalente en JasperReports (JRXML) | Consideración Técnica |
| :--- | :--- | :--- |
| `Report Header` / `Report Footer` | Banda `Title` / Banda `Summary` | `Summary` se imprime al final de los datos; revisar si requiere pie de página en última hoja (`Last Page Footer`). |
| `Page Header` / `Page Footer` | Banda `Page Header` / Banda `Page Footer` | Usar `evaluationTime="Now"` vs `"Report"` para paginación `Página X de Y`. |
| `Group Header` / `Group Footer` | `<groupHeader>` / `<groupFooter>` | Definir `resetType="Group"` en las variables de subtotal asociadas al grupo. |
| `Details` | Banda `Detail` | Soporta múltiples bandas `Detail 1`, `Detail 2` para filas condicionales. |
| `@Formula` (Crystal/Basic Syntax) | Expresiones Java/Groovy (`$F{...}`) o SQL | Preferir resolver lógica de negocio en SQL/Java y dejar solo formato en el JRXML. |
| `Running Total` (`#RTotal`) | `<variable calculation="Sum">` | Configurar `resetType` y `incrementType` con precisión para evitar doble conteo en subreportes. |
| `Suppress` (Condicional) | `<printWhenExpression><![CDATA[...]]></printWhenExpression>` | En Jasper la expresión indica cuándo **SÍ** imprimir (lógica inversa a *Suppress*). |
| `Parameter Fields` (`?param`) | `<parameter name="param" class="...">` | Usar `$P{param}` en SQL; validar tipos estrictos en el controlador/servicio Java. |

## Entregables que Debe Generar el Agente
1. **Ficha de Inventario del `.rpt`:** Desglose de origen de datos, parámetros, grupos, fórmulas, totales y subreportes identificados.
2. **Consulta SQL / Contrato de Datos:** Query parametrizada limpia (o esquema DTO) con tipos de datos explícitos.
3. **Plantilla `.jrxml` y Configuración de Fuentes:** Código JRXML validado + definición de *Font Extension* y estilos centralizados.
4. **Componente Java de Generación PDF:** Servicio limpio con manejo explícito de `Locale`, `TimeZone`, parámetros tipados y cierre seguro de recursos.
5. **Acta de Conciliación:** Matriz comparativa Crystal vs. JasperReports con resultados de pruebas y registro de diferencias aceptadas y pendientes.
