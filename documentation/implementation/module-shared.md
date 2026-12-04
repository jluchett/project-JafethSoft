# Documentación Técnica del Módulo `com.jafethsoft.shared`

**Responsable:** Especialista Backend Java (`backend-java`)  
**Fecha:** 2026-12-03 *(actualizado el `2026-12-04` tras ajustes transversales de `E3.2` `3c7ac2c` en `shared.web`, `shared.config` y `ModularArchitectureTest`)*
**Rama:** `feat/wave1-e2-backend-shared` (`E2.1`–`E2.4`, integrado en `main` `785118f`) + extensión transversal `E3.2` (`3c7ac2c`)
**Referencias vinculantes:**
- [decisions.md](../architecture/decisions.md) (`ADR-001`, `ADR-007`, `ADR-008`, `ADR-011`)
- [postgresql-target-model.md](../architecture/postgresql-target-model.md) (§3.1 `control_consecutivos`)
- [legacy-vs-target-rules-matrix.md](../analysis/legacy-vs-target-rules-matrix.md) (`CMP-04`, `CMP-11`, `CMP-18`)
- [wave1-openapi-contract.md](wave1-openapi-contract.md) (§4.1, §4.2)
- [test-plan.md](../qa/test-plan.md) (`TC-CON-01..03`, `TC-MON-01`, `TC-MON-03`, `TC-NTW-01..04`)
- [security-findings.md](../qa/security-findings.md) (`SEC-E2-01`, `SEC-E2-02`)

---

## 1. Propósito y Fronteras Arquitectónicas (`ADR-001`)

El módulo `com.jafethsoft.shared` agrupa los bloques transversales reutilizables del monolito modular JafethSoft Web:

| Subpaquete | Responsabilidad | Restricción de Dependencia |
|---|---|---|
| `shared.domain` | Modelos puros de dominio (`TipoDocumento`, `ConsecutivoEstado`, `ConsecutivoProvisional`, `ConsecutivoAsignado`), puertos (`ConsecutiveControlPort`) y jerarquía de excepciones (`DomainException`, `ValidationDomainException`, `ResourceNotFoundException`, `BusinessConflictException`). | Cero dependencias de Spring Web, JDBC, JPA o módulos funcionales. |
| `shared.application` | Servicios transversales y reglas de negocio compartidas (`ConsecutiveService`, `MoneyFormatter`, `NumberToWordsService`). | Depende únicamente de `shared.domain` y abstracciones Spring (`@Service`, `@Component`, `@Transactional`, `Clock`). Nunca importa `shared.infrastructure` ni `shared.web`. |
| `shared.infrastructure.persistence` | Adaptadores de persistencia JDBC parametrizados (`JdbcConsecutiveControlRepository`). | Implementa puertos de `shared.domain` usando `JdbcClient` con bind parameters (0 concatenación SQL). |
| `shared.infrastructure.flyway` | Guarda *fail-fast* de seguridad para `flyway.clean()` en pruebas (`SafeTestFlywayCleanGuard`, `TestFlywayMigrationConfig`). | Restringida estrictamente al perfil `test` y a `current_database() = 'jafethsoft_test'`. |
| `shared.web` | Trazabilidad HTTP (`CorrelationIdFilter`), construcción centralizada RFC 9457 (`ProblemDetailFactory`, `ProblemErrorItem`) y manejo global de errores (`GlobalExceptionHandler`, relanzando `AuthenticationException` y `AccessDeniedException` para `TC-SEC-07` sin acoplarse a `auth`). | No accede a `infrastructure`, no depende de `auth` y nunca expone stack traces ni SQL. |
| `shared.config` | Reloj centralizado `America/Bogota` (`TimeConfig`) y metadatos/esquemas OpenAPI 3 (`OpenApiConfig`: `cookieAuth` `JSESSIONID` y `csrfToken` `X-XSRF-TOKEN`). | Configuración transversal sin lógica de negocio ni dependencias de módulos funcionales. |

