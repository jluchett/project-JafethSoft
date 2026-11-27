---
name: software-architecture
description: Define la arquitectura modular, límites de contexto, reglas de dependencia, contratos API versionados y registros de decisiones técnicas (ADR) para sistemas empresariales y procesos de migración. Usar cuando el usuario pida diseñar o evaluar arquitecturas de software, estructurar módulos, definir contratos entre frontend y backend, establecer estándares transversales o documentar decisiones técnicas.
---

# Arquitectura de Software, Límites Modulares y Gobierno Técnico

## Alcance
* **Incluye:** Caracterización de contexto operativo y atributos de calidad (NFRs), diseño de monolito modular (*Bounded Contexts*), gobierno de dependencias entre capas, especificación de contratos API y versionado, arquitectura transversal (seguridad, observabilidad, despliegue) y documentación formal mediante ADRs con supuestos y riesgos.
* **Excluye:** Implementación detallada de código específico por tecnología (delegada a `java-springboot`, `react-uiux`, `access-postgresql`, `jasperreports-pdf` y `devops-deployment`) y fragmentación prematura en sistemas distribuidos sin justificación cuantitativa.

## Reglas Críticas (Invariantes)
1. **Monolito Modular por defecto (Zero Resume-Driven Microservices):** Iniciar siempre con un monolito modular bien delimitado. Prohibido introducir microservicios por moda o sin una justificación cuantitativa explícita (aislamiento de escalado extremo, ciclos de vida incompatibles o múltiples equipos autónomos) que compense el costo operativo de red, consistencia eventual y observabilidad distribuida.
2. **Inversión de Dependencias y Pureza del Dominio:** Separar estrictamente `Presentación`, `Aplicación`, `Dominio` e `Infraestructura`. Todas las dependencias apuntan hacia el `Dominio`; prohibido alojar lógica de negocio en controladores REST, componentes UI, vistas SQL o scripts de despliegue.
3. **Contratos antes que Implementación (*Contract-First*):** Especificar y acordar los contratos API (OpenAPI, esquemas de mensajes y DTOs) y su política de versionado antes de desarrollar integraciones o acoplar frontend y backend.
4. **Aislamiento de Modelos (DTOs vs. Persistencia):** Mantener los DTOs de entrada/salida separados de las entidades de persistencia y del modelo de dominio para evitar fuga de esquema interno, acoplamiento estructural y rupturas accidentales de compatibilidad.
5. **Trazabilidad en ADRs con Supuestos y Riesgos:** Ninguna decisión arquitectónica relevante se toma de manera tácita. Toda elección debe quedar documentada en un ADR (*Architecture Decision Record*) que incluya explícitamente contexto, alternativas evaluadas, decisión, consecuencias, **supuestos** y **riesgos con su mitigación**.

## Procedimiento de Ejecución

### Fase 1: Caracterización de Contexto, Restricciones y Atributos de Calidad
Antes de elegir patrones o tecnologías, dimensionar la realidad operativa del sistema:
* **Contexto y restricciones:** Número real de usuarios concurrentes y totales, volumen y crecimiento proyectado de datos, ventanas horarias de operación, presupuesto/infraestructura disponible y capacidades del equipo de mantenimiento.
* **Integraciones y canales:** Identificar dependencias externas (bases de datos heredadas, generación de PDFs, servicios de impresión, correo, autenticación corporativa) y requisitos de acceso remoto o local.
* **Atributos de calidad (NFRs):** Definir metas verificables para **seguridad**, **observabilidad**, **mantenibilidad**, **rendimiento** (latencia y concurrencia) y **despliegue**.

### Fase 2: Descomposición Modular y Límites de Contexto
Estructurar el sistema en módulos funcionales altamente cohesionados y débilmente acoplados:
* **Fronteras de módulo (*Bounded Contexts*):** Agrupar funcionalidades por capacidad de negocio y no por capas técnicas horizontales.
* **Propiedad exclusiva de datos:** Cada módulo es dueño exclusivo de sus tablas o esquemas en base de datos. Prohibido que un módulo consulte o modifique directamente tablas internas de otro; toda interacción inter-modular debe ocurrir mediante interfaces de servicio públicas o eventos de dominio.
* **Reglas de dependencia verificables:** Establecer restricciones arquitectónicas automatizadas (ej. ArchUnit en Java o reglas de linter de fronteras en TypeScript) para impedir dependencias cíclicas o saltos indebidos entre módulos y capas.

