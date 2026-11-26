---
name: testing-security
description: Ejecuta pruebas funcionales, técnicas, de regresión y revisiones de seguridad web.
---

# Testing Security

# Estrategia
- Unitarias: reglas de negocio y utilidades.
- Integración: persistencia, transacciones y servicios.
- API: contratos, validación, autorización y errores.
- UI: flujos críticos y estados.
- Regresión: equivalencia con el sistema VB.NET.
- Seguridad: autenticación, autorización, inyección, XSS, CSRF según arquitectura, exposición de secretos y controles de acceso.

# Procedimiento
1. Derivar casos de prueba de requisitos y trazabilidad.
2. Priorizar operaciones críticas y datos sensibles.
3. Reproducir defectos con pasos y datos de prueba.
4. Clasificar severidad e impacto.
5. Verificar correcciones con regresión.
6. Emitir informe de salida con bloqueantes y riesgos residuales.

No declarar aprobado un módulo sin evidencia reproducible.
