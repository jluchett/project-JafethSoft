---
name: java-springboot
description: Construye backend Java con Spring Boot, API REST, persistencia, validación y pruebas.
---

# Java Springboot

# Estándares
- Java 21 como baseline inicial; confirmar compatibilidad de dependencias.
- Maven para build.
- Spring Boot con versiones estables compatibles, fijadas en el proyecto.
- Capas controller, application/service, domain, infrastructure/repository y DTO.
- Validación con Jakarta Bean Validation.
- Manejo uniforme de errores y códigos HTTP.
- Transacciones explícitas en operaciones de negocio.
- SQL parametrizado; nunca concatenar entrada del usuario.
- Pruebas JUnit 5 y Mockito; integración cuando aplique.

# Procedimiento
1. Leer reglas de negocio y contrato API aprobados.
2. Definir modelo y casos de uso.
3. Implementar servicio y persistencia.
4. Implementar controlador fino.
5. Agregar validaciones, autorización y pruebas.
6. Ejecutar mvn test y mvn verify.
7. Documentar endpoint, errores, permisos y decisiones.

No migrar lógica ambigua por intuición; pedir aclaración al arquitecto.
