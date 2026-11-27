---
name: devops-deployment
description: Prepara entornos reproducibles, pipelines CI/CD, gestión segura de secretos, contenedores, observabilidad, políticas de backup/restauración y planes de despliegue con rollback para aplicaciones Java/Maven, Node.js y PostgreSQL. Usar cuando el usuario pida configurar entornos, Docker, CI/CD, variables de entorno, backups de base de datos, monitoreo o despliegues a producción.
---

# DevOps, Despliegue y Operación Segura

## Alcance
* **Incluye:** Matriz de versiones de runtime, segregación de entornos (`local`, `test`, `prod`), gestión de secretos y `.env.example`, builds reproducibles y contenerización, quality gates de CI, logging estructurado y health checks, estrategia de backup con verificación de restauración y runbook de despliegue/rollback.
* **Excluye:** Ejecución directa de cambios sobre infraestructura productiva o eliminación de volúmenes y bases de datos sin aprobación explícita.

## Reglas Críticas (Invariantes)
1. **Aprobación obligatoria en producción:** Nunca publicar artefactos, aplicar migraciones ni modificar infraestructura productiva sin confirmación explícita del usuario.
2. **Cero secretos en el repositorio:** Prohibido versionar archivos `.env`, contraseñas, tokens o llaves privadas. Incluir `.env` en `.gitignore` y mantener siempre sincronizado un `.env.example` con valores ficticios documentados.
3. **Protección de persistencia:** Prohibido ejecutar comandos destructivos sobre volúmenes o bases de datos (`docker compose down -v`, `docker volume rm`, `DROP DATABASE`, `TRUNCATE` en producción).
4. **Backup no probado = backup inexistente:** Toda estrategia de respaldo debe incluir automatización y prueba periódica de restauración (`pg_restore`) sobre una instancia aislada; generar el archivo `.dump` sin verificarlo es insuficiente.
5. **Versiones fijadas (Zero `:latest`):** Prohibido usar etiquetas flotantes (`latest`) en imágenes Docker base, PostgreSQL, runtimes o acciones de CI/CD.

## Procedimiento de Ejecución

### Fase 1: Matriz de Stack y Segregación de Entornos (12-Factor App)
* Fijar y documentar versiones exactas del ecosistema: **Java (LTS)**, **Maven Wrapper (`./mvnw`)**, **Node.js (LTS)**, **PostgreSQL** (versión mayor y menor exacta) y **Sistema Operativo** base.
* Separar estrictamente los perfiles `local`, `test` y `prod` mediante variables de entorno (`SPRING_PROFILES_ACTIVE`, `NODE_ENV`), sin condicionales hardcodeados por dominio o IP en el código fuente.
* Configurar validación *fail-fast* al arranque: la aplicación debe abortar con un mensaje claro si falta una variable de entorno obligatoria o tiene formato inválido.

### Fase 2: Gestión de Secretos y Configuración
* Inyectar credenciales exclusivamente en tiempo de ejecución mediante variables de entorno del sistema o un gestor de secretos (Vault, AWS Secrets Manager, Docker/Kubernetes Secrets).
* Crear `.env.example` agrupado por bloque funcional (Aplicación, PostgreSQL, Integraciones externas), especificando para cada variable si es obligatoria, el tipo de valor esperado y un ejemplo seguro.

### Fase 3: Builds Reproducibles y Contenerización
* Asegurar determinismo mediante archivos de bloqueo versionados (`pom.xml` + `./mvnw`, `package-lock.json`) y comandos limpios (`./mvnw -B -ntp clean verify`, `npm ci`).
* Diseñar `Dockerfile` **multi-etapa (*multi-stage*)**: separar la etapa de compilación del runtime final ligero (JRE slim / Node slim), ejecutar el proceso con usuario sin privilegios (`non-root`) y añadir `.dockerignore` para excluir `.git`, `.env`, `node_modules` y `target/`.
* Etiquetar imágenes y artefactos de forma inmutable usando el hash corto de Git (`git rev-parse --short HEAD`) junto con la versión semántica.

### Fase 4: Pipeline de Integración Continua (CI Gates)
Configurar validaciones automáticas bloqueantes antes de integrar cambios o generar releases:
1. **Linting y formato:** Verificación estática de estilo y sintaxis.
2. **Pruebas automatizadas:** Unitarias y de integración ejecutadas contra un motor PostgreSQL efímero (ej. Testcontainers) de la misma versión que producción.
3. **Seguridad:** Escaneo de secretos accidentales en commits (`gitleaks`) y auditoría de dependencias vulnerables (`npm audit`, OWASP Dependency-Check).
4. **Empaquetado:** Construcción del artefacto final verificando que el build no dependa de estado local.

