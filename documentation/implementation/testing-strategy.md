# Estrategia de Pruebas y Seguridad — Ola 1 (Piloto)

**Responsable de ejecución independiente:** `qa-security`  
**Coordinación:** `migration-architect`  
**Fecha:** 2026-11-27  
**Estado:** **LÍNEA BASE PLANIFICADA (PRE-IMPLEMENTACIÓN)**

---

## 1. Principios de Aseguramiento de Calidad

1. **Independencia de verificación:** `qa-security` diseña escenarios adversos, revisa suites de los agentes implementadores y ejecuta validaciones independientes antes de cerrar cada etapa.
2. **Prohibido validar cascarones visuales (*Anti-UI-Only*):** Ninguna historia de usuario se marca `probado` si no se valida integralmente su flujo UI + API + persistencia PostgreSQL + PDF (cuando aplique).
3. **PostgreSQL real para persistencia y concurrencia:** Las pruebas de migraciones Flyway, restricciones `CHECK`/`UNIQUE`/`FK`, bloqueos `SELECT ... FOR UPDATE` y zona horaria `America/Bogota` se ejecutan exclusivamente contra PostgreSQL 16 (nunca sustituidas por H2 en memoria).
4. **Evidencia reproducible:** Toda prueba debe dejar comando ejecutado, resultado exacto y cobertura de escenarios positivos, negativos, límite y de seguridad.

---

## 2. Pirámide de Pruebas de la Ola 1

| Nivel | Alcance | Herramientas previstas (a fijar versión en Gate `E0`) | Responsable |
|---|---|---|---|
| **1. Pruebas Unitarias** | `MoneyFormatter`, `NumberToWordsService`, validadores de dominio, lógica de bloqueo por fuerza bruta, formateadores y helpers TypeScript. | JUnit 5 + Mockito / AssertJ (`backend`), Vitest (`frontend`). | `backend-java` / `frontend-uiux` (revisado por `qa-security`) |
| **2. Pruebas de Arquitectura** | Fronteras del monolito modular (`shared` sin dependencias salientes, controladores sin acceso directo a repositorios, entidades JPA no expuestas en DTOs). | ArchUnit (`backend`). | `backend-java` + `migration-architect` |
| **3. Pruebas de Integración BD y Concurrencia** | Migraciones Flyway desde cero, restricciones `PK`/`FK`/`UNIQUE`/`CHECK`, `ConsecutiveService` multi-hilo (`SELECT FOR UPDATE`), rollback sin huecos, filtros de fecha en `America/Bogota`. | Spring Boot Test + PostgreSQL 16 (Testcontainers o BD dedicada `jafethsoft_test` según `E0.4`). | `backend-java` + `database-specialist` + `qa-security` |
| **4. Pruebas de API y Seguridad** | Matriz RBAC (`ADMIN`, `ACCOUNTANT`, `SELLER`, anónimo), inmutabilidad (rechazo de `PUT`/`PATCH`/`DELETE`), fuerza bruta, no enumeración, `ProblemDetail` RFC 7807/9457, headers HTTP, CSRF/CORS. | Spring MockMvc / WebTestClient / RestAssured + revisión OWASP ASVS. | `qa-security` |
| **5. Pruebas de Reportes PDF** | Compilación JRXML, generación de PDF para egreso `ACTIVO` y `ANULADO`, verificación de texto extraído (redondeo COP sin decimales, `DOCUMENTO ANULADO`, marca `ANULADO`, bloque auditoría), fuentes embebidas y ausencia de errores de render. | JasperReports + PDFBox (extracción de texto/metadatos en test) + inspección visual humana (`PD-03`). | `reports-specialist` + `qa-security` |
| **6. Pruebas de Componentes UI y E2E** | Render condicional por rol, validación `< $1.000`, aviso cambio de consecutivo provisional vs definitivo, modal de anulación obligatorio, banner `DOCUMENTO ANULADO`, accesibilidad teclado/ARIA, flujo E2E completo. | Vitest + React Testing Library + pruebas E2E integradas (Playwright si se aprueba en `E0`). | `frontend-uiux` + `qa-security` |

