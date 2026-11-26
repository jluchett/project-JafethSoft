# Paquete inicial Antigravity — Migración VB.NET 2008 a Java Web

## Qué contiene
- 8 agentes personalizados: 1 arquitecto principal y 7 especialistas.
- 11 skills de proyecto.
- 4 reglas persistentes con frontmatter válido.
- AGENTS.md con contexto y primer hito.
- Carpetas iniciales para documentación, backend, frontend, base de datos, reportes y copia del legado.

## Instalación
1. Descomprime este paquete en una carpeta nueva, por ejemplo `C:\Proyectos\MigracionVBNetJava`.
2. Abre ESA carpeta como workspace/proyecto en Antigravity.
3. Revisa la sección Customizations/Installed y confirma que aparecen los agentes, skills y reglas.
4. No copies todavía código fuente real a `legacy-vbnet` sin mantener además una copia externa intacta.
5. Inicializa Git y realiza un commit inicial del paquete.
6. Añade el proyecto VB.NET y una copia de Access cuando estés listo; anonimiza datos sensibles.

## Primer prompt recomendado
Lee `AGENTS.md`, todas las reglas aplicables y la descripción de los agentes disponibles. No escribas código de migración todavía.

Actúa como arquitecto principal. Prepara el primer hito de análisis y delega en paralelo únicamente investigaciones independientes:
- Analista VB.NET: inventario de solución, formularios, clases, módulos, eventos y dependencias.
- Especialista de BD: inventario de Access, consultas, relaciones y riesgos de migración.
- Especialista de reportes: inventario de Crystal Reports, parámetros, fórmulas y subreportes.

Trabaja en modo solo lectura sobre el legado y copias. No ejecutes migraciones ni alteres datos. Integra los resultados en documentación, señala incertidumbres y presenta un plan de piloto para aprobación humana.

## Supervisión y seguridad
Este paquete configura `commandExecutionPolicy: sandbox` para los subagentes y limita el despliegue/operaciones destructivas mediante instrucciones. La política efectiva de permisos también depende de la configuración de seguridad de Antigravity y del sistema operativo: verifica los permisos globales y no concedas acceso productivo por defecto.

## Notas técnicas
- Las skills son paquetes de conocimiento, no plugins instalados ni dependencias de software.
- Las tecnologías indicadas son decisiones iniciales sujetas a validación.
- No se incluyen herramientas externas, MCP servers, credenciales ni conectores.
- El equipo no se activa automáticamente como un proceso permanente: el agente principal debe delegar tareas según el flujo y las capacidades de orquestación habilitadas en tu versión de Antigravity.
