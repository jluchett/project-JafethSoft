# Contrato API REST — Ola 1 (Piloto): Autenticación y Caja Menor

**Responsable:** Arquitecto Principal (`migration-architect`)  
**Fecha:** 2026-12-09 *(sincronizado al cerrar Gate `E4.4` — `DEC-IMPL-17`, `treasury` `E4.1`–`E4.4` verificada end-to-end y aprobada por QA `GO` §17 sobre commit `6023c93`; `E3` integrada en `main` `37fedb6`)*
**Estado:** **CONTRATO APROBADO (GATE `E0` + `auth` INTEGRADA EN `main` `37fedb6`; `treasury` `E4.1`–`E4.4` COMPLETADA Y APROBADA POR QA `GO` §17 EN `feat/wave1-e4-backend-treasury` [`322/322` OK], PENDIENTE COMMIT `E4.4` Y MERGE A `main`; `reporting` PENDIENTE DE `E5`)**
**Prefijo base:** `/api/v1`  
**Formato de datos:** `application/json` (UTF-8), fechas ISO-8601 con offset `America/Bogota` (ej. `2026-11-27T14:35:10-05:00`), PDFs en `application/pdf`, errores en `application/problem+json` (RFC 7807 / RFC 9457).

---

## 1. Convenciones Transversales del Contrato

1. **Separación estricta DTO vs Entidad:** Todos los payloads de entrada y salida se modelan con DTOs Java `record` y tipos TypeScript dedicados. Nunca se exponen entidades JPA ni hashes de contraseña.
2. **Precisión y presentación monetaria (`DC-07`, `ADR-008`):**
   - Todo campo monetario almacenado (`valor`) se transmite como número decimal exacto de 2 decimales (ej. `15000.00` o `1500.50`) correspondiente a `BigDecimal` / `NUMERIC(14,2)`.
   - Adicionalmente, los DTOs de respuesta incluyen `valorVisual` (entero redondeado `HALF_UP`, ej. `15000` o `1501`) y/o `valorFormateado` (ej. `"$ 15.000"`), garantizando consistencia entre backend, UI y PDF sin modificar el valor almacenado.
3. **Zona horaria (`America/Bogota`):** Todas las marcas temporales (`fecha`, `createdAt`, `anuladoEn`) se devuelven en ISO-8601 con zona `-05:00` (`America/Bogota`). Los filtros por rango (`fechaDesde`, `fechaHasta`) aceptan `YYYY-MM-DD` interpretados como `00:00:00-05:00` hasta `23:59:59.999999-05:00`.
4. **Transporte de sesión, CSRF SPA y ciclo de vida (`ADR-010`, `DEC-IMPL-14..16`):**
   - Sesión HTTP server-side con Cookie **`HttpOnly; Secure; SameSite=Lax`** (`Secure=true` literal en `prod`), timeout de inactividad **`30m`** gobernado por `Clock` (`app.auth.session.idle-timeout`, atributo `JAFETH_SESSION_LAST_ACCESSED_AT`) y expiración absoluta máxima **`8h`** desde el inicio de sesión (`JAFETH_SESSION_CREATED_AT`), + protección CSRF SPA (`CookieCsrfTokenRepository.withHttpOnlyFalse()` + `SpaCsrfTokenRequestHandler` / `XorCsrfTokenRequestAttributeHandler`).
   - La SPA inicializa la cookie `XSRF-TOKEN` mediante **`GET /api/v1/auth/csrf`** (`204 No Content`, público). **Todas** las peticiones mutantes (`POST`), incluido **`POST /api/v1/auth/login`**, exigen la cabecera `X-XSRF-TOKEN` (protección contra *Login CSRF*). Si una sesión expirada (`8h`/`30m`), revocada o de usuario inactivo llega sobre `GET /api/v1/auth/csrf` o `POST /api/v1/auth/login`, el backend invalida la sesión obsoleta, limpia el `SecurityContext`, emite `JSESSIONID=; Max-Age=0` y continúa la cadena sin cortocircuitar con `401` (`AUD-E3-01`). Prohibido almacenar tokens o credenciales en `localStorage`/`sessionStorage`.
   - En **toda** petición autenticada con identidad de usuario (omitiendo `GET /actuator/health`), el backend revalida `activo` en BD: si `activo = false`, invalida inmediatamente la sesión, revoca todas las sesiones activas registradas del usuario (`ActiveUserSessionRegistry.revokeAllSessions`), expira la cookie y responde `401` (salvo limpieza y continuación en rutas públicas de recuperación). Adicionalmente, sobre `/api/v1/**` (evaluado con `PathPatternRequestMatcher`, inmune a *percent-encoding* CWE-436 / `SEC-E3-05`), si `must_change_password = true`, restringe el acceso a `GET /api/v1/auth/me`, `POST /api/v1/auth/logout`, `POST /api/v1/auth/change-password`, `GET /api/v1/auth/csrf` y `POST /api/v1/auth/login`, devolviendo `403 Forbidden` (`https://jafethsoft.local/problems/password-change-required`) en recursos operativos.
