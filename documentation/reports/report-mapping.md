# Especificación Técnica y Mapeo de Reportes — Migración JafethSoft (Gate Técnico E0.5)

**Especialista:** `reports-specialist`  
**Fecha:** 2026-11-27  
**Fase / Subtarea:** Gate Técnico de Fase 2 — Subtarea `E0.5` (Diseño y Especificación Previa al Código)  
**Alcance principal (Ola 1 — Piloto):** Reconstrucción manual de `rpt_egreso.rpt` → `reports/templates/recibo_egreso.jrxml`  
**Alcance de continuidad (Ola 3):** Lineamientos compartidos para `rpt_factura.rpt` → `reports/templates/cuenta_cobro.jrxml` *(excluyendo `rpt_factura_cont.rpt`, archivado como referencia histórica)*  
**Estado:** **ETAPA `E5` (`E5.1`–`E5.3`) COMPLETADA Y APROBADA POR AUDITORÍA INDEPENDIENTE QA (`GO` §20, `2026-12-10`, rama `feat/wave1-e5-backend-reporting`, `345/345` OK en Tomcat `11.0.27` + PG `16.3`, `187` deps `0` AGPL) — Plantilla técnica `reports/templates/recibo_egreso.jrxml` + Font Extensions oficiales (`Liberation Sans` v2.1.5 SIL OFL 1.1 + `Liberation Sans Narrow` v1.07.6 GPL-2.0 con Font Exception) + servicio `ReciboEgresoPdfService` + endpoint `GET /api/v1/egresos/{numero}/pdf` certificados E2E (`TC-PDF-01..04`). Cierre estético final (`TC-PDF-05` / logo y papel `PD-03`) trazado para `E8`.**

> **Principio rector (Invariante):** No existe conversión automática fiel de Crystal Reports (`.rpt`) a JasperReports (`.jrxml`). Ambos motores poseen modelos de bandas, unidades de medida, evaluación de expresiones y paginación incompatibles. Toda plantilla `.jrxml` será reconstruida manualmente, probada contra casos borde y validada visual y aritméticamente antes de sustituir cualquier reporte oficial.

---

## 1. Evaluación Técnica del Motor de Reportes y Font Extensions

### 1.1 Comparativa de Motor JasperReports y Exportador PDF

A partir de JasperReports `7.1.0` (estabilizado en `7.1.1`), Jaspersoft dividió formalmente los artefactos de exportación PDF para desacoplar la línea moderna de OpenPDF sobre Java 21 de la línea clásica heredada:

| Criterio | **Opción Recomendada:** `JasperReports 7.1.1` + `jasperreports-openpdf:7.1.1` | **Alternativa A:** `JasperReports 7.1.1` + `jasperreports-pdf:7.1.1` | **Alternativa B:** `JasperReports 6.21.x` |
|---|---|---|---|
| **Motor PDF subyacente** | **OpenPDF 3.x** (`org.openpdf.*`) + `jasperreports-pdf-core` | OpenPDF 1.x clásico (`com.lowagie.*`) | OpenPDF 1.x clásico (riesgo de arrastre transitivo de iText antiguo en ecosistemas terceros) |
| **Compatibilidad Java 21** | **Nativa** (OpenPDF 3.x fija Java 21 como baseline moderno; alineado al 100% con JDK `21.0.6` verificado en `E0`) | Compatible, pero atado a rama mantenida para compatibilidad Java 17/legacy | Compatible con advertencias/dependencias más antiguas |
| **Licencias (Riesgo Legal)** | JasperReports: **LGPL-3.0+**<br>OpenPDF 3.x: dual **LGPL-2.1+/3.0 / MPL-2.0**<br>**Cero AGPL** | JasperReports: **LGPL-3.0+**<br>OpenPDF 1.x: dual **LGPL / MPL-2.0**<br>**Cero AGPL** | JasperReports: **LGPL-3.0+**<br>Requiere vigilancia estricta de exclusiones contra iText AGPL |
| **Esquema JRXML y Parser** | **JRXML 7.x** con deserializador **Jackson XML estricto** (`<element kind="...">`, `<expression>`, `textAdjust`) | Igual (JRXML 7.x) | JRXML 6.x con Apache Commons Digester (SAX) — formato legado |
| **Longevidad y mantenimiento** | **Máxima** (línea activa principal para Java 21+ y futuras versiones de Spring Boot) | Transicional (solo para proyectos atados a `com.lowagie.*` o Java 17) | Rama anterior en fase de mantenimiento; migrar luego de 6.x a 7.x implica reescribir los JRXML y recompilar `.jasper` |
| **Diseño desde cero (greenfield)** | **Óptimo:** como reconstruimos manualmente solo 2 plantillas nuevas sin `.jrxml` 6.x heredados, adoptar JRXML 7.x desde el día 1 evita doble migración | Inferior frente a OpenPDF 3.x en un proyecto Java 21 nuevo | No recomendable para plantillas nuevas; introduce deuda técnica inmediata |

### 1.2 Decisión Técnica Recomendada para `pom.xml` (a validar en E1/E2 con `mvn dependency:tree`)

- **Artefactos seleccionados:**
  - `net.sf.jasperreports:jasperreports:7.1.1` (**LGPL-3.0+**)
  - `net.sf.jasperreports:jasperreports-openpdf:7.1.1` (**LGPL-3.0+**, trae OpenPDF 3.x **LGPL/MPL-2.0**, cero AGPL)
