---
name: access-postgresql
description: Analiza Microsoft Access y diseña una migración de datos segura y verificable a PostgreSQL.
---

# Access Postgresql

# Procedimiento
1. Trabajar sobre copia de MDB/ACCDB y registrar versión/estructura.
2. Inventariar tablas, campos, índices, PK/FK, relaciones, consultas, macros y adjuntos.
3. Perfilar datos: nulos, duplicados, longitudes, fechas, moneda, booleanos y caracteres.
4. Mapear tipos Access a PostgreSQL con justificación.
5. Revisar SQL específico de Access y reescribirlo para PostgreSQL.
6. Diseñar migración repetible, idempotente cuando sea posible y con logs.
7. Conciliar conteos, claves, sumas y muestras de registros.
8. Documentar rollback y ventana de corte.

# Reglas
- Nunca ejecutar migraciones destructivas sin aprobación.
- No usar FLOAT para valores monetarios; evaluar NUMERIC.
- Revisar semántica de fechas, zona horaria, precisión y valores por defecto.
- No suponer que relaciones declaradas en Access están completas o correctas.
