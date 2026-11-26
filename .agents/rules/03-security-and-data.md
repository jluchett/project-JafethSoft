---
trigger: always_on
description: Protección de datos, secretos, base Access original, migraciones y operaciones irreversibles.
---
# Seguridad y datos
- El proyecto VB.NET original es solo lectura y debe conservarse intacto.
- Trabajar con copias de Access; no usar producción para experimentación.
- No borrar, truncar, sobrescribir ni migrar destructivamente datos sin aprobación humana explícita.
- No ejecutar DDL/DML de producción ni despliegues productivos.
- No almacenar contraseñas, tokens, connection strings ni secretos en Git.
- Usar consultas parametrizadas y validar toda entrada.
- Aplicar autenticación y autorización en backend; ocultar botones en frontend no es control de seguridad.
- Anonimizar datos sensibles antes de compartirlos con agentes.
- Toda migración debe incluir respaldo, conciliación, estrategia de rollback y evidencia.