5. **Inmutabilidad estructural (`DC-04`, `ADR-003`):** El recurso `/api/v1/egresos` **NO expone** métodos `PUT`, `PATCH` ni `DELETE`. Cualquier invocación a esos verbos debe retornar `405 Method Not Allowed` (o `404`).

---

## 2. Formato Estándar de Errores (`application/problem+json`)

Todos los errores `4xx` y `5xx` devuelven un objeto `ProblemDetail` sin stack traces, sin nombres de tablas/columnas SQL ni detalles internos:

```json
{
  "type": "https://jafethsoft.local/problems/validation-error",
  "title": "Error de validación",
  "status": 400,
  "detail": "Uno o más campos no cumplen las reglas de validación.",
  "instance": "/api/v1/egresos",
  "timestamp": "2026-11-27T14:35:10-05:00",
  "correlationId": "a1b2c3d4-e5f6-4789-8012-3456789abcde",
  "errors": [
    {
      "field": "valor",
      "message": "El valor mínimo permitido para un egreso de Caja Menor es $1.000 COP."
    }
  ]
}
```

| Código HTTP | `type` recomendado | Escenarios |
|---|---|---|
| `400 Bad Request` | `validation-error` / `malformed-request` | Campos faltantes, `valor < 1000.00`, `motivo` vacío/espacios, rango de fechas invertido (`validation-error`) o cuerpo JSON mal formado (`malformed-request`). |
| `401 Unauthorized` | `authentication-failed` | Credenciales inválidas, usuario inactivo o cuenta temporalmente bloqueada (mensaje genérico idéntico sin enumeración) o sesión ausente/expirada. |
| `403 Forbidden` | `access-denied` / `password-change-required` | Rol sin permiso (`ACCOUNTANT` creando egreso; `SELLER`/`ACCOUNTANT` anulando egreso), fallo CSRF o usuario con `must_change_password = true` intentando operar antes de cambiar contraseña (`type = https://jafethsoft.local/problems/password-change-required`). |
| `404 Not Found` | `resource-not-found` | Egreso `{numero}` inexistente. |
| `409 Conflict` | `business-conflict` | Intento de anular un egreso que ya está en estado `ANULADO`. |
| `429 Too Many Requests` | `rate-limit-exceeded` | Exceso de intentos por IP en `/api/v1/auth/login` (`20 req / 15 min` en rate limiter acotado en memoria sobre `remoteAddr`, sin confiar en `X-Forwarded-For` no verificado; incluye cabecera `Retry-After`). |
| `405 Method Not Allowed` | `method-not-allowed` | Intento de `PUT`, `PATCH` o `DELETE` sobre `/api/v1/egresos`. |
| `500 Internal Server Error` | `internal-server-error` | Error interno no controlado (respuesta genérica con `correlationId`, sin stack traces ni SQL). |

---

## 3. Endpoints del Módulo `auth`

### 3.1 `POST /api/v1/auth/login`
- **Acceso:** Público *(requiere cabecera CSRF `X-XSRF-TOKEN` válida obtenida previamente vía `GET /api/v1/auth/csrf`, protegiendo contra Login CSRF)*.
- **Request:** *(validación: `codigo` `@NotBlank` máx. `20` chars; `password` `@NotBlank` máx. `128` chars anti-DoS sobre `Argon2id`)*
  ```json
  {
    "codigo": "001",
    "password": "********"
  }
  ```
- **Response `200 OK`:** *(establece cookie de sesión `HttpOnly` con rotación `changeSessionId()`, fija marca temporal absoluta de `8h` y rota token CSRF según `ADR-010`)*
  ```json
  {
    "id": 1,
    "codigo": "001",
    "nombre": "ADMINISTRADOR PRINCIPAL",
    "rol": {
      "codigo": "01",
      "nombre": "ADMINISTRADOR",
      "authority": "ROLE_ADMIN"
    },
    "mustChangePassword": true
  }
  ```