---

## 3. Catálogo de Casos de Prueba Críticos (Ola 1)

### 3.1 Plataforma Base y `shared` (`TS-SHR`)
- **TS-SHR-01 (Precisión y redondeo visual):** Almacenar `1500.50` y `1500.49` en `NUMERIC(14,2)` / `BigDecimal`; verificar que BD conserva `.50` y `.49` intactos y que la presentación UI/PDF muestra `$ 1.501` y `$ 1.500` (`HALF_UP`).
- **TS-SHR-02 (Números a letras):** Probar `1000`, `1001`, `100000`, `200000`, `300000`, `600000`, `1000000`, `1011000`, `21500000`, `100000000` verificando ortografía española exacta (sin `DOCIENTOS`, `TRECIENTOS`, `SIECIENTOS`, `VENTI`, `TRENTA`, `ONCEMIL`, `CIEN UNO`).
- **TS-SHR-03 (Concurrencia consecutivos):** Lanzar >= 20 solicitudes concurrentes de creación de egreso; verificar 20 consecutivos estrictamente secuenciales, 0 duplicados y 0 excepciones no controladas.
- **TS-SHR-04 (Rollback sin huecos):** Inducir falla dentro de la transacción de guardado tras incrementar `control_consecutivos`; verificar que `ultimo_numero` no avanza.
- **TS-SHR-05 (Zona horaria):** Crear egresos cerca de medianoche (`23:30 America/Bogota`, equivalente a día siguiente en UTC) y filtrar por fecha de Colombia; confirmar coincidencia exacta sin desplazamiento de día.
- **TS-SHR-06 (Contrato de errores):** Verificar que errores `400`, `401`, `403`, `404`, `409`, `500` retornan `application/problem+json` sin stack traces ni sentencias SQL.

### 3.2 Autenticación, Sesión y RBAC (`TS-AUTH`)
- **TS-AUTH-01:** Login exitoso para `01 Administrador`, `02 Contador`, `03 Vendedor`; `/api/v1/auth/me` devuelve identidad y rol exacto (sin hash de contraseña).
- **TS-AUTH-02 (No enumeración):** Login con usuario inexistente y login con usuario válido + clave incorrecta devuelven idéntico código HTTP (`401`) y mensaje genérico.
- **TS-AUTH-03 (Fuerza bruta y rate limit IP):** Superar `5` intentos fallidos consecutivos activa bloqueo temporal por cuenta (`15 min`) manteniendo respuesta uniforme `401` sin enumeración (sin `423`); superar `20 req / 15 min` por IP activa `429 Too Many Requests` + `Retry-After` y registra evento de seguridad (`ACCOUNT_LOCKED` / `RATE_LIMIT_EXCEEDED`).
- **TS-AUTH-04 (Logout):** Tras `POST /api/v1/auth/logout`, llamadas subsecuentes a `/me` o `/egresos` con la sesión previa retornan `401`.
- **TS-AUTH-05 (Secretos):** Verificar que no existen contraseñas en texto plano ni en Git, ni en logs, ni en respuestas API, y que el hash cumple `BCrypt` (cost >= 12) o `Argon2id`.

### 3.3 Caja Menor / Egresos (`TS-TRS`)
- **TS-TRS-01 (Matriz RBAC completa):**

| Endpoint | Anónimo | `02 Contador` | `03 Vendedor` | `01 Administrador` |
|---|:---:|:---:|:---:|:---:|
| `GET /api/v1/egresos` | `401` | `200` | `200` | `200` |
| `GET /api/v1/egresos/siguiente-numero-provisional` | `401` | `200` | `200` | `200` |
| `GET /api/v1/egresos/{numero}` | `401` | `200` | `200` | `200` |
| `GET /api/v1/egresos/{numero}/pdf` | `401` | `200` | `200` | `200` |
| `POST /api/v1/egresos` | `401` | **`403`** | `201` | `201` |
| `POST /api/v1/egresos/{numero}/anular` | `401` | **`403`** | **`403`** | `200` |
| `PUT` / `PATCH` / `DELETE /api/v1/egresos/{numero}` | `401`/`405` | **`405`/`404`** | **`405`/`404`** | **`405`/`404`** |

