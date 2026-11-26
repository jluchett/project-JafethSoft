---
name: software-architecture
description: Guía de arquitectura modular, contratos y decisiones técnicas para la migración.
---

# Software Architecture

# Procedimiento
1. Comprender alcance, restricciones, usuarios, integraciones y cargas.
2. Preferir monolito modular inicialmente; justificar cualquier servicio separado.
3. Separar presentación, aplicación, dominio e infraestructura.
4. Definir límites de módulos y dependencias permitidas.
5. Documentar decisiones (contexto, opciones, decisión, consecuencias).
6. Establecer contratos API y versionado antes de implementar integraciones.
7. Considerar seguridad, observabilidad, mantenibilidad, rendimiento y despliegue.

# Criterios
- No introducir microservicios por moda.
- Evitar lógica de negocio en controladores o componentes UI.
- Mantener DTO separados de entidades persistentes cuando sea útil.
- Cada decisión debe incluir supuestos y riesgos.