- **Protección contra fuerza bruta y rate limit (`ADR-010`, `DEC-IMPL-14`):**
  - Bloqueo temporal por cuenta en PostgreSQL: `5` intentos fallidos consecutivos → `15` minutos de bloqueo (`failed_login_attempts` actualizado atómicamente, `locked_until`), con respuesta uniforme `401` + verificación contra `DUMMY_PASSWORD_HASH` Argon2id real.
  - Rate limiter en memoria por IP (`20` solicitudes / `15` min por `request.getRemoteAddr()`, `server.forward-headers-strategy: none` por defecto para impedir spoofing vía `X-Forwarded-For`, emparejado por `PathPatternRequestMatcher` inmune a *percent-encoding* CWE-436, con `Clock` inyectable, purga automática de ventanas expiradas y cota máxima determinista de `10_000` entradas contra OOM).
- **Errores:** `400` (campos vacíos/longitud inválida), `401` (credenciales inválidas, usuario inactivo o cuenta bloqueada temporalmente — respuesta idéntica sin enumeración), `403` (fallo CSRF), `429` (límite de intentos por IP con `Retry-After`).

### 3.2 `POST /api/v1/auth/logout`
- **Acceso:** Autenticado (`ADMIN`, `ACCOUNTANT`, `SELLER`; requiere `X-XSRF-TOKEN`, permitido incluso con `mustChangePassword == true`).
- **Response:** `204 No Content` (`Cache-Control: no-store`; invalida sesión en servidor, desregistra sesión activa, expira cookie `JSESSIONID` con `Max-Age=0` y limpia/expira la cookie `XSRF-TOKEN`).
- **Errores:** `401` si no hay sesión activa, `403` si falla CSRF.

### 3.3 `GET /api/v1/auth/me`
- **Acceso:** Autenticado (`ADMIN`, `ACCOUNTANT`, `SELLER`; permitido incluso con `mustChangePassword == true`).
- **Response `200 OK`:** Mismo DTO de identidad que `/login` (sin datos sensibles ni `password_hash`).
- **Errores:** `401` si no hay sesión activa o si el usuario fue desactivado (`activo = false`).

### 3.4 `POST /api/v1/auth/change-password`
- **Acceso:** Autenticado (`ADMIN`, `ACCOUNTANT`, `SELLER`; requiere `X-XSRF-TOKEN`, permitido incluso cuando `mustChangePassword == true`).
- **Request:** `{ "currentPassword": "********", "newPassword": "************" }` (`currentPassword` `@NotBlank` máx. `128`; `newPassword` `@NotBlank`, longitud **`12` a `128` caracteres** acorde a `Argon2id`, no solo espacios y distinta de la contraseña actual).
- **Comportamiento (`DEC-IMPL-14`):** Valida contraseña actual (`401` si no coincide), actualiza atómicamente `password_hash` con `Argon2id` (ejecutando el hashing fuera de transacción JDBC y exigiendo `AND activo = TRUE`), establece `must_change_password = false`, registra `updated_at`/`updated_by`, **rota `JSESSIONID` (`changeSessionId()`) y `XSRF-TOKEN`**, **conserva el instante inicial de login (`JAFETH_SESSION_CREATED_AT`)** para respetar estrictamente el límite absoluto de `8h`, e invalida todas las demás sesiones activas asociadas al usuario.
- **Response:** **`204 No Content`**.
- **Errores:** `400` (política de longitud `12..128`, solo espacios o igualdad con contraseña actual), `401` (sin sesión o contraseña actual incorrecta), `403` (fallo CSRF).

### 3.5 `GET /api/v1/auth/csrf`
- **Acceso:** Público (permitido con o sin sesión activa, incluso cuando `mustChangePassword == true`).
- **Comportamiento (`DEC-IMPL-14`):** Fuerza la materialización del `DeferredCsrfToken` de Spring Security 7 y emite la cookie `XSRF-TOKEN` (`Path=/`, `SameSite=Lax`, `Secure=true` en `prod`, sin `HttpOnly` para lectura por la SPA) antes de enviar peticiones `POST`.
- **Response:** **`204 No Content`** (con cabecera `Set-Cookie: XSRF-TOKEN=...` y `Cache-Control: no-store`).

---

## 4. Endpoints del Módulo `treasury` (Caja Menor / Egresos)

### 4.1 `GET /api/v1/egresos/siguiente-numero-provisional`
- **Acceso:** `ADMIN`, `ACCOUNTANT`, `SELLER`.
- **Comportamiento:** Consulta `ultimo_numero + 1` en `control_consecutivos` para `tipo_documento = 'CAJA_MENOR'` **sin bloquear ni reservar**.
- **Response `200 OK`:**
  ```json
  {
    "tipoDocumento": "CAJA_MENOR",
    "numeroProvisional": 1002,
    "esProvisional": true
  }
  ```

