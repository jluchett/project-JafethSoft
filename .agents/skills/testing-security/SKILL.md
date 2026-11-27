---
name: testing-security
description: Diseña y ejecuta estrategias de aseguramiento de calidad (pirámide de pruebas unitarias, integración, API, UI y regresión) y auditorías de seguridad web (OWASP Top 10 / ASVS) para aplicaciones empresariales y migraciones. Usar cuando el usuario pida crear planes o casos de prueba, escribir tests automatizados, validar seguridad de endpoints/frontend, reproducir defectos o emitir dictámenes de salida QA.
---

# Aseguramiento de Calidad (QA), Pruebas Automatizadas y Seguridad Web

## Alcance
* **Incluye:** Derivación de casos de prueba basados en riesgos y trazabilidad, automatización en todos los niveles (unitarias, integración, API, UI y regresión frente a VB.NET), pruebas negativas y de valores límite, verificación de controles de seguridad web (autenticación, autorización/IDOR, inyección, XSS, CSRF, secretos y cabeceras), gestión reproducible de defectos y dictamen formal de liberación.
* **Excluye:** Pruebas intrusivas o de denegación de servicio (DDoS) sobre entornos productivos y aprobación de módulos sin evidencia objetiva y reproducible.

## Reglas Críticas (Invariantes)
1. **Evidencia reproducible obligatoria (Zero Trust Approval):** Nunca declarar aprobado un módulo, endpoint o corrección sin evidencia verificable adjunta (logs de ejecución automatizada, trazas HTTP, capturas o diffs de base de datos).
2. **Prohibición de datos productivos:** Nunca ejecutar pruebas funcionales, exploratorias o de seguridad contra producción ni utilizando datos reales sin anonimización certificada.
3. **Pruebas deterministas y aisladas:** Toda prueba automatizada debe ser repetible en cualquier orden, aislar su estado (transacciones revertidas o contenedores efímeros) y evitar dependencias de relojes del sistema o servicios externos inestables.
4. **Seguridad verificada por defecto (Shift-Left Security):** Todo flujo crítico debe evaluarse tanto en su operación legítima como frente a escalada de privilegios, manipulación de identificadores (IDOR/BOLA), entradas maliciosas y fuga de información sensible.
5. **Bloqueo de liberación ante hallazgos críticos o altos:** Ningún módulo puede recibir dictamen `Aprobado (Go)` mientras existan defectos funcionales de severidad **Crítica** o **Alta** abiertos, o vulnerabilidades de seguridad sin mitigar.

## Estrategia Integral de Pruebas y Seguridad

### 1. Pirámide de Pruebas Automatizadas
* **Pruebas Unitarias (Base rápida):** Validar reglas de negocio puras, cálculos financieros, reglas de redondeo, transformaciones y utilidades de dominio sin red ni base de datos.
* **Pruebas de Integración:** Verificar persistencia real contra PostgreSQL (mediante Testcontainers con la misma versión del motor productivo), fronteras transaccionales (`@Transactional`), restricciones de integridad y generación de reportes PDF.
* **Pruebas de API (Contrato y Negativas):** Validar conformidad con OpenAPI, códigos de estado HTTP exactos, payloads inválidos o malformados (respuestas `ProblemDetail` RFC 9457), paginación, ordenamiento y concurrencia.
* **Pruebas de UI (Componentes y E2E):** Validar flujos críticos de extremo a extremo, cobertura explícita de los 5 estados (`loading`, `empty`, `error`, `success`, `disabled`), validación de formularios, navegación por teclado y diseño responsivo.
* **Pruebas de Regresión y Paridad (VB.NET):** Ejecutar escenarios comparativos con conjuntos de datos equivalentes entre el sistema heredado y el moderno para confirmar paridad funcional y evitar regresiones tras cada cambio.