- **Verificaciones obligatorias al habilitar `pom.xml`:**
  1. Ejecutar `mvn dependency:tree` y confirmar **cero artefactos** `com.itextpdf:*` o licencias **AGPL**.
  2. Documentar cumplimiento LGPL-3.0 / MPL-2.0 (uso dinámico estándar de JARs sin modificar el código fuente de JasperReports ni OpenPDF, incluyendo aviso de licencias de terceros en distribución).
  3. **Cifrado PDF / BouncyCastle:** Si no se generan PDFs protegidos con contraseña ni firmados criptográficamente, no es necesario añadir BouncyCastle para PDF. Si en el futuro se activara encriptación PDF en OpenPDF 3.x, deberá declararse explícitamente `org.bouncycastle:bcprov-jdk18on` en runtime.
  4. **Compilación y caché de plantillas:** En JasperReports 7.x los `.jasper` no son compatibles con versiones 6.x. Se debe **precompilar en build** (si el plugin Maven soporta `7.1.1`) o **compilar una única vez al arrancar la aplicación** y cachear la instancia inmutable `JasperReport` en memoria (`ConcurrentHashMap` / bean Spring). **Prohibido** compilar `.jrxml` en cada petición HTTP.

### 1.3 Estrategia de Font Extensions Portables (Equivalencia Métrica con Windows)

En el inventario de `legacy-vbnet/` (`crystal-reports-inventory.md`), se verificó que `rpt_egreso.rpt` emplea exclusivamente **`Arial`** y **`Arial Narrow`** (fuentes propietarias de Windows ausentes en contenedores Linux/OpenJDK). Depender de fuentes del sistema operativo causa sustituciones silenciosas, desbordamientos y diferencias entre Windows y Linux.

| Fuente original en `.rpt` | Uso en `rpt_egreso.rpt` / Ola 3 | Font Extension recomendada | Licencia | Equivalencia métrica |
|---|---|---|---|---|
| **`Arial`** | Títulos, número de recibo, fecha, valor, concepto, letras (`rpt_egreso` y `rpt_factura`) | **`Liberation Sans`** (v2.00+) *(Alternativa: `Arimo` — Apache 2.0)* | **SIL OFL 1.1** | **Idéntica** (métricas diseñadas 1:1 con Arial) |
| **`Arial Narrow`** | `PAGADO A:`, `POR CONCEPTO DE:`, `VALOR EN LETRAS:`, `APROBADO`, `FIRMA DEL BENEFICIARIO:`, `C.C. / NIT.`, nombre beneficiario (`rpt_egreso` y cabecera `rpt_factura`) | **`Liberation Sans Narrow`** (v1.07.6 oficial, repositorio `liberationfonts/liberation-sans-narrow`) | **GPL-2.0 con Font Exception** *(exime explícitamente documentos PDF incrustados; 0 AGPL)* | **Idéntica** (métricas diseñadas 1:1 con Arial Narrow) |
| **`Calibri`** *(Ola 3)* | Campos de `rpt_factura.rpt` | **`Carlito`** | **SIL OFL 1.1** | **Idéntica** (métricas diseñadas 1:1 con Calibri) |
| **Respaldo genérico Unicode** | Fallback seguro en pruebas o glifos extendidos | **`DejaVu Sans`** *(no usar como principal si se busca fidelidad métrica de Arial, pues es más ancha)* | Bitstream Vera / Dominio Público | Más ancha que Arial |

**Estándar obligatorio de empaquetado de Font Extensions:**
- Empaquetar los `.ttf` (variantes `Regular`, `Bold`, `Italic`, `BoldItalic`) dentro del classpath (`src/main/resources/fonts/` o módulo/JAR interno de recursos), declarados mediante `jasperreports_extension.properties` y `fonts/fonts.xml`.
- Configuración obligatoria en cada familia de `fonts.xml`:
  - `<pdfEncoding>Identity-H</pdfEncoding>` (soporte completo de tildes, `ñ`, `Ñ`, `°`, `$`, caracteres españoles sin corrupción de codificación).
  - `<pdfEmbedded>true</pdfEmbedded>` (incrustación del subconjunto de glifos dentro del PDF para garantizar render idéntico en Windows, Linux, macOS y navegadores web).
- En la verificación QA (`E5`/`E8`), se inspeccionarán los PDFs generados para confirmar que el 100% de las fuentes aparecen como embebidas y que no existe sustitución por `Helvetica` o `SansSerif` del sistema.

---

## 2. Arquitectura de Datos y Mapeo Campo a Campo (`rpt_egreso.rpt` → `recibo_egreso.jrxml`)

### 2.1 Principio de Desacoplamiento (Cero SQL Embebido y Cero Emisor Hardcodeado)

1. **Cero `<queryString>` SQL en el `.jrxml`:** La plantilla `recibo_egreso.jrxml` **no contendrá consultas SQL ni referencias a conexiones JDBC**.
2. **Flujo de datos desacoplado:**
   - El endpoint `GET /api/v1/egresos/{numero}/pdf` (autorizado por Spring Security para `ADMIN`, `ACCOUNTANT`, `SELLER`) invoca el caso de uso en `treasury`, que consulta PostgreSQL mediante consulta parametrizada (`WHERE cm.numero = :numero`) haciendo `LEFT JOIN` contra `usuarios` (para resolver `anulado_por`), consulta la configuración vigente en `configuracion_empresa`, y delega en `reporting` entregando:
     - Un **DataSource tipado** `JRBeanCollectionDataSource(List.of(reportData))` con una instancia inmutable del DTO **`ReciboEgresoReportData`**.
     - Un **mapa de parámetros** (`Map<String, Object>`) con los datos del emisor provenientes de `configuracion_empresa`, el recurso gráfico del logo y los parámetros obligatorios de contexto (`JRParameter.REPORT_LOCALE` y `JRParameter.REPORT_TIME_ZONE`).
3. **Resolución de fallos legacy:** Se elimina la variable global no thread-safe `mdl_principal.numfactura`, la concatenación SQL vulnerable de `frm_rpt_egreso.vb` y la llamada redundante `ExecuteNonQuery()`.

### 2.2 Contrato DTO `ReciboEgresoReportData` (Campos `$F{...}`)

Cada instancia de `ReciboEgresoReportData` representa un único recibo de egreso (`caja_menor`) y expone propiedades inmutables con tipado estricto:

| Campo legacy en `rpt_egreso.rpt` | Columna PostgreSQL (`caja_menor` / joins) | Propiedad en `ReciboEgresoReportData` (Tipo Java) | Uso y formato en `recibo_egreso.jrxml` | Reglas / Notas de migración |
|---|---|---|---|---|
| `{cajamenor.numero}` (`numero1`, Arial 14pt Bold Red) | `caja_menor.numero` (`BIGINT UNIQUE NOT NULL`) | `numero` (`Long`) + `numeroFormateado` (`String`) | `$F{numeroFormateado}` — `Liberation Sans 14pt Bold`, color `#C62828` (rojo legible) | En legacy era texto; en PostgreSQL es `BIGINT` atómico (`control_consecutivos` + `FOR UPDATE`). `numeroFormateado` permite prefijo/relleno si se confirma en `PD-03`. |
| `{cajamenor.fecha}` (`fecha1`, Arial 10pt Regular) | `caja_menor.fecha` (`TIMESTAMPTZ NOT NULL`) | `fecha` (`OffsetDateTime` en `America/Bogota`) + `fechaFormateada` (`String`) | `$F{fechaFormateada}` — `Liberation Sans 10pt Regular` | Convertido explícitamente a `ZoneId.of("America/Bogota")` antes de formatear (ver §3.2). Evita dependencias del `Locale`/TZ del SO. |
| `{cajamenor.nombre}` (`nombre1`, Arial Narrow 11pt Regular) | `caja_menor.nombre` (`VARCHAR(255) NOT NULL`) | `beneficiarioNombre` (`String`) | `$F{beneficiarioNombre}` — `Liberation Sans Narrow 11pt Regular`, `textAdjust="StretchHeight"`, `blankWhenNull="true"` | Corrige `CanGrow=False` del legacy para nombres largos. |
| `{cajamenor.valor}` (`valor1`, Arial 14pt Bold sobre `Box5` fondo `Silver`) | `caja_menor.valor` (`NUMERIC(14,2) NOT NULL CHECK (valor >= 1000.00)`) | `valor` (`BigDecimal`, valor exacto sin alterar) + `valorFormateado` (`String`) | `$F{valorFormateado}` — `Liberation Sans 14pt Bold`, alineado derecha dentro de caja sombreada (`#E5E7EB` / borde `#9CA3AF`) | **Obligatorio:** `valor` conserva escala `2`; `valorFormateado` se calcula con `MoneyFormatter` (`HALF_UP`, 0 decimales, COP `es-CO`, ver §3.1). |
| `{cajamenor.concepto}` (`concepto1`, Arial 10pt Regular, `CanGrow=False`) | `caja_menor.concepto` (`VARCHAR(255) NOT NULL`) | `concepto` (`String`) | `$F{concepto}` — `Liberation Sans 10pt Regular`, **`textAdjust="StretchHeight"`**, `blankWhenNull="true"` | Elimina truncamiento silencioso del `.rpt` original. |
| `{cajamenor.letras}` (`letras1`, Arial 10pt Regular, `CanGrow=False`) | `caja_menor.letras` (`VARCHAR(255) NOT NULL`) | `valorEnLetras` (`String`) | `$F{valorEnLetras}` — `Liberation Sans 10pt Regular`, **`textAdjust="StretchHeight"`**, `blankWhenNull="true"` | Persistido al crear el egreso con `NumberToWordsService` corregido (COP). |
| *(Ausente en `.rpt` legacy)* | `caja_menor.estado` (`VARCHAR(20) CHECK IN ('ACTIVO','ANULADO')`) | `estado` (`String`) + `anulado` (`boolean`) | Controla `printWhenExpression` de aviso superior, marca de agua diagonal y bloque de auditoría (`Boolean.TRUE.equals($F{anulado})`) | Resuelve el riesgo alto de imprimir egresos anulados sin indicación visual. |
| *(Ausente en `.rpt` legacy)* | `caja_menor.anulado_por` → `usuarios.nombre` / `usuarios.codigo` | `anuladoPorUsuario` (`String`, nullable si `ACTIVO`) | Bloque de auditoría condicional: etiqueta `Usuario:` + `$F{anuladoPorUsuario}` | Obligatorio no vacío cuando `anulado == true` (invariante `CHECK` en BD). |
| *(Ausente en `.rpt` legacy)* | `caja_menor.anulado_en` (`TIMESTAMPTZ`, nullable si `ACTIVO`) | `fechaAnulacion` (`String`, fecha en `America/Bogota`) + `horaAnulacion` (`String`, hora en `America/Bogota`) | Bloque de auditoría condicional: etiquetas `Fecha:` y `Hora:` | Separado explícitamente en fecha y hora según decisión confirmada (`usuario`, `fecha`, `hora`, `motivo`). |
| *(Ausente en `.rpt` legacy)* | `caja_menor.motivo_anulacion` (`VARCHAR(500)`, nullable si `ACTIVO`) | `motivoAnulacion` (`String`, nullable si `ACTIVO`) | Bloque de auditoría condicional: etiqueta `Motivo:` + `$F{motivoAnulacion}` con **`textAdjust="StretchHeight"`** | Soporta hasta 500 caracteres sin truncamiento ni solapamiento. |

### 2.3 Parámetros del Emisor y Contexto (`$P{...}` desde `configuracion_empresa`)

Ningún dato comercial, tributario o gráfico del emisor se escribe como texto fijo dentro de `recibo_egreso.jrxml`:

| Parámetro JRXML (`$P{...}`) | Tipo Java | Origen en PostgreSQL / Backend | Uso en `recibo_egreso.jrxml` (Ola 1) y `cuenta_cobro.jrxml` (Ola 3) |
|---|---|---|---|
| `REPORT_LOCALE` | `java.util.Locale` | `Locale.forLanguageTag("es-CO")` (inyectado siempre por `reporting`) | Determinismo regional independiente del SO del servidor |
| `REPORT_TIME_ZONE` | `java.util.TimeZone` | `TimeZone.getTimeZone("America/Bogota")` (inyectado siempre por `reporting`) | Determinismo horario en expresiones de fecha/hora |
| `P_EMISOR_NOMBRE` | `java.lang.String` | `configuracion_empresa.razon_social` (o `nombre_comercial`) | Encabezado parametrizado *(en `recibo_egreso` se muestra solo si `PD-03` lo confirma; obligatorio en `cuenta_cobro`)* |
| `P_EMISOR_NIT` | `java.lang.String` | `configuracion_empresa.nit` | Identificación tributaria parametrizada |
| `P_EMISOR_REGIMEN` | `java.lang.String` | `configuracion_empresa.regimen_tributario` | Reemplaza texto derogado `"Regimen Simplificado"` sin hardcodear |
| `P_EMISOR_DIRECCION` | `java.lang.String` | `configuracion_empresa.direccion` | Datos de contacto vigentes |
| `P_EMISOR_CIUDAD` | `java.lang.String` | `configuracion_empresa.ciudad` | Ciudad del emisor |
| `P_EMISOR_TELEFONOS` | `java.lang.String` | `configuracion_empresa.telefonos` | Teléfonos vigentes |
| `P_EMISOR_EMAIL` | `java.lang.String` | `configuracion_empresa.email` | Correo institucional |
| `P_MOSTRAR_DATOS_EMISOR` | `java.lang.Boolean` | Configuración / resultado `PD-03` | Permite activar/desactivar bloque textual del emisor en `recibo_egreso` sin rediseñar el contrato |
| `P_LOGO_IMAGE` | `java.io.InputStream` *(o `byte[]`)* | Activo corporativo optimizado (PNG `300 DPI` o SVG `< 100 KB`) referenciado desde `configuracion_empresa` / classpath | Reemplaza `Embedding 3` BMP sin compresión (`992 KB`). `onErrorType="Blank"` si aún no existe logo oficial; en fase preliminar se usa marcador neutro o imagen de prueba claramente marcada como provisional |
| `P_MARCA_AGUA_IMAGE` | `java.io.InputStream` *(o `java.awt.Image`)* | Generado/cargado en `reporting` (SVG o PNG transparente rotado ~38° con texto **`ANULADO`**) | Renderizado en banda `<background>` exclusivamente cuando `anulado == true` (ver §4.2) |
| `P_FECHA_IMPRESION` | `java.lang.String` | `ZonedDateTime.now(ZoneId.of("America/Bogota"))` formateado | Metadato discreto de auditoría en pie de página (opcional según `PD-03`) |

### 2.4 Mapeo de Etiquetas Estáticas de `rpt_egreso.rpt` (`Section2`)

Se preservan las 9 etiquetas funcionales confirmadas en el binario `.rpt`, actualizando su tipografía a Font Extensions equivalentes:

| Objeto legacy (`Section2`) | Texto literal confirmado | Fuente legacy | Fuente JRXML 7.x recomendada |
|---|---|---|---|
| `Text1` | `RECIBO DE CAJA` | `Arial 12pt Bold` | `Liberation Sans 12pt Bold` |
| `Text2` | `NO.` | `Arial 12pt Bold` | `Liberation Sans 12pt Bold` |
| `Text3` | `FECHA:` | `Arial 10pt Bold` | `Liberation Sans 10pt Bold` |
| `Text4` | `PAGADO A:` | `Arial Narrow 10pt Bold` | `Liberation Sans Narrow 10pt Bold` |
| `Text6` | `POR CONCEPTO DE:` | `Arial Narrow 10pt Bold` | `Liberation Sans Narrow 10pt Bold` |
| `Text7` | `VALOR EN LETRAS:` | `Arial Narrow 10pt Bold` | `Liberation Sans Narrow 10pt Bold` |
| `Text10` | `APROBADO` | `Arial Narrow 10pt Bold` | `Liberation Sans Narrow 10pt Bold` |
| `Text8` | `FIRMA DEL BENEFICIARIO:` | `Arial Narrow 10pt Bold` | `Liberation Sans Narrow 10pt Bold` |
| `Text9` | `C.C. / NIT.` | `Arial Narrow 9pt Bold` | `Liberation Sans Narrow 9pt Bold` |

---

## 3. Reglas Obligatorias de Formato (Moneda, Zona Horaria y Ajuste de Texto)

### 3.1 Moneda COP sin Decimales con Redondeo `HALF_UP` (ADR-008)

- **Almacenamiento inalterado:** PostgreSQL guarda `caja_menor.valor` en `NUMERIC(14,2)` y Java opera con `BigDecimal` manteniendo exactamente 2 decimales. El servicio de reportes **nunca modifica ni muta** el monto persistido.
- **Regla de presentación en PDF:** Todos los importes COP se muestran **sin decimales**, aplicando explícitamente `valor.setScale(0, RoundingMode.HALF_UP)` antes de formatear con `Locale("es", "CO")` (separador de miles `.`, sin parte decimal, símbolo `$`).
- **Centralización en `MoneyFormatter`:** El mismo componente `shared/MoneyFormatter` usado por el backend/API produce el formato canónico para PDF (ej. `$ 1.000`, `$ 1.250.000`), evitando divergencias entre la UI React y el PDF generado.
- **Matriz de verificación obligatoria de redondeo:**

| Valor almacenado (`NUMERIC(14,2)`) | Resultado `HALF_UP` (escala 0) | Salida impresa esperada en PDF (`es-CO`) |
|---:|---:|---|
| `1000.00` *(mínimo Caja Menor)* | `1000` | `$ 1.000` |
| `1000.49` | `1000` | `$ 1.000` |
| `1000.50` | `1001` | `$ 1.001` |
| `1250000.00` | `1250000` | `$ 1.250.000` |
| `999999999999.99` *(borde máximo)* | `1000000000000` | `$ 1.000.000.000.000` *(validar ancho de caja sin truncar ni imprimir `###`)* |

