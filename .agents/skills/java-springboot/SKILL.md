---
name: java-springboot
description: Diseña e implementa servicios backend en Java 21+ y Spring Boot siguiendo arquitectura por capas, APIs RESTful documentadas, persistencia transaccional segura, validación estricta y pruebas automatizadas con JUnit 5 y Mockito. Usar cuando el usuario pida crear o refactorizar microservicios, endpoints REST, lógica de negocio, repositorios, manejo de errores o suites de prueba en Spring Boot.
---

# Desarrollo Backend en Java y Spring Boot

## Alcance
* **Incluye:** Diseño e implementación de APIs REST, modelado de dominio y casos de uso, persistencia relacional segura, validación de entradas, autorización, manejo global de errores (RFC 9457), pruebas unitarias y de integración, y documentación técnica/OpenAPI.
* **Excluye:** Inferencia o invención de reglas de negocio ambiguas sin confirmación previa, y configuración de infraestructura productiva (cubierta por `devops-deployment`).

## Reglas Críticas (Invariantes)
1. **Cero suposiciones ante ambigüedad:** Nunca migrar ni implementar lógica de negocio ambigua, incompleta o contradictoria por intuición. Detenerse y solicitar aclaración explícita al arquitecto o usuario antes de codificar el caso de uso.
2. **Aislamiento de entidades (DTOs obligatorios):** Prohibido exponer entidades de persistencia (`@Entity`) directamente en controladores REST como entrada o salida. Usar DTOs inmutables (`Java record`) y mapeadores explícitos para evitar fuga de esquema y vulnerabilidades de *mass assignment*.
3. **Seguridad SQL e inyección:** Toda consulta debe usar parámetros enlazados (*bind parameters* vía Spring Data, `JdbcClient` o JPQL nombrado). Prohibido concatenar cadenas con entrada del usuario en SQL o JPQL.
4. **Fronteras transaccionales explícitas:** Definir `@Transactional` en la capa de aplicación/servicio (nunca en controladores), usando `@Transactional(readOnly = true)` para consultas y evitando mantener transacciones abiertas durante llamadas a servicios externos.
5. **Inyección por constructor y stack fijado:** Usar Java 21 como línea base con versiones estables y compatibles gestionadas por el BOM de Spring Boot en Maven (`./mvnw`). Prohibido usar inyección de dependencias por campo (`@Autowired` en atributos).

## Estándares de Arquitectura y Diseño

### Estructura por Capas y Dependencias
Organizar el código por funcionalidad (*package-by-feature*) o capas estrictas donde las dependencias apuntan siempre hacia el dominio:
* **`controller` (Adaptador Web):** Mapeo HTTP, validación sintáctica (`@Valid`), extracción de contexto de seguridad y delegación al servicio. Debe mantenerse delgado, sin lógica de negocio ni acceso directo a repositorios.
* **`application / service` (Casos de Uso):** Orquestación de flujos de negocio, control transaccional (`@Transactional`), coordinación de repositorios y emisión de eventos.
* **`domain` (Núcleo de Negocio):** Entidades, objetos de valor (*Value Objects*), reglas invariantes y excepciones de dominio libres de dependencias HTTP o de transporte.
* **`infrastructure / repository` (Persistencia e Integraciones):** Repositorios Spring Data JPA / `JdbcClient`, migraciones de esquema (Flyway/Liquibase) y clientes externos.
* **`dto` (Contratos de Intercambio):** `record` de Java para `Request` y `Response` con anotaciones de **Jakarta Bean Validation** (`@NotNull`, `@NotBlank`, `@Size`, `@Positive`, `@Email`).

### Manejo Uniforme de Errores (RFC 9457)
* Centralizar el manejo de excepciones mediante `@RestControllerAdvice` devolviendo objetos estándar `ProblemDetail` (`application/problem+json`).
* Mapear semánticamente cada escenario: `400 Bad Request` (validación/formato), `401 Unauthorized` (no autenticado), `403 Forbidden` (sin permisos), `404 Not Found` (recurso inexistente), `409 Conflict` (estado inválido o duplicidad) y `500 Internal Server Error` (fallo no controlado, ocultando siempre *stack traces* y detalles internos de SQL).

## Procedimiento de Ejecución

