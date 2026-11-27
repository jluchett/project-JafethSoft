---
name: react-uiux
description: Diseña y desarrolla interfaces web empresariales en React, Vite y TypeScript siguiendo estándares de arquitectura limpia, accesibilidad (WCAG 2.2 AA), diseño responsivo y consumo desacoplado de APIs REST. Usar cuando el usuario pida crear o refactorizar vistas, componentes UI, formularios validados, tablas de datos, layouts o integraciones frontend en React.
---

# Arquitectura Frontend y UI/UX Empresarial en React

## Alcance
* **Incluye:** Estructuración de proyectos React + Vite + TypeScript, arquitectura modular por capas, consumo tipado de APIs REST, diseño de formularios accesibles, tablas de datos con filtrado/ordenamiento/paginación, manejo integral de estados de interfaz y verificación responsiva.
* **Excluye:** Definición desde cero de identidad visual o tokens base (consumir los definidos por `design-system`) y ejecución de pruebas contra entornos o datos productivos.

## Reglas Críticas (Invariantes)
1. **Desacoplamiento estricto de red (Zero Fetch in Components):** Prohibido invocar `fetch`, `axios` o construir URLs directamente dentro de componentes visuales o páginas. Toda comunicación HTTP debe encapsularse en `services/` y exponerse a la UI mediante `hooks/` tipados.
2. **Adherencia al Design System:** Consumir exclusivamente los tokens CSS (`var(--...)`) y componentes base definidos en el sistema de diseño. Prohibido introducir colores hexadecimales, medidas arbitrarias o estilos aislados que rompan la consistencia visual.
3. **Tipado estricto en TypeScript:** Prohibido usar `any` o aserciones inseguras (`as unknown as ...`). Modelar explícitamente los contratos de petición/respuesta (`DTOs`) y estados de dominio en `types/`.
4. **Accesibilidad verificable (WCAG 2.2 AA):** Todo control de formulario debe tener `<label>` asociado (`htmlFor`/`id`), navegación completa por teclado, anillo de enfoque visible (`:focus-visible`), contraste mínimo `4.5:1` y atributos ARIA adecuados (`aria-invalid`, `aria-describedby`, `aria-live`).
5. **Aislamiento de datos de prueba:** Nunca conectar el entorno local de desarrollo o pruebas frontend contra APIs o bases de datos de producción. Utilizar entornos aislados, *mocks* controlados (ej. MSW) o datos sintéticos representativos.

## Arquitectura y Estándares de Ingeniería

### Estructura de Directorios
Organizar el código separando responsabilidades de presentación, estado e infraestructura:
* **`layouts/`:** Marcos estructurales persistentes (`AppShell`, `AuthLayout`, barra lateral, cabecera, navegación y área principal con enlace *Saltar al contenido*).
* **`pages/`:** Vistas asociadas a rutas que coordinan el layout, leen parámetros de URL y ensamblan componentes de dominio.
* **`components/`:** Piezas reutilizables divididas en UI base (botones, inputs, modales, tablas, alertas) y componentes de dominio.
* **`services/`:** Clientes HTTP configurados (interceptores de autenticación, manejo uniforme de errores RFC 9457 / `ProblemDetail`, serialización y cancelación mediante `AbortController`).
* **`hooks/`:** Hooks personalizados para encapsular estado servidor (caching, reintentos, invalidez), lógica de formularios y comportamiento reutilizable.
* **`styles/`:** Hojas de estilo modulares, utilidades globales y consumo de `tokens.css`.
* **`types/`:** Interfaces y tipos TypeScript alineados con los contratos OpenAPI/DTO del backend.

### Gestión de Estado y Sincronización
* **Estado de servidor (*Server State*):** Gestionar datos remotos mediante hooks dedicados (o librerías como TanStack Query) con caché, deduplicación, indicadores de carga y manejo de errores estructurado.
* **Estado en URL (*URL Search Params*):** Persistir filtros activos, término de búsqueda, columna de ordenamiento y página actual en la query string (`useSearchParams`) para permitir compartir enlaces y conservar contexto al navegar hacia atrás.
* **Estado local de UI:** Reservar `useState` / `useReducer` para interacciones efímeras de interfaz (apertura de paneles, selección de filas, pasos de asistente).