*(Nota: el espacio entre `$` y el dígito — `$ 1.000` vs `$1.000` — quedará alineado con el estándar único definido entre `frontend-uiux` y `backend-java`, y validado visualmente contra la muestra `PD-03`.)*

### 3.2 Zona Horaria `America/Bogota` y Formato de Fechas/Horas

- **Reloj único del sistema:** Toda fecha/hora se convierte a `ZoneId.of("America/Bogota")` antes de poblar `ReciboEgresoReportData`, y adicionalmente se inyecta `JRParameter.REPORT_TIME_ZONE = TimeZone.getTimeZone("America/Bogota")` y `JRParameter.REPORT_LOCALE = Locale.forLanguageTag("es-CO")`.
- **Inmunidad ante servidores en UTC:** Una prueba automatizada obligatoria ejecutará la generación PDF con la JVM forzada a `TimeZone.setDefault(TimeZone.getTimeZone("UTC"))` sobre un registro creado a las `2026-11-27T23:30:00-05:00` (`2026-11-28T04:30:00Z`), verificando que el PDF imprima la fecha del **27 de noviembre** y hora **23:30** (`America/Bogota`), nunca el día 28 UTC.
- **Formatos propuestos (sujetos a confirmación de preferencia estética en `PD-03`):**
  - `fecha` del recibo: formato largo en español colombiano (`d 'de' MMMM 'de' yyyy`, ej. `27 de noviembre de 2026`, equivalente al `LongYear + LongMonth + NumericDay` detectado en `rpt_egreso.rpt`), o `dd/MM/yyyy` si el propietario lo prefiere en `PD-03`.
  - Auditoría de anulación: `fechaAnulacion` en `dd/MM/yyyy` y `horaAnulacion` en `HH:mm:ss` (24 h, `America/Bogota`).

### 3.3 Ajuste Dinámico de Texto (`StretchHeight`) y Prevención de Solapamientos

En `rpt_egreso.rpt`, todos los campos tenían `CanGrow = False`, provocando recortes silenciosos cuando `concepto` o `letras` superaban 2 líneas. En `recibo_egreso.jrxml` (JRXML 7.x) se aplican obligatoriamente las siguientes reglas:

1. **`textAdjust="StretchHeight"`** en `$F{concepto}`, `$F{valorEnLetras}`, `$F{beneficiarioNombre}` y `$F{motivoAnulacion}` *(nunca usar el atributo deprecado `isStretchWithOverflow` de JR 6.x, que provoca `UnrecognizedPropertyException` en el parser Jackson de JR 7.x)*.
2. **`blankWhenNull="true"`** en todos los campos de texto para impedir que jamás se imprima el literal `"null"`.
3. **Agrupación en `<element kind="frame">` con `positionType="Float"`:** Cada bloque vertical (`Beneficiario + Valor`, `Concepto`, `Valor en Letras`, `Firmas`, `Auditoría de Anulación`) se encapsula en su propio frame o sub-banda de detalle; todo bloque inferior lleva `positionType="Float"` para desplazarse limpiamente hacia abajo cuando `concepto` o `valorEnLetras` crezcan a 3–5 líneas, evitando cualquier solapamiento.
4. **Cero solapamientos de coordenadas:** Todos los elementos dentro de un mismo frame estarán alineados sobre una rejilla limpia sin intersecciones.

---

## 4. Especificación Exacta de Renderizado para Egresos `ANULADO`

Conforme a las decisiones confirmadas (`ADR-003`, `ADR-004`, `pilot-proposal.md`), un egreso en estado `ANULADO` **sí puede consultarse e imprimirse en PDF** (para trazabilidad contable/auditoría), pero **debe renderizar obligatoriamente los 3 elementos visuales siguientes**, controlados por la condición única `Boolean.TRUE.equals($F{anulado})`:

### 4.1 Elemento 1 — Aviso Superior Prominente (`DOCUMENTO ANULADO`)

- **Ubicación:** Franja superior de ancho completo (`columnWidth`) al inicio de la banda `<title>` (encima del logo y título `RECIBO DE CAJA`).
- **Condición de visibilidad:** `<printWhenExpression><![CDATA[Boolean.TRUE.equals($F{anulado})]]></printWhenExpression>` con `removeLineWhenBlank="true"` en el elemento/frame (y altura condicional de sub-banda/frame) para que los recibos `ACTIVO` **no muestren espacio en blanco residual** en la parte superior.
- **Texto literal exacto:** **`DOCUMENTO ANULADO`** (mayúsculas, centrado horizontal y verticalmente).
- **Estilo visual accesible (pantalla, color y blanco/negro):**
  - Fondo rojo institucional oscuro `#B91C1C` con borde sólido `#7F1D1D` (1.5 pt) y texto blanco `#FFFFFF` en `Liberation Sans 12pt Bold` *(alternativa de bajo consumo de tóner si el usuario lo prefiere en `PD-03`: fondo `#FEE2E2` con borde `#B91C1C` 2 pt y texto `#991B1B`, ambos con contraste > 7:1 WCAG AAA y alta legibilidad en impresión monocromática)*.

### 4.2 Elemento 2 — Marca de Agua Diagonal (`ANULADO`) en Banda `<background>`

