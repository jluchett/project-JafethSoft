---
name: migration-validation
description: Gestiona la matriz de trazabilidad (RTM), define criterios de aceptación observables y verifica la equivalencia funcional, de datos y de reportes entre una aplicación heredada en VB.NET y el sistema modernizado. Usar cuando el usuario pida auditar el avance de una migración, mapear formularios o eventos legacy a casos de uso nuevos, diseñar pruebas de paridad o validar que la lógica de negocio haya sido migrada por completo.
---

# Validación de Migración y Equivalencia Funcional (VB.NET → Sistema Moderno)

## Alcance
* **Incluye:** Descomposición de formularios, eventos y procesos de VB.NET; mapeo 1:1 o N:1 hacia casos de uso modernos; especificación de contratos de entrada/salida, efectos en base de datos y reportes; diseño de pruebas de paridad con conjuntos de datos equivalentes; gestión de desviaciones y gobierno de estados de trazabilidad.
* **Excluye:** Dar por aprobada una funcionalidad basándose únicamente en prototipos visuales o pantallas estáticas sin lógica de negocio, persistencia ni validaciones conectadas.

## Reglas Críticas (Invariantes)
1. **Prohibido validar "cascarones" visuales (Anti-UI-Only):** Nunca marcar una funcionalidad como `implementado`, `probado` o `aprobado` si solo existe la pantalla o el endpoint sin su lógica de negocio, reglas de validación, efectos en base de datos y generación de reportes equivalentes.
2. **Evidencia verificable en cada transición de estado:** Ningún ítem puede avanzar de estado sin adjuntar evidencia objetiva en la matriz (especificación funcional, referencia a commit/PR, ejecución de prueba automatizada o acta de comparación).
3. **Paridad integral (UI + Datos + Reportes):** La equivalencia funcional no se limita a lo que muestra la interfaz; exige verificar el estado resultante exacto de las tablas en base de datos, cálculos/redondeos y archivos exportados (PDF/impresión).
4. **Bloqueo por diferencias no justificadas:** Toda discrepancia detectada entre VB.NET y el nuevo sistema debe clasificarse como **Justificada** (aprobada explícitamente como mejora o corrección de bug histórico) o **No Justificada** (regresión bloqueante que impide pasar a `aprobado`).
5. **Trazabilidad de código muerto:** Si un formulario, botón o rutina de VB.NET se descarta por ser obsoleto o inalcanzable, debe registrarse explícitamente como *Descartado / Fuera de alcance* con aprobación funcional, nunca omitirse en silencio.

## Procedimiento de Ejecución

### Fase 1: Inventario y Mapeo de Artefactos VB.NET
Descomponer la aplicación heredada más allá de la capa visual e identificar cada unidad ejecutable:
* **Eventos de interfaz y ciclo de vida:** `Form_Load`, `Click`, `Validating`, `LostFocus`, `SelectedIndexChanged`, atajos de teclado y temporizadores (`Timer`).
* **Lógica compartida y procesos:** Módulos estándar (`.bas`), clases (`.cls`), procesos batch, tareas programadas y llamadas a procedimientos almacenados o reportes.
* **Asociación funcional:** Vincular cada formulario, evento o proceso original con su **Caso de Uso**, endpoint REST o vista equivalente en la nueva arquitectura.

### Fase 2: Especificación de Contratos y Efectos Colaterales
Para cada elemento mapeado, documentar su comportamiento completo antes de validar la implementación:
* **Entradas y precondiciones:** Parámetros, controles de usuario, filtros obligatorios/opcionales, permisos o roles requeridos y estado previo esperado.
* **Validaciones de negocio:** Reglas de formato, rangos numéricos, unicidad, integridad referencial y mensajes de advertencia o bloqueo.
* **Salidas y efectos colaterales:** Respuestas en pantalla, mutaciones exactas en base de datos (`INSERT`, `UPDATE`, `DELETE`, bitácoras de auditoría) y artefactos generados (PDF, reportes impresos, exportaciones).

### Fase 3: Definición de Criterios de Aceptación Observables
Redactar criterios deterministas y verificables (formato *Dado / Cuando / Entonces*) cubriendo:
* **Flujo nominal (*Happy Path*):** Ejecución estándar con datos válidos.
* **Casos borde y precisión:** Valores límite, campos nulos o vacíos, fechas extremas y reglas de redondeo financiero (vigilando diferencias como el redondeo bancario *Round-to-Even* de `Math.Round` en VB.NET frente a `HALF_UP` en Java/SQL).
* **Flujos de error:** Comportamiento esperado ante datos inválidos, registros inexistentes o fallos de concurrencia.