### Reglas ArchUnit que Protegen el Módulo (`ModularArchitectureTest` — `TC-NTW-04`, `6/6` activas)
1. `sharedShouldNotDependOnFeatureModules`: `com.jafethsoft.shared..` tiene prohibido depender de `auth`, `treasury` o `reporting`.
2. `domainLayerShouldNotDependOnSpringOrJpa`: ningún paquete `..domain..` puede depender de `org.springframework..` ni `jakarta.persistence..` (añadida en `E3.2`, `DEC-IMPL-15`).
3. `webLayerShouldNotDependOnInfrastructureLayer`: ningún paquete `..web..` puede depender de `..infrastructure..`.
4. `restControllersShouldNotExposeJpaEntities`: ningún método público de `@RestController` puede recibir ni devolver tipos `@Entity`.
5. `noFieldInjectionWithAutowired`: inyección estrictamente por constructor; prohibido `@Autowired` en campos.
6. `noCyclesBetweenSiblingPackages`: los módulos hermanos de `com.jafethsoft.(*)..` deben permanecer libres de ciclos.

---

## 2. Diseño y Contratos de los Servicios Transversales (`E2.2`)

### 2.1 `ConsecutiveService` (`ADR-007`, `CMP-04`, `postgresql-target-model.md` §3.1)

Reemplaza el antipatrón legado `MAX(VAL(numero)) + 1` por control atómico respaldado en PostgreSQL 16 (`control_consecutivos`).

- **Modelo de dominio (`com.jafethsoft.shared.domain`):**
  - `TipoDocumento`: catálogo cerrado idéntico al `CHECK` de `V1`: `CAJA_MENOR`, `FACTURA`, `CLIENTE`, `INGRESO`.
  - `ConsecutivoEstado(TipoDocumento tipoDocumento, long ultimoNumero, String prefijo)`.
  - `ConsecutivoProvisional(TipoDocumento tipoDocumento, long numeroProvisional, String prefijo, String numeroFormateado)` con fábrica `of(...)` y formateador `prefijo != null ? prefijo + numero : String.valueOf(numero)` (ej. `INGRESO` → `"EDA1"`, `CAJA_MENOR` → `"1"`).
  - `ConsecutivoAsignado(TipoDocumento tipoDocumento, long numero, String prefijo, String numeroFormateado)`.
  - `ConsecutiveControlPort`: puerto puro con `findByTipoDocumento(TipoDocumento)` y `lockAndIncrement(TipoDocumento, OffsetDateTime)`.
- **Adaptador JDBC (`JdbcConsecutiveControlRepository`):**
  - **100 % consultas parametrizadas** vía `JdbcClient` (cero concatenación SQL).
  - `findByTipoDocumento`: `SELECT ultimo_numero, prefijo FROM control_consecutivos WHERE tipo_documento = :tipoDocumento` (sin `FOR UPDATE`).
  - `lockAndIncrement`:
    1. Ejecuta `SET LOCAL lock_timeout = '5s'` para proteger contra bloqueos colgados.
    2. Ejecuta `SELECT ultimo_numero, prefijo FROM control_consecutivos WHERE tipo_documento = :tipoDocumento FOR UPDATE`.
    3. Calcula `Math.addExact(ultimoNumero, 1L)` previniendo *overflow* silencioso.
    4. Ejecuta `UPDATE control_consecutivos SET ultimo_numero = :nuevoNumero, updated_at = :updatedAt WHERE tipo_documento = :tipoDocumento`.
- **Servicio de aplicación (`ConsecutiveService`):**
  - `consultarSiguienteProvisional(TipoDocumento)`: anotado con `@Transactional(readOnly = true)`. Valida `tipoDocumento != null` (`ValidationDomainException`), consulta sin bloqueo y retorna `ultimoNumero + 1`; si no existe fila lanza `ResourceNotFoundException`.
  - `obtenerSiguienteDefinitivo(TipoDocumento)`: anotado con **`@Transactional(propagation = Propagation.MANDATORY)`** para exigir que la asignación ocurra siempre dentro de la transacción ACID del caso de uso llamador (`treasury`, `billing`, etc.). Usa `OffsetDateTime.now(clock)` (`America/Bogota`, `-05:00`). Si la transacción llamadora hace `rollback`, PostgreSQL revierte el incremento y libera el bloqueo sin producir huecos fantasma.

### 2.2 `MoneyFormatter` (`ADR-008`, `CMP-11`, `TC-MON-01`)