- **Ubicación:** Banda `<background>`, centrada sobre el área visual del recibo.
- **Condición de visibilidad:** `<printWhenExpression><![CDATA[Boolean.TRUE.equals($F{anulado})]]></printWhenExpression>`.
- **Texto literal exacto:** **`ANULADO`** *(en Ola 3 para `cuenta_cobro.jrxml` el texto literal será **`ANULADA`**)*.
- **Restricción técnica crítica de JasperReports 7.x y solución:**
  - En JasperReports, el atributo nativo `rotation` de los elementos de texto (`staticText`/`textField`) **solo soporta ángulos de 90°** (`None`, `Left`, `Right`, `UpsideDown`) y **no admite rotación diagonal arbitraria (35°–45°)**.
  - Por ello, la marca de agua diagonal se implementará mediante un **`<element kind="image">`** en la banda `<background>` alimentado por `$P{P_MARCA_AGUA_IMAGE}` (`scaleImage="RetainShape"`, centrado sobre el cuerpo del recibo), usando un **recurso SVG vectorial o PNG de alta resolución (300 DPI) con transparencia alfa** generado o empaquetado en `reporting`:
    - Ángulo de inclinación: **-35° a -40°** (ascendente de izquierda a derecha, cruzando el cuerpo del documento).
    - Color y opacidad: rojo `#DC2626` con opacidad **14%–18%** (RGBA) y trazo limpio en `Liberation Sans Bold`, garantizando:
      1. Visibilidad inequívoca de **`ANULADO`** tanto en visor PDF como impreso en papel a color o escala de grises.
      2. Lectura sin obstrucción de todos los datos frontales (número, beneficiario, valor, concepto y letras).
      3. Compatibilidad determinista al 100% con **OpenPDF 3.x** (`jasperreports-openpdf:7.1.1`).

### 4.3 Elemento 3 — Bloque Visible de Auditoría de Anulación

- **Ubicación:** Sub-banda final de `<detail>` (debajo del bloque de firmas), con `splitType="Prevent"` y `printWhenExpression = Boolean.TRUE.equals($F{anulado})`. Cuando el egreso está `ACTIVO`, la sub-banda no se imprime y no ocupa espacio.
- **Estilo visual:** Recuadro delimitado por borde sólido `#B91C1C` (1 pt) con fondo tenue `#FEF2F2` (o `#F9FAFB` en monocromático), encabezado interno **`INFORMACIÓN DE ANULACIÓN`** (`Liberation Sans 9pt Bold`, `#991B1B`).
- **Campos obligatorios visibles (4 de 4 confirmados):**
  1. **Usuario:** `$F{anuladoPorUsuario}` (`Liberation Sans 9pt Regular`)
  2. **Fecha:** `$F{fechaAnulacion}` (`America/Bogota`, `Liberation Sans 9pt Regular`)
  3. **Hora:** `$F{horaAnulacion}` (`America/Bogota`, `Liberation Sans 9pt Regular`)
  4. **Motivo:** `$F{motivoAnulacion}` (`Liberation Sans 9pt Regular`, **`textAdjust="StretchHeight"`**, soportando hasta 500 caracteres).
- **Guardia de integridad en servicio Java:** Antes de llenar el reporte, el servicio verifica que si `anulado == true`, ninguno de los 4 campos de auditoría sea nulo o vacío (en coherencia con el `CHECK` de PostgreSQL); ante inconsistencia, falla de forma explícita y controlada en lugar de emitir un PDF incompleto.

---

## 5. Estructura de Bandas Recomendada en JRXML 7.x (`recibo_egreso.jrxml`)

### 5.1 Reemplazo del Antipatrón Legacy de `rpt_egreso.rpt`

En `rpt_egreso.rpt`, el diseñador original colocó los **25 objetos del recibo en `Section2 (PageHeader)`** (`97.37 mm`) y dejó `Section3 (Detail)` suprimida (`Suppress = True`). Replicar ese patrón en JasperReports es incorrecto porque:
- `pageHeader` se repite automáticamente si un campo largo (`concepto`, `letras` o `motivoAnulacion`) provoca salto a una segunda página.
- Impide usar `StretchHeight` + `splitType="Prevent"` de manera limpia por bloques lógicos.

### 5.2 Arquitectura Limpia de Bandas JRXML 7.x

La plantilla `reports/templates/recibo_egreso.jrxml` se diseñará nativamente bajo el esquema **JRXML 7.x** (`<jasperReport>` con elementos unificados `<element kind="frame|textField|staticText|image|line">` y nodos `<expression>`), estructurada en las siguientes bandas:

| Banda JRXML 7.x | Rol funcional | Configuración clave | Contenido |
|---|---|---|---|
| **`<background>`** | Capa de fondo no desplazable | `height` = área útil de página (`pageHeight - topMargin - bottomMargin`) | `<element kind="image">` centrado con `$P{P_MARCA_AGUA_IMAGE}` (`ANULADO` diagonal), controlado por `printWhenExpression` (`anulado == true`). |
| **`<title>`** | Encabezado del documento (se imprime una sola vez) | `splitType="Prevent"` | 1. **Frame condicional `DOCUMENTO ANULADO`** (`printWhenExpression` + `removeLineWhenBlank="true"`).<br>2. **Frame de cabecera del recibo** (`positionType="Float"`): Logo (`$P{P_LOGO_IMAGE}`), bloque opcional de emisor (`$P{P_MOSTRAR_DATOS_EMISOR}`), título `RECIBO DE CAJA`, recuadro `NO.` + `$F{numeroFormateado}` (rojo bold) y `FECHA:` + `$F{fechaFormateada}`. |
| **`<detail>` — Sub-banda 1** | Beneficiario y Monto COP | `splitType="Prevent"` | Etiqueta `PAGADO A:` + `$F{beneficiarioNombre}` (`StretchHeight`) a la izquierda; caja sombreada (`#E5E7EB`) con `$F{valorFormateado}` (`Liberation Sans 14pt Bold`, alineado derecha) a la derecha. |
| **`<detail>` — Sub-banda 2** | Concepto y Valor en Letras | `splitType="Stretch"` (con frames internos `positionType="Float"`) | Frame A: `POR CONCEPTO DE:` + `$F{concepto}` (`textAdjust="StretchHeight"`).<br>Frame B (`positionType="Float"`): `VALOR EN LETRAS:` + `$F{valorEnLetras}` (`textAdjust="StretchHeight"`). |
| **`<detail>` — Sub-banda 3** | Bloque de Firmas | `splitType="Prevent"` *(jamás parte las firmas entre 2 páginas)* | Izquierda: línea de firma + `APROBADO`.<br>Derecha: línea de firma + `FIRMA DEL BENEFICIARIO:` + línea/etiqueta `C.C. / NIT.`. |
| **`<detail>` — Sub-banda 4** | Auditoría de Anulación *(condicional)* | `splitType="Prevent"`, `printWhenExpression = Boolean.TRUE.equals($F{anulado})` | Recuadro `INFORMACIÓN DE ANULACIÓN` con `Usuario`, `Fecha`, `Hora` (`America/Bogota`) y `Motivo` (`textAdjust="StretchHeight"`). |
| **`<pageFooter>`** *(ligera/opcional)* | Trazabilidad de impresión | Altura mínima (`14–18 pt`), activable según `PD-03` | Fecha/hora de impresión (`$P{P_FECHA_IMPRESION}`) y numeración `Página X de Y` (`evaluationTime="Now"` / `"Report"`) únicamente si se supera 1 página o se solicita en `PD-03`. |
| **Bandas omitidas** | — | No declaradas (`<pageHeader>`, `<columnHeader>`, `<columnFooter>`, `<summary>`) | Elimina alturas muertas y repetición accidental de encabezado. |