### 4.2 `POST /api/v1/egresos`
- **Acceso:** `ADMIN`, `SELLER` (`ACCOUNTANT` recibe `403 Forbidden`; requiere cabecera CSRF `X-XSRF-TOKEN`).
- **Comportamiento (`DEC-IMPL-17`):** Valida `nombre` y `concepto` (`@NotBlank`, máx. `255` caracteres tras `trim()`, sin caracteres de control ISO), valida `valor >= 1000.00`, máximo `2` decimales (`scale <= 2`, sin truncamiento silencioso) y tope superior `<= 999999999999.00` (compatible con `NUMERIC(14,2)` y `NumberToWordsService`), calcula `letras` con `NumberToWordsService`, adquiere consecutivo definitivo con `SELECT ... FOR UPDATE` dentro de la misma transacción, inserta en `caja_menor` con `estado = 'ACTIVO'` y auditoría `created_by`/`created_at`.
- **Request:**
  ```json
  {
    "nombre": "PAPELERIA CENTRAL S.A.S.",
    "valor": 45000.00,
    "concepto": "COMPRA DE RESMAS DE PAPEL Y MARCADORES",
    "numeroProvisionalMostrado": 1002
  }
  ```
  *(Nota: `numeroProvisionalMostrado` es opcional y solo informativo; el backend SIEMPRE ignora cualquier número enviado como definitivo y asigna atómicamente desde `control_consecutivos`.)*
- **Response `201 Created`** (`Location: /api/v1/egresos/1002`, `Cache-Control: no-store`):
  ```json
  {
    "id": 15,
    "numero": 1002,
    "numeroCambioRespectoProvisional": false,
    "nombre": "PAPELERIA CENTRAL S.A.S.",
    "valor": 45000.00,
    "valorVisual": 45000,
    "valorFormateado": "$ 45.000",
    "concepto": "COMPRA DE RESMAS DE PAPEL Y MARCADORES",
    "letras": "CUARENTA Y CINCO MIL PESOS M/L",
    "fecha": "2026-11-27T14:40:00-05:00",
    "estado": "ACTIVO",
    "creadoPor": {
      "id": 3,
      "codigo": "003",
      "nombre": "VENDEDOR DEMO"
    },
    "creadoEn": "2026-11-27T14:40:00-05:00",
    "anulacion": null
  }
  ```