### Estándares de Formularios, Tablas y UX
* **Formularios y validación:** Validar tanto en cliente (esquemas tipados como Zod + React Hook Form o validación controlada) como reflejando errores devueltos por el backend. Mostrar mensajes de error claros inmediatamente debajo o junto al campo afectado, bloquear el botón de envío mientras `isSubmitting` sea verdadero y prevenir pérdida de datos ante navegación accidental si el formulario está modificado (*dirty*).
* **Tablas de datos empresariales:** Implementar búsqueda con *debounce* (`300ms`), filtros combinables, ordenamiento explícito y paginación (paginación en servidor cuando el volumen lo requiera). Alinear cifras y montos a la derecha con `font-variant-numeric: tabular-nums` y ofrecer alternativa responsiva o scroll horizontal accesible en pantallas pequeñas.
* **Moderación visual y de modales:** Priorizar jerarquía clara, densidad equilibrada y edición en línea o vistas dedicadas; evitar modales anidados o innecesarios para flujos complejos de captura de datos.

## Procedimiento de Ejecución

### Fase 1: Alineación con Design System y Contrato API
* Revisar los tokens visuales, componentes disponibles y patrones definidos en el `design-system`.
* Inspeccionar el contrato API (OpenAPI/Swagger o especificaciones de endpoints) para mapear DTOs, códigos de estado HTTP, estructura de errores (`ProblemDetail`) y reglas de paginación.

### Fase 2: Construcción de Infraestructura Base, Layout y Servicios
* Configurar el cliente HTTP en `services/` con manejo centralizado de errores, cabeceras de autenticación y soporte para `AbortSignal`.
* Implementar el `Layout` principal responsivo (escritorio, tablet y móvil) y verificar los componentes compartidos base antes de construir pantallas específicas.

### Fase 3: Implementación de Pantallas y Matriz de Estados
* Construir cada página conectando `hooks/` y `components/` sin acoplar llamadas de red en la vista.
* Garantizar que cada vista y componente interactivo implemente explícitamente los **5 estados obligatorios**: `loading`, `empty`, `error`, `success` y `disabled`.

### Fase 4: Verificación de Accesibilidad y Diseño Responsivo
* Auditar navegación completa únicamente con teclado (`Tab`, `Shift+Tab`, `Enter`, `Escape`), orden lógico de tabulación y gestión de foco al abrir/cerrar diálogos o alertas.
* Verificar ausencia de desbordamientos horizontales, legibilidad y áreas táctiles mínimas (`44x44px`) en viewports de **móvil (`360px–640px`)**, **tablet (`768px–1024px`)** y **escritorio (`≥1280px`)**.

### Fase 5: Pruebas de Flujo con Datos Sintéticos
* Validar caminos felices, validaciones de formulario, estados vacíos, timeouts y respuestas de error (`400`, `403`, `404`, `409`, `500`) utilizando únicamente datos de prueba o mocks locales.

## Matriz de Estados Obligatorios de Interfaz

| Estado | Cuándo Aplica | Comportamiento Visual y de Accesibilidad Exigido |
| :--- | :--- | :--- |
| **`loading`** | Petición inicial en curso o mutación en progreso | Mostrar `Skeleton` estructural en cargas iniciales (evitando saltos de layout/CLS) o indicador en botón durante envíos (`aria-busy="true"`). |
| **`empty`** | Consulta exitosa sin registros o sin coincidencias de filtro | Mostrar mensaje claro explicando la ausencia de datos y una acción directa (ej. *"Limpiar filtros"* o *"Crear primer registro"*). |
| **`error`** | Fallo de red, timeout o error HTTP (`4xx`/`5xx`) | Presentar alerta comprensible en lenguaje de negocio (sin stack traces), anunciada con `role="alert"` y botón de reintento cuando aplique. |
| **`success`** | Datos cargados correctamente o acción completada | Renderizar información estructurada y emitir confirmación breve (`aria-live="polite"`) tras guardar, actualizar o eliminar. |
| **`disabled`** | Acción no permitida por permisos, estado del registro o envío activo | Deshabilitar el control (`disabled` / `aria-disabled="true"`), aplicar contraste diferenciado y explicar el motivo si no es evidente. |

## Entregables que Debe Generar el Agente
1. **Capa de Tipos y Servicios (`types/` + `services/` + `hooks/`):** Contratos TypeScript estrictos, funciones de acceso a API desacopladas y hooks de consumo con manejo de errores.
2. **Layouts y Componentes Compartidos (`layouts/` + `components/`):** Estructura de navegación responsiva y componentes reutilizables alineados con los tokens del sistema de diseño.
3. **Páginas Funcionales (`pages/`):** Vistas completas con formularios validados, tablas filtrables/paginadas y cobertura explícita de los estados `loading`, `empty`, `error`, `success` y `disabled`.
4. **Checklist de Verificación UI/UX:** Confirmación de cumplimiento responsivo (móvil/tablet/escritorio), navegación por teclado, contraste WCAG AA y pruebas ejecutadas con datos sintéticos.
