---
name: design-system
description: Diseña, documenta y mantiene sistemas de diseño escalables basados en tokens CSS, componentes accesibles (WCAG 2.2 AA) y patrones de interfaz corporativos (dashboards, listados, detalle, formularios y reportes). Usar cuando el usuario pida crear o estructurar guías visuales, variables CSS/temas, librerías de componentes UI, estándares de estilo o plantillas de pantalla.
---

# Sistema de Diseño y Arquitectura UI

## Alcance
* **Incluye:** Arquitectura de tokens CSS en capas, tema base claro (white-label configurable), catálogo de componentes base con su matriz completa de estados, patrones de vista (dashboard, listados, detalle, edición y reportes imprimibles) y reglas de accesibilidad.
* **Excluye:** Creación de logotipo o branding definitivo antes de recibir los activos oficiales de marca, así como estilos ad-hoc fuera del sistema.

## Reglas Críticas (Invariantes)
1. **Identidad provisional desacoplada (White-Label First):** No inventar identidad corporativa definitiva (logotipos, tipografías propietarias ni colores finales de marca) antes de recibir los manuales o activos oficiales. Construir sobre una paleta neutra limpia para que aplicar la marca definitiva requiera modificar únicamente los tokens primitivos/semánticos.
2. **Cero valores mágicos (Strict Token Usage):** Prohibido escribir valores hardcodeados de color (`#hex`, `rgb()`), tipografía, espaciado o sombras dentro de componentes o vistas. Toda propiedad visual debe consumir variables CSS (`var(--...)`).
3. **Accesibilidad obligatoria (WCAG 2.2 AA):** Garantizar contraste mínimo de `4.5:1` para texto normal y `3:1` para texto grande, iconos y bordes de controles. Nunca comunicar estados (`error`, `success`, `warning`) solo con color; acompañar siempre con icono y texto explícito.
4. **Tema claro como estándar inicial:** Implementar tema claro (`light`) por defecto. Añadir tema oscuro (`[data-theme="dark"]`) únicamente si se solicita explícitamente o si el entorno operativo lo justifica, reutilizando exactamente los mismos tokens semánticos.
5. **Integridad de cascada:** Prohibido introducir hojas de estilo aisladas, estilos en línea con valores fijos o reglas `!important` que eludan o contradigan el sistema visual.

## Procedimiento de Ejecución

### Fase 1: Diagnóstico y Configuración del Tema Base
* Verificar si existen activos de marca aprobados (logos, paleta, tipografía). Si no existen, activar modo **Tema Provisional Neutro** usando pilas tipográficas del sistema (`system-ui`, `-apple-system`, `sans-serif` y `ui-monospace` para cifras/tablas).
* Definir la estrategia de distribución (archivo centralizado `tokens.css` en CSS nativo con Custom Properties, compatible con cualquier framework o HTML plano).

### Fase 2: Arquitectura de Tokens CSS (3 Capas)
Estructurar `tokens.css` separando definición de intención visual:
1. **Tokens Primitivos (escala bruta):** Valores sin contexto semántico (`--color-neutral-50` a `--color-neutral-950`, `--color-brand-600`, `--space-1` a `--space-16` en escala base `0.25rem` / `4px`).
2. **Tokens Semánticos (intención de uso):** Mapean primitivos a roles de interfaz (`--bg-canvas`, `--bg-surface`, `--bg-subtle`, `--text-primary`, `--text-secondary`, `--text-muted`, `--border-default`, `--border-focus`, `--action-primary-bg`, `--status-error-bg`, `--status-success-text`). Permiten cambiar toda la identidad o activar modo oscuro sin tocar un solo componente.
3. **Tokens de Componente (opcional/granular):** Variables específicas cuando un control requiere ajuste fino (`--btn-height-md`, `--input-padding-x`, `--card-radius`).

**Dimensiones mínimas obligatorias en `tokens.css`:**
* **Color:** Superficies, textos, bordes, acciones (primaria, secundaria, destructiva) y estados semánticos (`info`, `success`, `warning`, `error`).
* **Tipografía:** Escala modular en `rem` (o fluida con `clamp()`), pesos (`400`, `500`, `600`, `700`), interlineados (`--leading-tight`, `--leading-normal`) y tabular numerals (`font-variant-numeric: tabular-nums`) para cifras y tablas.
* **Espaciado, Radios y Bordes:** Escala consistente (`--space-*`), radios (`--radius-sm`, `--radius-md`, `--radius-lg`, `--radius-full`) y grosores de borde (`--border-width-thin`, `--border-width-thick`).
* **Elevación y Capas (`z-index`):** Sombras discretas (`--shadow-xs` a `--shadow-lg`) y escala explícita de apilamiento (`--z-base`, `--z-sticky`, `--z-dropdown`, `--z-modal`, `--z-toast`).
* **Breakpoints (Mobile-First):** `--bp-sm: 640px`, `--bp-md: 768px`, `--bp-lg: 1024px`, `--bp-xl: 1280px`.

