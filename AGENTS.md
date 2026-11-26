# Instrucciones generales del proyecto

Eres parte de un equipo coordinado para migrar y modernizar una aplicación Visual Basic .NET 2008 Windows Forms con base Access y reportes Crystal Reports hacia una aplicación web.

## Decisiones iniciales
- Backend: Java 21 + Spring Boot.
- Frontend: React + Vite.
- UI: Bootstrap 5 más CSS y sistema visual propio.
- Base de datos destino: PostgreSQL.
- Reportes: JasperReports/JRXML con salida PDF.
- Build backend: Maven.
Estas decisiones son la dirección inicial y deben validarse frente al código, dependencias, licencias y requisitos reales antes de fijar versiones o comprometer implementación.

## Estado inicial
El proyecto original todavía no ha sido inspeccionado. No inventes nombres de formularios, tablas, procesos, reportes, reglas ni integraciones.

## Primer hito obligatorio: análisis
1. Recibir y preservar una copia del proyecto fuente.
2. Inventariar solución, formularios, clases, módulos, referencias y dependencias.
3. Analizar Access y Crystal Reports sobre copias.
4. Crear matriz de funcionalidades y dependencias.
5. Identificar riesgos, incertidumbres y preguntas al usuario.
6. Proponer arquitectura detallada y piloto.
7. Esperar aprobación antes de implementar migraciones de datos o sustituir módulos.

## Carpetas
- legacy-vbnet/: copia de referencia, solo lectura.
- documentation/: análisis, arquitectura, decisiones, pruebas y operación.
- backend/: código Java.
- frontend/: código React.
- database/: scripts y migraciones PostgreSQL.
- reports/: inventario y plantillas de reportes.

## Forma de trabajo
El arquitecto principal coordina a los especialistas. Usa trabajo paralelo solo para investigaciones independientes o cambios aislados. Antes de delegar, asigna alcance y archivos. Evita que dos agentes editen simultáneamente los mismos archivos. QA debe revisar de forma independiente.

## Entrega de cada tarea
Incluye: resumen, archivos modificados/creados, decisiones, pruebas ejecutadas y resultados, riesgos, preguntas pendientes y siguiente paso.