### Fase 1: Revisión de Contrato y Reglas de Negocio
* Analizar las especificaciones funcionales, reglas de negocio y contratos API aprobados (OpenAPI/Swagger o esquemas de petición/respuesta).
* Identificar vacíos funcionales, casos borde o reglas ambiguas y documentar preguntas puntuales para el arquitecto antes de escribir código.

### Fase 2: Modelado de Dominio y Contratos DTO
* Diseñar las entidades, estados válidos, excepciones de negocio y DTOs (`record`) de entrada/salida.
* Incorporar anotaciones de **Jakarta Bean Validation** en todos los DTOs de entrada y definir grupos de validación si difieren entre creación (`POST`) y actualización (`PUT`/`PATCH`).

### Fase 3: Persistencia y Capa de Servicio
* Implementar repositorios con consultas parametrizadas, índices acordes a los filtros de búsqueda y paginación (`Pageable`) en listados para evitar cargas completas en memoria.
* Implementar servicios con inyección por constructor, demarcación explícita de `@Transactional` y logging estructurado sin exponer credenciales ni datos sensibles.

### Fase 4: Controlador REST y Autorización
* Implementar controladores delgados utilizando `ResponseEntity` con códigos HTTP precisos (`201 Created` + cabecera `Location` en altas, `200 OK` / `204 No Content` en actualizaciones/borrados).
* Proteger endpoints mediante **Spring Security** aplicando principio de mínimo privilegio (`@PreAuthorize` o reglas explícitas en `SecurityFilterChain`) y documentar cada operación con anotaciones OpenAPI (`@Operation`, `@ApiResponse`).

### Fase 5: Estrategia de Pruebas y Verificación
Construir una suite automatizada rápida y determinista:
1. **Pruebas unitarias (JUnit 5 + Mockito + AssertJ):** Validar reglas de dominio y casos de uso en `service` aislando dependencias externas y cubriendo caminos felices y excepciones.
2. **Pruebas de capa web (`@WebMvcTest`):** Verificar serialización JSON, códigos HTTP, reglas de `@Valid`, respuestas `ProblemDetail` y restricciones de seguridad.
3. **Pruebas de persistencia e integración (`@DataJpaTest` / `@SpringBootTest` + Testcontainers):** Validar consultas reales, restricciones de BD y transacciones contra PostgreSQL cuando aplique.
4. **Ejecución de build:** Verificar compilación y pruebas ejecutando `./mvnw test` y `./mvnw verify`.

### Fase 6: Documentación Técnica y Decisiones
* Entregar especificación actualizada de endpoints (método, ruta, payloads, códigos de error y permisos requeridos) junto con los **ADR** (*Architecture Decision Records*) relevantes.

## Matriz de Responsabilidad por Capa

| Capa | Responsabilidad Principal | Restricción / Prohibición |
| :--- | :--- | :--- |
| **`controller`** | Recibir HTTP, validar `@Valid`, invocar servicio, devolver `ResponseEntity` | Prohibido contener lógica de negocio, transacciones o inyectar repositorios. |
| **`service`** | Orquestar casos de uso, gestionar `@Transactional`, aplicar reglas de negocio | Prohibido manipular objetos HTTP (`HttpServletRequest`, códigos de estado). |
| **`domain`** | Encapsular invariantes, estado y comportamiento puro del negocio | Prohibido depender de anotaciones web o detalles de serialización JSON. |
| **`repository`** | Ejecutar consultas parametrizadas y persistir agregados | Prohibido concatenar strings en SQL/JPQL o resolver reglas de presentación. |
| **`dto`** | Transportar y validar datos en la frontera de la API (`Java record`) | Prohibido reutilizar entidades `@Entity` como DTO de entrada o salida. |

## Entregables que Debe Generar el Agente
1. **Lista de Aclaraciones (si aplica):** Preguntas bloqueantes sobre reglas ambiguas antes de codificar.
2. **Código Fuente por Capas:** DTOs (`record`), entidades/dominio, repositorios, servicios transaccionales, controladores REST y `@RestControllerAdvice` (`ProblemDetail`).
3. **Suite de Pruebas:** Clases de prueba con JUnit 5 y Mockito (más pruebas de integración/slice cuando corresponda) verificadas con `./mvnw verify`.
4. **Documentación de API y Decisiones:** Resumen de endpoints, matriz de errores HTTP, permisos requeridos y decisiones técnicas tomadas.