### Fase 5: Observabilidad, Logs y Health Checks
* **Logs estructurados:** Emitir eventos en formato JSON hacia `stdout`/`stderr` (evitar rutas de archivo fijas dentro de contenedores) incluyendo `timestamp` ISO-8601, `level`, `service` y `correlation_id`. Nunca registrar contraseñas, tokens ni datos sensibles.
* **Probes de salud diferenciados:**
  * `Liveness` (`/health/live`): Confirma que el proceso responde y no está bloqueado (sin consultar dependencias externas).
  * `Readiness` (`/health/ready`): Verifica conectividad efectiva con PostgreSQL y servicios críticos antes de recibir tráfico.
* **Monitorización:** Definir métricas y alertas sobre tasa de errores HTTP `5xx`, latencia `p95/p99`, saturación del pool de conexiones a PostgreSQL y uso de memoria/disco.

### Fase 6: Backup y Prueba de Restauración
* **Respaldos automatizados:** Programar copias lógicas comprimidas (`pg_dump -Fc`) y/o archivado WAL con política de retención definida, cifrado y almacenamiento externo al servidor de aplicación.
* **Objetivos de recuperación:** Documentar **RPO** (pérdida máxima de datos tolerable) y **RTO** (tiempo máximo de recuperación).
* **Verificación de restauración:** Proveer un script automatizado (`verify_restore.sh`) que levante una instancia temporal de PostgreSQL, ejecute `pg_restore`, valide conteos de tablas críticas e integridad referencial y destruya la instancia temporal al finalizar.

### Fase 7: Despliegue Reversible y Plan de Rollback
* **Migraciones compatibles hacia atrás:** Aplicar el patrón **Expand/Contract** (con Flyway o Liquibase) para que la base de datos soporte simultáneamente la versión `N` y la `N-1` durante la ventana de despliegue.
* **Secuencia de despliegue:**
  1. Ejecutar backup previo al corte y confirmar integridad del archivo generado.
  2. Desplegar el artefacto/imagen inmutable etiquetado.
  3. Ejecutar *smoke tests* automatizados sobre endpoints críticos y validar `Readiness`.
  4. Mantener ventana de observación activa sobre logs y métricas.
* **Plan de rollback:** Documentar comandos exactos para revertir al tag anterior en minutos, criterios objetivos que disparan la reversión y protocolo de restauración de BD en caso de inconsistencia de datos.

## Matriz de Control por Entorno

| Dimensión | `local` (Desarrollo) | `test` (CI / Staging) | `prod` (Producción) |
| :--- | :--- | :--- | :--- |
| **Base de Datos** | Contenedor local con volumen persistente de desarrollo | Instancia efímera limpia por ejecución (Testcontainers / CI) | PostgreSQL gestionado o dedicado con backups automáticos |
| **Secretos** | `.env` local (ignorado en Git) | Secretos efímeros del runner CI | Gestor de secretos o variables inyectadas en runtime |
| **Logs** | Texto legible en consola (`DEBUG`/`INFO`) | JSON/Texto estructurado (`INFO`) | JSON estructurado a `stdout` (`INFO`/`WARN`/`ERROR`) |
| **Artefacto** | Build local incremental | Imagen/JAR candidato validado por CI | Imagen/JAR inmutable firmado con Git SHA |

## Entregables que Debe Generar el Agente
1. **Matriz de Stack y Arquitectura de Entornos:** Versiones fijadas y diagrama/flujo de promoción `local → test → prod`.
2. **Archivo `.env.example`:** Plantilla completa, comentada y libre de credenciales reales.
3. **Definición de Build y Contenedores:** `Dockerfile` multi-etapa (`non-root`), `.dockerignore` y `docker-compose.yml` para desarrollo local.
4. **Pipeline CI/CD:** Archivo de flujo automatizado con pruebas, escaneo de secretos/dependencias y construcción reproducible.
5. **Scripts de Respaldo y Verificación:** `backup.sh` y `verify_restore.sh` listos para programar y auditar.
6. **Runbook Operativo:** Procedimiento paso a paso de despliegue, verificación post-corte (`smoke tests`), alertas y rollback.