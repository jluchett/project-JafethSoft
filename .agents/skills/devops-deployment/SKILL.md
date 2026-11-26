---
name: devops-deployment
description: Prepara entornos, builds, configuración segura, backups, despliegue y operación.
---

# Devops Deployment

# Procedimiento
1. Documentar versiones de Java, Node, Maven, PostgreSQL y sistema operativo.
2. Separar configuración local, test y producción.
3. Usar variables de entorno o gestor de secretos; no versionar credenciales.
4. Crear builds reproducibles y checks de CI.
5. Definir logs, health checks y monitorización.
6. Documentar backup y prueba de restauración.
7. Preparar despliegue reversible y plan de rollback.

# Reglas
- No publicar ni cambiar infraestructura productiva sin aprobación.
- No incluir secretos en .env versionados; proporcionar .env.example.
- No borrar volúmenes ni bases de datos.
- Validar restauración, no solo creación de backup.