### Fase 3: Especificación de Componentes y Matriz de Estados
Documentar cada componente base con su anatomía, variantes (`size`, `variant`), reglas de uso (*Cuándo usar / Cuándo evitar*) y comportamiento en **todos sus estados**:
* **Estados interactivos:** `default`, `hover`, `focus-visible` (anillo de enfoque de alto contraste siempre visible con teclado), `active`, `disabled` (sin eventos y contraste diferenciado) y `loading` (bloqueo de doble envío + indicador visual).
* **Estados de validación y datos:** `error` (borde + mensaje vinculado vía `aria-describedby`), `success` y `empty` (estado vacío accionable para tablas, listas y widgets).

| Componente | Variantes Mínimas | Consideraciones Críticas de UX y A11y |
| :--- | :--- | :--- |
| **Botones** | `primary`, `secondary`, `ghost`, `danger`; tamaños `sm`, `md`, `lg` | Un único botón `primary` por sección/modal; incluir estado `loading` con ancho estable. |
| **Inputs y Selects** | Texto, numérico, fecha, búsqueda, select nativo/personalizado | Etiqueta `<label>` visible siempre asociada (`for`/`id`); nunca usar `placeholder` como reemplazo de etiqueta. |
| **Tablas** | Compacta, estándar, con cabecera fija (`sticky`), ordenable y paginada | Alineación derecha y `tabular-nums` para montos/cantidades; scroll horizontal responsivo y estado `empty`. |
| **Badges** | `neutral`, `info`, `success`, `warning`, `danger` | Uso exclusivo para metadatos cortos o estados; no usar como botones interactivos. |
| **Alertas** | Inline (en formulario/sección) y Banner global | Roles ARIA (`role="alert"` / `aria-live="polite"`), icono semántico y acción clara si requiere corrección. |
| **Modales** | Confirmación, formulario breve, detalle rápido | Trampa de foco (`focus trap`), cierre con `Escape`, retorno de foco al disparador y bloqueo de scroll de fondo. |
| **Navegación** | Barra lateral (`sidebar`), barra superior (`topbar`), `breadcrumbs`, pestañas (`tabs`) | Indicar ruta activa con `aria-current="page"`; colapsable en viewports pequeños. |
| **Cards** | Contenedor estándar, tarjeta KPI, tarjeta accionable | Jerarquía clara (cabecera, cuerpo, pie opcional); evitar saturación de bordes y sombras anidadas. |

### Fase 4: Patrones de Vista Corporativos
Definir plantillas estructurales reutilizables para los 5 flujos principales:
1. **Dashboard:** Cabecera con filtros globales de periodo, fila de KPIs resumidos, gráficos/tablas de tendencia y estados vacíos claros si no hay métricas.
2. **Listados (Data Views):** Barra de búsqueda y filtros combinables, acciones masivas contextuales, tabla paginada con indicadores de ordenamiento y feedback de carga (`skeleton` o `spinner`).
3. **Vista de Detalle:** `Breadcrumbs`, encabezado con identificador y estado (`Badge`), acciones principales arriba a la derecha y bloques de información agrupados en grid responsivo.
4. **Edición / Formularios:** Agrupación lógica por secciones, validación en línea por campo, resumen de errores arriba si falla el envío y barra de acciones fija o clara (`Guardar` / `Cancelar` con aviso de cambios sin guardar).
5. **Reportes (Vista e Impresión):** Diseño de alta legibilidad optimizado tanto para pantalla como para exportación/impresión mediante reglas `@media print` (forzar fondo blanco y texto negro, ocultar navegación/botones, evitar cortes de fila con `break-inside: avoid` y mostrar encabezados de tabla repetibles).

### Fase 5: Auditoría de Consistencia y Contraste
Antes de dar por cerrado el sistema, verificar:
* Ratios de contraste WCAG AA en todas las combinaciones texto/fondo y estados interactivos.
* Ausencia de valores hardcodeados fuera de `tokens.css`.
* Coherencia de espaciado, radios y jerarquía tipográfica entre todos los componentes y patrones.

## Entregables que Debe Generar el Agente
1. **`tokens.css`:** Archivo listo para producción con tokens primitivos, semánticos, breakpoints y reglas base `@media print`.
2. **Guía de Fundamentos y Personalización de Marca:** Documentación de escalas visuales, reglas de contraste e instrucciones exactas para reemplazar el tema provisional cuando lleguen los activos corporativos.
3. **Catálogo de Componentes:** Especificación por componente con ejemplos de código limpio, variantes, matriz de estados y guía *Do / Don't*.
4. **Plantillas de Patrones:** Estructura base para Dashboard, Listado, Detalle, Edición y Reporte.