Componente `@Component` **stateless y 100 % thread-safe** (sin instancias compartidas mutables de `DecimalFormat`; construye `DecimalFormatSymbols.getInstance(Locale.ROOT)` con separador de miles `'.'` y decimal `','` por invocación, garantizando dígitos ASCII `'0'..'9'` e independencia total del `Locale` del sistema operativo o JVM, incluso bajo sistemas numéricos no latinos como `ar-EG-u-nu-arab` — remediación `QA-E2-03`).

- **Constantes públicas:** `STORAGE_SCALE = 2`, `VISUAL_SCALE = 0`, `ROUNDING_MODE = RoundingMode.HALF_UP`, `COP_PREFIX = "$ "`.
- **Contrato público:**
  - `redondearVisual(BigDecimal)` → `long` redondeado con `HALF_UP` (descarta explícitamente `HALF_EVEN`: `1500.49 -> 1500`, `1500.50 -> 1501`, `1002.50 -> 1003`, `1501.50 -> 1502`, `1234.49 -> 1234`, `1234.50 -> 1235`).
  - `redondearVisualBigDecimal(BigDecimal)` → `BigDecimal` en escala `0` (`HALF_UP`).
  - `normalizarAlmacenamiento(BigDecimal)` → `BigDecimal` en escala `2` (`HALF_UP`), sin mutar la instancia recibida.
  - `formatearNumeroSinDecimales(BigDecimal)` → ej. `"1.501"`, `"45.000"`, `"-1.501"`, `"0"` (evita `"-0"` para `-0.49`).
  - `formatearCopSinDecimales(BigDecimal)` → ej. `"$ 1.501"`, `"$ 1.500"`, `"$ 45.000"`, `"-$ 1.501"`.
- **Validación:** rechaza `null` con `ValidationDomainException("valor", ...)`.

### 2.3 `NumberToWordsService` (`CMP-18`, `ADR-008`, `TC-NTW-01..03`)

Servicio `@Service` que inyecta `MoneyFormatter` por constructor para garantizar coherencia exacta entre el valor visual redondeado (`HALF_UP`) y la expresión en letras en pantalla y PDF.

- **Constantes públicas:** `DEFAULT_CURRENCY_SUFFIX = "PESOS M/L"`, `MAX_SUPPORTED_AMOUNT = 999_999_999_999L` (cubre el rango completo de `NUMERIC(14,2)` sin *overflow* de enteros 32-bit).
- **Contrato público:**
  - `convertir(BigDecimal valor)` → usa sufijo por defecto `"PESOS M/L"`.
  - `convertir(BigDecimal valor, String sufijoMoneda)` → soporta sufijo configurable (preparado para `PD-05`), rechazando `null`/vacío con `ValidationDomainException("sufijoMoneda", ...)`.
  - `convertirNumeroPuro(long numero)` → expresión cardinal pura en español en MAYÚSCULAS con tildes RAE (UTF-8) sin sufijo monetario (`1 -> "UNO"`, `21 -> "VEINTIUNO"`, `45_000 -> "CUARENTA Y CINCO MIL"`, `1_000_000 -> "UN MILLÓN"`).
- **Reglas ortográficas RAE aplicadas:**
  - Apócope antes de sustantivo masculino (`PESO`/`PESOS`, `MIL`, `MILLÓN`/`MILLONES`): `1 -> "UN PESO M/L"`, `21 -> "VEINTIÚN PESOS M/L"`, `101 -> "CIENTO UN PESOS M/L"`, `21_000 -> "VEINTIÚN MIL PESOS M/L"`, `1_000_000 -> "UN MILLÓN DE PESOS M/L"`.
  - Tildes oficiales RAE en MAYÚSCULAS UTF-8: `DIECISÉIS`, `VEINTIÚN`, `VEINTIDÓS`, `VEINTITRÉS`, `VEINTISÉIS`, `MILLÓN`.
  - Preposición `"DE"` en múltiplos exactos de millón (`numero > 0 && numero % 1_000_000 == 0`) con el sufijo por defecto `"PESOS M/L"`: `"UN MILLÓN DE PESOS M/L"`, `"DOS MILLONES DE PESOS M/L"`, `"CIEN MILLONES DE PESOS M/L"`, `"MIL MILLONES DE PESOS M/L"`, `"DOS MIL MILLONES DE PESOS M/L"`.
  - Garantía de cero espacios dobles y cero espacios al inicio o al final.
  - Rechazo de `null`, negativos (`< 0`, incluidos `-0.01`) y valores que superen `999_999_999_999` (tras redondeo `HALF_UP`) con `ValidationDomainException("valor", ...)`.