### Fase 4: Pruebas de Paridad (*Golden Dataset Comparison*)
Ejecutar pruebas comparativas utilizando conjuntos de datos equivalentes en ambos sistemas:
1. **Preparación de escenario:** Partir de una misma instantánea de datos iniciales en el entorno VB.NET original y en el nuevo sistema.
2. **Ejecución paralela:** Aplicar exactamente las mismas entradas y secuencias de operación en ambas aplicaciones.
3. **Cotejo multidimensional:**
   * Comparar valores mostrados en pantalla o devueltos por la API.
   * Auditar diferencias fila por fila y columna por columna en las tablas afectadas de la base de datos.
   * Contrastar totales, agrupaciones y paginación en reportes PDF generados.

### Fase 5: Registro y Clasificación de Diferencias
Documentar toda desviación observada en una bitácora de hallazgos:
* **Diferencias Justificadas:** Cambios deliberados y validados con el responsable funcional (ej. corrección de un cálculo erróneo en VB.NET, mejora de usabilidad, endurecimiento de seguridad o normalización de formato). Requiere referencia a la decisión aprobada.
* **Diferencias No Justificadas:** Omisiones de reglas, cálculos divergentes, validaciones faltantes o efectos secundarios distintos en BD. Mantienen el ítem bloqueado en estado `implementado` o devuelto a corrección.

### Fase 6: Gobierno del Ciclo de Estados de Trazabilidad
Controlar el avance estricto de cada requisito a través de los 5 estados oficiales:

| Estado | Significado Operativo | Evidencia Mínima Exigida para Alcanzar el Estado |
| :--- | :--- | :--- |
| **`pendiente`** | Identificado en el inventario VB.NET, aún sin análisis detallado. | ID asignado y referencia al formulario/evento/rutina original. |
| **`analizado`** | Lógica, entradas, salidas, efectos en BD y criterios de aceptación documentados. | Ficha funcional completa + casos de prueba definidos y sin ambigüedades abiertas. |
| **`implementado`** | Código backend, persistencia, validaciones y UI/reporte completos (no solo pantalla). | Referencia a commit/PR + confirmación de lógica completa conectada. |
| **`probado`** | Ejecutadas las pruebas de paridad con datos equivalentes y sin diferencias injustificadas. | Log/reporte de ejecución de pruebas + evidencia de cotejo de BD/PDF. |
| **`aprobado`** | Validado formalmente por el responsable funcional/arquitecto para pase a producción. | Acta o registro de aceptación (*sign-off*) + bitácora de diferencias cerrada. |

## Matriz Mínima de Trazabilidad (RTM)
Mantener actualizada esta estructura tabular como fuente única de verdad del avance de migración:

| ID | Módulo | Funcionalidad original | Implementación nueva | Prueba | Estado | Evidencia |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `MIG-001` | *Ej. Facturación* | *Ej. `frmFactura.btnGuardar_Click` (valida stock, inserta cabecera/detalle y genera PDF)* | *Ej. `POST /api/v1/facturas` + `CrearFacturaUseCase` + `factura.jrxml`* | *Ej. `CrearFacturaParityTest` (TC-01 a TC-05)* | `probado` | *Ej. PR #42, diff BD OK, `evidencia_MIG001.pdf`* |

## Entregables que Debe Generar el Agente
1. **Matriz de Trazabilidad Actualizada (RTM):** Tabla completa con las 7 columnas obligatorias (`ID`, `Módulo`, `Funcionalidad original`, `Implementación nueva`, `Prueba`, `Estado`, `Evidencia`) y resumen porcentual por estado.
2. **Fichas de Equivalencia Funcional:** Especificación detallada por caso de uso con eventos VB.NET mapeados, entradas, salidas, validaciones, efectos en BD y criterios de aceptación observables.
3. **Suite de Escenarios de Paridad:** Casos de prueba con datos de entrada equivalentes y resultados esperados para contrastar ambos sistemas.
4. **Bitácora de Diferencias y Dictamen de Aprobación:** Registro separado de diferencias justificadas vs. no justificadas, señalando explícitamente qué ítems cumplen condiciones de corte y cuáles permanecen bloqueados.