### 2. Revisión de Seguridad Web (OWASP Top 10 / ASVS)
* **Autenticación y Gestión de Sesiones:** Verificar expiración de sesiones/tokens, atributos seguros en cookies (`HttpOnly`, `Secure`, `SameSite`), políticas de contraseñas y protección contra fuerza bruta.
* **Control de Acceso (AuthZ, BOLA / IDOR):** Comprobar principio de mínimo privilegio por rol y validar que ningún usuario pueda consultar, modificar o eliminar registros ajenos manipulando IDs en rutas, parámetros o cuerpos JSON.
* **Prevención de Inyección:** Auditar consultas SQL, filtros dinámicos, parámetros de reportes (`JasperReports` `$P{...}`) y carga de archivos frente a SQL Injection, Command Injection y Path Traversal.
* **XSS, CSRF y Configuración HTTP:** Verificar escape/sanitización de salidas en React (prohibir `dangerouslySetInnerHTML` sin sanitización), protección CSRF coherente con el esquema de autenticación, políticas CORS restrictivas y cabeceras de seguridad (`Content-Security-Policy`, `X-Content-Type-Options`).
* **Protección de Secretos y Manejo de Errores:** Confirmar ausencia de credenciales o tokens en el código fuente, bundles compilados de frontend, logs o respuestas HTTP (las respuestas `500` nunca deben exponer *stack traces* ni consultas SQL).

## Procedimiento de Ejecución

### Fase 1: Derivación de Casos desde Requisitos y Trazabilidad
* Revisar los criterios de aceptación, contratos API y la matriz de trazabilidad (`migration-validation`) para asegurar cobertura completa de cada caso de uso.
* Diseñar escenarios cubriendo camino feliz, valores límite, campos nulos/vacíos, estados de concurrencia y flujos de error.

### Fase 2: Priorización por Riesgo y Datos de Prueba
* Priorizar operaciones financieras, mutaciones críticas de base de datos, emisión de reportes oficiales y flujos con manejo de datos sensibles o permisos elevados.
* Preparar datasets sintéticos deterministas que cubran tanto casos nominales como casos borde heredados de VB.NET.

### Fase 3: Ejecución Automatizada y Auditoría de Seguridad
* Ejecutar la suite automatizada en todos sus niveles (unitaria, integración, API, UI) y realizar pruebas dirigidas de seguridad sobre endpoints y vistas críticas.
* Registrar trazas completas de ejecución, tiempos de respuesta y estado resultante en base de datos.

### Fase 4: Reproducción y Clasificación de Defectos
* Documentar cada fallo o vulnerabilidad con un reporte reproducible: entorno, precondiciones, pasos exactos, datos/payload de entrada, resultado obtenido, resultado esperado y evidencia adjunta.
* Asignar severidad e impacto operativo conforme a la matriz oficial.

### Fase 5: Verificación de Correcciones y Regresión
* Tras aplicar un parche, re-ejecutar primero el caso específico que reprodujo el defecto y posteriormente la suite completa de regresión del módulo afectado para descartar efectos colaterales.

### Fase 6: Informe de Salida y Riesgos Residuales
* Consolidar métricas de cobertura, resultados de pruebas, defectos resueltos y cualquier riesgo residual aceptado formalmente, emitiendo un dictamen claro (`Go` o `No-Go`).

## Matriz de Severidad y Criterios de Bloqueo

| Severidad | Definición e Impacto | Criterio de Liberación (Release Gate) |
| :--- | :--- | :--- |
| **Crítica** | Pérdida o corrupción de datos, fallo de seguridad explotable (bypass de auth, IDOR, SQLi), caída del sistema o cálculo financiero erróneo. | **Bloqueante absoluto.** Impide cualquier avance o pase a producción. |
| **Alta** | Funcionalidad principal inoperante sin alternativa viable, ruptura de paridad con VB.NET en flujo clave o exposición de información interna. | **Bloqueante.** Debe corregirse y verificarse con regresión antes de aprobar. |
| **Media** | Fallo en flujo secundario con alternativa operativa, validación incompleta en caso borde o problema menor de UI/accesibilidad. | No bloquea si existe plan de remediación acordado y riesgo residual aprobado. |
| **Baja** | Detalle cosmético, mejora menor de texto o ajuste visual sin impacto funcional ni de seguridad. | No bloqueante; pasa a backlog priorizado. |

## Entregables que Debe Generar el Agente
1. **Plan y Matriz de Casos de Prueba:** Casos detallados (nominales, borde, negativos y de seguridad) vinculados a los IDs de trazabilidad funcional.
2. **Suite de Pruebas Automatizadas:** Código de pruebas unitarias, integración, API y/o UI listo para ejecutarse en el pipeline CI.
3. **Bitácora de Defectos y Hallazgos de Seguridad:** Reportes reproducibles con pasos, payloads, evidencia y clasificación de severidad.
4. **Informe de Salida QA y Seguridad:** Resumen ejecutivo y técnico con tasas de éxito, evidencia verificable, riesgos residuales documentados y dictamen formal (`Go` / `No-Go`).