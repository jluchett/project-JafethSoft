---
trigger: always_on
description: Estándares comunes de arquitectura, límites de módulos y contratos entre frontend, backend y datos.
---
# Estándares de arquitectura
- Baseline objetivo inicial: Java 21, Spring Boot, React + Vite, PostgreSQL, JasperReports y Maven; confirmar versiones compatibles antes de fijarlas.
- Preferir monolito modular inicialmente; microservicios requieren justificación y aprobación.
- Separar frontend y backend mediante API REST documentada.
- No colocar reglas de negocio en controladores ni componentes de interfaz.
- No acoplar entidades de persistencia directamente a contratos públicos.
- Cambios en endpoints, DTO y esquema deben coordinarse con los agentes dependientes.
- No agregar dependencias sin justificar mantenimiento, licencia y compatibilidad.
- Registrar decisiones arquitectónicas en documentation/architecture/.