- **TS-TRS-02 (Monto mínimo `$1.000`):** Intentar registrar egresos de `0`, `-500`, `999`, `999.99` → rechazados en UI, backend (`400`) y BD (`CHECK`). Registrar `1000.00` → `201 Created`.
- **TS-TRS-03 (Provisional vs Definitivo):** Usuario A y Usuario B consultan provisional (ambos ven `N`). Usuario A guarda (`N`); Usuario B guarda y recibe `N+1` con aviso claro en UI.
- **TS-TRS-04 (Inmutabilidad y Anulación):** Verificar que tras anular un egreso: (a) se conservan `numero`, `nombre`, `valor`, `concepto`, `fecha`, `letras`, `created_by`, `created_at` sin alteración; (b) `estado = 'ANULADO'`; (c) se registran `anulado_por`, `anulado_en` (`America/Bogota`) y `motivo_anulacion`; (d) un segundo intento de anulación devuelve `409 Conflict`; (e) motivo vacío o solo espacios devuelve `400 Bad Request`.

### 3.4 Reportes PDF (`TS-RPT`)
- **TS-RPT-01 (Egreso ACTIVO):** Generar PDF; verificar `Content-Type: application/pdf`, texto extraíble completo, monto sin decimales (`HALF_UP`), fecha `America/Bogota`, datos del emisor parametrizados y **ausencia** de `DOCUMENTO ANULADO`.
- **TS-RPT-02 (Egreso ANULADO):** Generar PDF de un egreso anulado; verificar presencia de aviso superior **`DOCUMENTO ANULADO`**, marca de agua **`ANULADO`**, y datos de auditoría (**usuario, fecha, hora y motivo**).
- **TS-RPT-03 (Textos largos y acentos):** Probar beneficiario, concepto y valor en letras extensos con tildes y `ñ`; verificar ausencia de truncamiento crítico y correcta codificación UTF-8 / fuentes embebidas.
- **TS-RPT-04 (Egreso inexistente):** Solicitar PDF de número inexistente devuelve `404 ProblemDetail`.

### 3.5 Seguridad Web (OWASP Top 10 / ASVS) (`TS-SEC`)
- **TS-SEC-01 (Inyección SQL):** Probar payloads SQLi en filtros de listado (`nombre`, `numero`) y login → neutralizados por consultas parametrizadas.
- **TS-SEC-02 (XSS):** Registrar beneficiario/concepto/motivo con `<script>` o HTML → escapado seguro en React y tratado como texto literal en JRXML/PDF.
- **TS-SEC-03 (Control de acceso roto):** Intentar llamadas directas por HTTP con sesión de `Contador` a `POST /api/v1/egresos` y con sesión de `Vendedor` a `POST /api/v1/egresos/{n}/anular` → `403 Forbidden`.
- **TS-SEC-04 (CSRF / CORS / Headers):** Validar rechazo de orígenes no autorizados, protección CSRF acorde al transporte de sesión y headers (`X-Content-Type-Options: nosniff`, `X-Frame-Options` / `frame-ancestors`, `Cache-Control: no-store` en datos sensibles y PDFs).

---

## 4. Criterios de Salida de Calidad (Definition of Done de Ola 1)

1. 100% de pruebas unitarias, arquitectura, integración BD, concurrencia, seguridad API, PDF y UI en verde.
2. 0 defectos críticos o altos abiertos en `documentation/qa/security-findings.md` y `documentation/qa/regression-matrix.md`.
3. `legacy-vbnet/` y `legacy-vbnet/jafeth.mdb` verificados sin modificaciones (SHA-256 intacto).
4. Documentación de todos los módulos y dictamen `documentation/qa/release-readiness.md` completos.