### 4.3 `GET /api/v1/egresos`
- **Acceso:** `ADMIN`, `ACCOUNTANT`, `SELLER`.
- **Query params (todos opcionales, `DEC-IMPL-17`):**
  - `numero` (`Long > 0`, búsqueda exacta; `<= 0` → `400`)
  - `nombre` (`String`, búsqueda parcial `ILIKE` escapando comodines `%`, `_` y `\`, parametrizada)
  - `estado` (`ACTIVO` | `ANULADO`)
  - `fechaDesde` (`YYYY-MM-DD`, zona `America/Bogota`, límite inferior inclusivo `00:00:00-05:00`)
  - `fechaHasta` (`YYYY-MM-DD`, zona `America/Bogota`, límite superior exclusivo `(fechaHasta + 1 día) 00:00:00-05:00`; si `fechaDesde > fechaHasta` → `400`)
  - `page` (`int`, default `0`, mínimo `0`), `size` (`int`, default `20`, rango `1..100`), `sort` (whitelist estricta: `numero,desc` [default], `numero,asc`, `fecha,desc`, `fecha,asc`, `valor,desc`, `valor,asc` con desempate determinista `numero DESC`; cualquier otro valor → `400`)
- **Response `200 OK`:** Página estándar con `content`, `page`, `size`, `totalElements`, `totalPages`, `totalValorActivoVisual` (redondeo `HALF_UP` del `SUM(valor)` exacto de los registros `ACTIVO` que cumplen el filtro) y `totalValorActivoFormateado` (ej. `"$ 45.000"`).

### 4.4 `GET /api/v1/egresos/{numero}`
- **Acceso:** `ADMIN`, `ACCOUNTANT`, `SELLER`.
- **Validación:** `{numero}` debe ser `Long > 0` (`<= 0` → `400`; inexistente → `404`).
- **Response `200 OK`:** DTO completo del egreso (incluyendo `valor`, `valorVisual`, `valorFormateado`, `creadoPor` y `anulacion`). Si `estado == "ANULADO"`, `anulacion` contiene obligatoriamente:
  ```json
  "anulacion": {
    "anuladoPor": {
      "id": 1,
      "codigo": "001",
      "nombre": "ADMINISTRADOR PRINCIPAL"
    },
    "anuladoEn": "2026-11-27T15:10:22-05:00",
    "motivo": "Error en el nombre del beneficiario registrado"
  }
  ```

### 4.5 `POST /api/v1/egresos/{numero}/anular`
- **Acceso:** **Exclusivamente `ADMIN`** (`ACCOUNTANT` y `SELLER` reciben `403 Forbidden`; requiere cabecera CSRF `X-XSRF-TOKEN`).
- **Request:**
  ```json
  {
    "motivo": "Error en el nombre del beneficiario registrado"
  }
  ```
  - Validación (`DEC-IMPL-17`): `@NotBlank`, longitud tras `trim()` entre `5` y `500` caracteres, sin caracteres de control ISO.
- **Comportamiento:** Bloquea el egreso con `SET LOCAL lock_timeout = '5s'` + `SELECT ... FOR UPDATE`, retorna `404` si no existe, valida `estado == 'ACTIVO'` (si ya está `ANULADO` retorna `409 Conflict`, tanto secuencial como concurrentemente), conserva intactos los 9 campos originales, cambia `estado = 'ANULADO'` y registra `anulado_por`, `anulado_en` (`America/Bogota`, `>= created_at`) y `motivo_anulacion`.
- **Response `200 OK`:** DTO completo actualizado del egreso con el bloque `anulacion` poblado (`Cache-Control: no-store`).

---

## 5. Endpoint del Módulo `reporting` (PDF)

### 5.1 `GET /api/v1/egresos/{numero}/pdf`
- **Acceso:** `ADMIN`, `ACCOUNTANT`, `SELLER`.
- **Query param opcional:** `download` (`boolean`, default `false`).
  - `false` → `Content-Disposition: inline; filename="recibo-egreso-{numero}.pdf"`
  - `true` → `Content-Disposition: attachment; filename="recibo-egreso-{numero}.pdf"`
- **Cabeceras de seguridad obligatorias:**
  - `Content-Type: application/pdf`
  - `Cache-Control: no-store, no-cache, must-revalidate`
  - `X-Content-Type-Options: nosniff`
- **Comportamiento visual obligatorio:**
  - Valores monetarios presentados sin decimales (`HALF_UP`).
  - Si `estado == 'ANULADO'`: aviso superior **`DOCUMENTO ANULADO`**, marca de agua diagonal **`ANULADO`** y bloque visible de auditoría (**usuario, fecha, hora y motivo**).
- **Errores:** `401`, `404` (`ProblemDetail`).

---

## 6. Matriz de Autorización y Verificación de Inmutabilidad

| Método y Ruta | Anónimo | `02 Contador` | `03 Vendedor` | `01 Administrador` |
|---|:---:|:---:|:---:|:---:|
| `GET /api/v1/auth/csrf` | `204` | `204` | `204` | `204` |
| `POST /api/v1/auth/login` | `200`/`400`/`401`/`403`/`429` | `200`/`400`/`401`/`403`/`429` | `200`/`400`/`401`/`403`/`429` | `200`/`400`/`401`/`403`/`429` |
| `POST /api/v1/auth/logout` | `401`/`403` *(sin CSRF: `403`; con CSRF sin sesión: `401`)* | `204` | `204` | `204` |
| `GET /api/v1/auth/me` | `401` | `200` | `200` | `200` |
| `POST /api/v1/auth/change-password` | `401`/`403` *(sin CSRF: `403`; con CSRF sin sesión: `401`)* | `204` | `204` | `204` |
| `GET /api/v1/egresos` | `401` | `200` | `200` | `200` |
| `GET /api/v1/egresos/siguiente-numero-provisional` | `401` | `200` | `200` | `200` |
| `GET /api/v1/egresos/{numero}` | `401` | `200` | `200` | `200` |
| `GET /api/v1/egresos/{numero}/pdf` | `401` | `200` | `200` | `200` |
| `POST /api/v1/egresos` | `401` | **`403`** | **`201`** | **`201`** |
| `POST /api/v1/egresos/{numero}/anular` | `401` | **`403`** | **`403`** | **`200`** |
| `PUT` / `PATCH` / `DELETE /api/v1/egresos/{numero}` | `401`/`405` | **`405`/`404`** | **`405`/`404`** | **`405`/`404`** |