---

## 3. Equivalencias y Correcciones frente al Sistema Legado VB.NET 2008

| Área | Comportamiento Legado (VB.NET 2008 / Access) | Implementación Nueva (`com.jafethsoft.shared`) | Mejora / Corrección |
|---|---|---|---|
| **Consecutivos (`CMP-04`)** | `MAX(VAL(numero)) + 1` sin transacción ni bloqueo (`frm_cajamenor:12`, `frm_facturacion:1138`); truncamiento en `EDA100` (`frm_ingresos`) y tope `Text(4)` en clientes. | `ConsecutiveService` + `JdbcConsecutiveControlRepository` sobre `control_consecutivos` (`BIGINT`) con lectura provisional sin bloqueo y asignación definitiva `SELECT ... FOR UPDATE` + `SET LOCAL lock_timeout = '5s'` + `Propagation.MANDATORY`. | Cero colisiones concurrentes, cero huecos en `rollback`, soporte `BIGINT` y prefijos limpios sin truncamiento. |
| **Moneda y redondeo (`CMP-11`)** | Montos manipulados como `Long (32-bit)` o `String` con formato dependiente del locale de Windows (`FormatCurrency`, `DateValue`). | `MoneyFormatter` sobre `BigDecimal` (`NUMERIC(14,2)` en BD), presentación sin decimales con `RoundingMode.HALF_UP` y separador fijo `'.'` independiente del SO/JVM. | Precisión contable exacta, inmutabilidad del dato almacenado y consistencia total entre UI, API y PDF. |
| **Valor a letras (`CMP-18`)** | Función `simbolos()` duplicada en `frm_facturacion` y `frm_cajamenor`; fallaba con `ArgumentException` si `< 1000`, no soportaba `>= 100.000.000` y producía errores (`DOCIENTOS`, `TRECIENTOS`, `SIECIENTOS`, `VENTI`, `TRENTA`, `ONCEMIL`, `CIEN UNO`, `UNMIL`). | `NumberToWordsService` único y compartido: ortografía RAE completa en UTF-8 (`DOSCIENTOS`, `TRESCIENTOS`, `SEISCIENTOS`, `VEINTIÚN`, `TREINTA`, `ONCE MIL`, `CIENTO UN`, `MIL`), soporte hasta `999.999.999.999`, redondeo `HALF_UP` compartido y sufijo configurable (`PD-05`). | Eliminación de duplicidad, corrección del 100 % de errores ortográficos y cobertura completa de `NUMERIC(14,2)`. |
| **Zona horaria (`ADR-008`)** | `Now` / `DateValue()` dependientes del equipo local + ajuste manual `AddHours(5)`. | `TimeConfig` inyectando `Clock` y `ZoneId` fijados en `America/Bogota` (`-05:00`) en todos los servicios (`ConsecutiveService`, `GlobalExceptionHandler`). | Trazabilidad temporal determinista y testeable mediante `Clock.fixed(...)`. |

---

## 4. Remediaciones de Seguridad, Calidad y Observabilidad Aplicadas en `E2.2` / `E2.3`