### Fase 3: Arquitectura Interna por Capas
Dentro de cada módulo, organizar las responsabilidades siguiendo la regla de dependencia hacia el centro:
1. **Presentación (`controller` / `ui`):** Adaptadores de entrada que validan sintaxis, traducen peticiones HTTP/eventos de usuario a invocaciones de casos de uso y serializan DTOs de respuesta.
2. **Aplicación (`application` / `use-case`):** Orquestación de flujos de negocio, demarcación transaccional, verificación de permisos y publicación de eventos.
3. **Dominio (`domain`):** Entidades, objetos de valor (*Value Objects*), reglas invariantes y puertos (*interfaces*) libres de dependencias de frameworks web o de persistencia.
4. **Infraestructura (`infrastructure`):** Implementación técnica de puertos (repositorios SQL, motores de reportes, almacenamiento de archivos, clientes HTTP externos).

### Fase 4: Gobierno de Contratos API y Versionado
* **Definición previa:** Redactar el contrato OpenAPI (rutas, métodos, payloads JSON, códigos HTTP y respuestas de error `ProblemDetail` RFC 9457) antes de iniciar el desarrollo paralelo entre capas.
* **Estrategia de versionado:** Adoptar versionado explícito desde el inicio (ej. prefijo en URI `/api/v1/...`) y definir reglas de evolución compatible hacia atrás (*backward compatibility*: permitir añadir campos opcionales sin eliminar ni renombrar campos activos sin ciclo de deprecación).
* **Estándares de contrato:** Unificar convenciones de paginación, ordenamiento, filtrado, formatos de fecha ISO-8601 (`UTC`) e idempotencia en operaciones críticas.

### Fase 5: Arquitectura Transversal (*Cross-Cutting Concerns*)
Definir mecanismos únicos y consistentes para todo el sistema:
* **Seguridad:** Esquema único de autenticación, autorización basada en roles/permisos bajo principio de mínimo privilegio, protección contra inyección/CSRF/XSS y trazabilidad de auditoría en operaciones críticas.
* **Observabilidad:** Propagación de `Correlation-ID` de extremo a extremo, logging estructurado sin exposición de datos sensibles y endpoints estándar de salud (`liveness` y `readiness`).
* **Despliegue y coexistencia:** Diseñar el empaquetado como unidad desplegable coherente (monolito modular), migraciones de base de datos versionadas y estrategia de convivencia o corte gradual respecto al sistema heredado.

### Fase 6: Documentación de Decisiones (ADR) y Análisis de Riesgos
Registrar cada decisión estructural utilizando la plantilla estándar de ADR, asegurando que los **supuestos** que sostienen la elección y los **riesgos** derivados queden visibles para futuras auditorías.

## Plantilla Estándar de ADR (*Architecture Decision Record*)

```markdown
# ADR-XXX: [Título corto de la decisión]
* **Estado:** Propuesto | Aceptado | Reemplazado por ADR-YYY
* **Fecha:** YYYY-MM-DD

## Contexto y Problema
[Descripción del problema técnico o de negocio, restricciones y atributos de calidad en juego.]

## Supuestos Clave
* [Supuesto 1: ej. Concurrencia máxima estimada de 20 usuarios simultáneos.]
* [Supuesto 2: ej. Equipo de mantenimiento reducido operando en horario de oficina.]

## Opciones Evaluadas
1. **Opción A:** [Descripción, ventajas y desventajas.]
2. **Opción B:** [Descripción, ventajas y desventajas.]

## Decisión
Elegimos **[Opción X]** porque [justificación alineada con contexto y NFRs].

## Consecuencias
* **Positivas:** [Beneficios operativos, de simplicidad o velocidad.]
* **Negativas / Trade-offs:** [Limitaciones aceptadas.]

## Riesgos y Mitigación
* **Riesgo:** [Qué podría fallar o invalidar un supuesto] → **Mitigación / Disparador de revisión:** [Acción preventiva o umbral que obliga a reevaluar la arquitectura].