### 5.3 Geometría Provisional Parametrizable (Hasta Recibir `PD-03`)

- **Base preliminar para prototipo técnico E5:** Hoja **Carta Portrait** (`pageWidth="612"`, `pageHeight="792"` pt = `215.9 × 279.4 mm`), márgenes limpios (`leftMargin="28"`, `rightMargin="28"`, `topMargin="24"`, `bottomMargin="24"` pt -> `columnWidth="556"` pt ≈ `196.1 mm`), manteniendo una proporción compacta fiel al recibo de caja original (`rpt_egreso.rpt` ocupaba ~`125 × 93 mm` dentro de hoja Carta).
- **Opción alternativa lista para ajustar en `PD-03`:** Si el propietario confirma uso de **papel físico Media Carta** (`215.9 × 139.7 mm` → `pageWidth="612"`, `pageHeight="396"` pt), solo se actualizan `pageHeight`, márgenes y el alto de `<background>` en el `.jrxml`, **sin modificar ni una sola línea de Java, DTO ni base de datos**.

---

## 6. Referencia de Continuidad para Ola 3 (`rpt_factura.rpt` → `cuenta_cobro.jrxml`)

Con el fin de garantizar una arquitectura única de reportes y evitar divergencias entre Ola 1 y Ola 3, se dejan establecidos los siguientes lineamientos de continuidad (sin adelantar implementación de Ola 3):

1. **Infraestructura compartida:** `cuenta_cobro.jrxml` reutilizará exactamente el mismo motor (`JasperReports 7.1.1` + `jasperreports-openpdf:7.1.1`), la misma clase base de generación PDF, el mismo `MoneyFormatter` COP sin decimales (`HALF_UP`), el mismo paquete de Font Extensions (incorporando `Carlito` si se requiere equivalencia con `Calibri`), y la misma lectura de emisor desde `configuracion_empresa`.
2. **Anulados en Ola 3:** Misma mecánica de 3 elementos que `recibo_egreso.jrxml`, sustituyendo el texto de la marca de agua diagonal por **`ANULADA`** (género femenino para Cuenta de Cobro / Factura), manteniendo **`DOCUMENTO ANULADO`** en la franja superior y el bloque completo de auditoría (`usuario`, `fecha`, `hora`, `motivo`).
3. **Resolución de hallazgos críticos ya inventariados de `rpt_factura.rpt`:**
   - Reemplazar la consulta Jet `where a.numero =` e `INNER JOIN con_abonos` por DTO maestro-detalle (`CuentaCobroReportData` + `List<CuentaCobroItemData>`) obtenido en PostgreSQL con `LEFT JOIN` agregando **únicamente abonos en estado `'ACTIVO'`** (`COALESCE(SUM(ab.monto), 0)`).
   - Cumplir `ADR-008`: **sin IVA y sin descuentos**; `total = SUM(precio_tot)` y `saldo = total - totalAbonos` calculados en `BigDecimal` en backend y presentados sin decimales (`HALF_UP`).
   - Reemplazar las líneas verticales legacy `Line2`/`Line5` que cruzaban `PageHeader` -> `Detail` -> `ReportFooter` mediante bordes izquierdo/derecho en frames/celdas de `<detail>` con `stretchType="ContainerHeight"` (compatible con multipágina >14 ítems).
   - Sustituir el margen inferior artificial de `140.02 mm` por el tamaño físico real confirmado en `PD-06` (Carta vs Media Carta).
   - Recibir insumos propios de Ola 3 (`PD-06`: muestras PDF de 1–5 ítems y >14 ítems, confirmación de firma `"Autorizado"`, textos legales vigentes Art. 774 y régimen tributario).
4. **Reporte excluido:** `rpt_factura_cont.rpt` permanece **fuera de implementación inicial** como referencia histórica (`ADR-004`).

---

## 7. Checklist de Insumos Visuales (`PD-03`) e Integración sin Retrabajo en E5

El propietario confirmó que entregará los insumos `PD-03` al iniciar la etapa `E5`. La siguiente matriz define exactamente qué se requiere y cómo se integra sin generar retrabajo técnico:

### 7.1 Checklist de Insumos `PD-03` (Para Cierre Visual de `recibo_egreso.jrxml`)

