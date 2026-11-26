---
name: migration-validation
description: Mantiene trazabilidad y verifica equivalencia funcional entre VB.NET original y la nueva aplicación.
---

# Migration Validation

# Procedimiento
1. Relacionar cada formulario/evento/proceso original con un caso de uso nuevo.
2. Registrar entradas, salidas, validaciones, efectos en BD y reportes.
3. Definir criterios de aceptación observables.
4. Comparar resultados con datos de prueba equivalentes.
5. Registrar diferencias justificadas y no justificadas.
6. Mantener estado: pendiente, analizado, implementado, probado, aprobado.

# Matriz mínima
ID | Módulo | Funcionalidad original | Implementación nueva | Prueba | Estado | Evidencia

No marcar como migrado algo que solo tenga una pantalla sin la lógica equivalente.