| ID Hallazgo | Artefacto Corregido | Remediación Implementada | Verificación Automatizada |
|---|---|---|---|
| **`SEC-E2-01`** | `SafeTestFlywayCleanGuard.java` | En `cleanAndMigrateTestDatabase(Flyway)`, además de validar `assertCleanAllowed(this.dataSource, environment)`, se inspecciona `flyway.getConfiguration().getDataSource()` y, si es no nulo y distinto al `DataSource` principal, se exige igualmente `assertCleanAllowed(flywayDataSource, environment)` antes de invocar `flyway.clean()`. | `FlywaySecurityConfigTest` verifica bloqueo con `IllegalStateException` y `never().clean()` cuando el `DataSource` configurado en `Flyway` apunta a `jafethsoft_dev`. |
| **`SEC-E2-02`** | `GlobalExceptionHandler.java` | En `handleGenericException`, `resolveCorrelationId(request)` se invoca una única vez; ese mismo `correlationId` se registra en el atributo de `request` (si estaba ausente), se imprime en `log.error(...)` y se pasa a una sobrecarga privada `buildProblem(..., String correlationId)`. | `GlobalExceptionHandlerTest` invoca directamente `handleGenericException` sin `CorrelationIdFilter` ni `MDC` y verifica con Logback `ListAppender` coincidencia exacta entre log `ERROR`, `request` y `ProblemDetail`. |
| **`QA-E2-03`** | `MoneyFormatter.java` | Se reemplazó `new DecimalFormatSymbols()` por `DecimalFormatSymbols.getInstance(Locale.ROOT)` manteniendo separadores `'.'` y `','`, garantizando dígitos ASCII `'0'..'9'` aun cuando el `Locale` por defecto de la JVM use dígitos no latinos. | `MoneyFormatterTest.shouldEmitAsciiDigitsEvenUnderNonLatinNumberingSystemLocale` fija temporalmente `ar-EG-u-nu-arab` y verifica salida exacta `"1.501"` / `"$ 1.501"` con dígitos ASCII. |

---

## 5. Cobertura de Casos de Prueba Trazables

| Caso de Prueba | Alcance | Suite Responsable | Etapa |
|---|---|---|---|
| `TC-MON-01` | `HALF_UP` (descartando `HALF_EVEN`), inmutabilidad de `BigDecimal(2)`, negativos, `0`, montos grandes, independencia de `Locale` (incl. `QA-E2-03` con `ar-EG-u-nu-arab`), `null`; e integración BD `NUMERIC(14,2)` intacta vs presentación y letras en `caja_menor`. | `MoneyFormatterTest` + `BogotaTimeAndPrecisionIT` | `E2.2` / `E2.3` |
| `TC-NTW-01` | Corrección del 100 % de defectos ortográficos de `simbolos()` legado. | `NumberToWordsServiceTest` | `E2.2` |
| `TC-NTW-02` | Millones, `>= 100.000.000`, miles de millones hasta `999.999.999.999` sin *overflow* 32-bit. | `NumberToWordsServiceTest` | `E2.2` |
| `TC-NTW-03` | Coherencia `HALF_UP` con decimales, `0`, `1`, negativos, `null`, *overflow* y sufijo configurable (`PD-05`). | `NumberToWordsServiceTest` | `E2.2` |
| `TC-NTW-04` | Fronteras del monolito modular, aislamiento de capas y prohibición de `@Autowired` en campos / `@Entity` en web. | `ModularArchitectureTest` | `E2.1` / `E2.2` |
| `TC-CON-01` | Consulta provisional sin bloqueo ni reserva, prefijos (`EDA1`, `1`), validaciones y `@Transactional(readOnly = true)` / `Propagation.MANDATORY` (unitario e integración real PostgreSQL). | `ConsecutiveServiceTest` + `ConsecutiveServiceIT` | `E2.2` / `E2.3` |
| `TC-CON-02` | Concurrencia real de `20` hilos simultáneos (`CountDownLatch` + `PROPAGATION_REQUIRES_NEW`) bajo `SELECT ... FOR UPDATE`: secuencia exacta y contigua `101..120`, 0 duplicados, 0 huecos, actualización de `updated_at` y bloqueo pesimista verificado entre transacciones A y B. | `ConsecutiveServiceIT` | `E2.3` |
| `TC-CON-03` | `rollback` inducido tras `obtenerSiguienteDefinitivo` sin huecos fantasma y validación real de `Propagation.MANDATORY` (`IllegalTransactionStateException` fuera de transacción). | `ConsecutiveServiceIT` | `E2.3` |
| `TC-MON-03` | `SHOW TIMEZONE = America/Bogota`, `Clock` en `America/Bogota` y consulta por rango semiabierto `[inicio, fin)` en borde de medianoche (`2026-11-27T23:30:00-05:00` vs `2026-11-28T04:30:00Z`) sin desplazamiento de día UTC. | `BogotaTimeAndPrecisionIT` | `E2.3` |