- [ ] **1. Muestra PDF o escaneada real de `rpt_egreso.rpt`:** Al menos 1 impresión reciente desde producción para validar proporciones, ubicación de cajas, bordes, sombreados y separación visual exacta.
- [ ] **2. Logo oficial vigente en alta resolución:** Archivo PNG transparente (`300 DPI`) o SVG vectorial (reemplazando el BMP legacy de `992 KB`), confirmando si el logo actual `"Diseño e Impresión /ESTUDIO GRÁFICO PUBLICITARIO/"` sigue vigente.
- [ ] **3. Definición de papel físico y copias:** Confirmar si el Recibo de Caja se imprime en **hoja Carta completa**, **Media Carta (`215.9 × 139.7 mm`)** o **tirilla**, y si requiere 1 sola vista o duplicado (`Original / Copia`).
- [ ] **4. Datos vigentes del emisor para `configuracion_empresa`:** Razón social / nombre comercial, NIT, régimen tributario vigente, dirección, ciudad, teléfonos y correo electrónico; confirmar además si el Recibo de Caja debe mostrar texto del emisor junto al logo o únicamente el logo (como en `rpt_egreso.rpt`).
- [ ] **5. Preferencia de formato visual menor:** Confirmar formato de fecha preferido en el recibo (`27 de noviembre de 2026` vs `27/11/2026`), formato de símbolo monetario (`$ 1.000` vs `$1.000`), y si el número lleva prefijo/relleno de ceros (ej. `000125` vs `125`).

### 7.2 Estrategia Anti-Retrabajo (Separación Capa Estable vs Capa Visual en E5)

| Capa | Qué se implementa **antes** de recibir `PD-03` (0% retrabajo) | Qué se ajusta **al recibir `PD-03`** (ajuste rápido y localizado) |
|---|---|---|
| **Backend & Contratos** | DTO `ReciboEgresoReportData`, lectura de `configuracion_empresa`, `MoneyFormatter` (`HALF_UP`), `NumberToWordsService`, `PdfReportService` (`JasperReports 7.1.1` + `jasperreports-openpdf`), caché de plantilla compilada, endpoint `GET /api/v1/egresos/{numero}/pdf` con RBAC (`ADMIN`/`ACCOUNTANT`/`SELLER`) y pruebas automatizadas. | **Ningún cambio** en controladores, seguridad, repositorios ni DTOs (salvo actualizar semillas/registro de `configuracion_empresa` con datos reales del emisor). |
| **Fuentes y Marca de Agua** | Empaquetado definitivo de Font Extensions (`Liberation Sans` + `Liberation Sans Narrow`, SIL OFL 1.1) y generador/recurso de marca de agua diagonal `ANULADO`. | **Ningún cambio** (salvo ajuste menor de escala/opacidad si el propietario lo solicita tras revisar el PDF). |
| **Plantilla `recibo_egreso.jrxml`** | Estructura completa de bandas JRXML 7.x, expresiones `$F{...}` / `$P{...}`, `textAdjust="StretchHeight"`, aviso `DOCUMENTO ANULADO`, marca diagonal y bloque de auditoría en geometría Carta preliminar con marcador neutro de logo. | Ajuste exclusivo de `pageWidth`/`pageHeight`, márgenes, coordenadas de layout fino, incorporación del logo oficial en alta resolución y activación/desactivación de `P_MOSTRAR_DATOS_EMISOR`. |
| **Validación y Aprobación** | Pruebas técnicas automatizadas (redondeo `HALF_UP`, `America/Bogota` con JVM en UTC, textos largos 255/500 chars, fuentes embebidas, tamaño PDF `< 150 KB`, seguridad `401`/`403`/`404`). | Conciliación visual lado a lado (PDF/escaneo original vs PDF JasperReports), acta de diferencias (**Aceptadas** vs **Pendientes**) y aprobación explícita del propietario antes de cerrar el reporte oficial. |

---

## 8. Matriz Mínima de Pruebas de Validación del Reporte (Para E5 / `qa-security`)

Antes de dar por aceptado `recibo_egreso.jrxml` en la Ola 1, `qa-security` y `reports-specialist` verificarán:

| # | Caso de prueba | Entrada representativa | Resultado esperado verificable |
|---|---|---|---|
| 1 | **Egreso `ACTIVO` mínimo** | `valor = 1000.00`, `estado = 'ACTIVO'` | PDF válido (`%PDF-`), muestra `$ 1.000`, **sin** `DOCUMENTO ANULADO`, **sin** marca diagonal y **sin** bloque de auditoría ni espacio muerto superior. |
| 2 | **Redondeo `HALF_UP` sin alterar BD** | `valor = 1000.49` y `valor = 1000.50` | PDF muestra `$ 1.000` y `$ 1.001` respectivamente; valor en PostgreSQL permanece intacto en `NUMERIC(14,2)`. |
| 3 | **Desbordamiento de texto (`StretchHeight`)** | `beneficiarioNombre` (120 chars), `concepto` (255 chars), `letras` (255 chars) | Cero truncamiento, cero solapamiento con bloque de firmas (`positionType="Float"`), firmas íntegras (`splitType="Prevent"`). |
| 4 | **Monto de borde máximo** | `valor = 999999999999.99` | Formateado completo sin recorte horizontal ni `###`. |
| 5 | **Egreso `ANULADO` completo** | `estado = 'ANULADO'`, motivo de 500 chars | Muestra los 3 elementos: aviso superior **`DOCUMENTO ANULADO`**, marca de agua diagonal **`ANULADO`** legible sobre `<background>`, y bloque de auditoría con `usuario`, `fecha`, `hora` (`America/Bogota`) y `motivo` íntegro (`StretchHeight`). |
| 6 | **Determinismo de zona horaria** | JVM ejecutando en `UTC`, egreso `23:30-05:00` | Fecha y hora impresas corresponden exactamente a `America/Bogota` (mismo día, sin salto al día siguiente UTC). |
| 7 | **Portabilidad de fuentes y peso** | Inspección de metadatos PDF (`PDFBox` / `pdffonts`) | 100% fuentes embebidas (`Liberation Sans` / `Liberation Sans Narrow`), cero sustitución del SO, peso del PDF optimizado (`< 150 KB` con logo PNG/SVG). |
| 8 | **Seguridad y permisos HTTP** | `GET /api/v1/egresos/{numero}/pdf` | `200 OK` (`Content-Type: application/pdf`, `Content-Disposition: inline; filename="recibo-egreso-{numero}.pdf"`) para `ADMIN`, `ACCOUNTANT`, `SELLER`; `401` anónimo; `404` RFC 7807 para número inexistente; cero stack traces. |
