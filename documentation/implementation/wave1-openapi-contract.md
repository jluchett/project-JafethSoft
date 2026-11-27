# Contrato API REST — Ola 1 (Piloto): Autenticación y Caja Menor

**Responsable:** Arquitecto Principal (`migration-architect`)  
**Fecha:** 2026-11-27  
**Estado:** **CONTRATO APROBADO (CIERRE GATE TÉCNICO `E0` — `ADR-010: Opción A` Sesión HTTP + Cookie `HttpOnly; Secure; SameSite=Lax` + CSRF)**  
**Prefijo base:** `/api/v1`  
**Formato de datos:** `application/json` (UTF-8), fechas ISO-8601 con offset `America/Bogota` (ej. `2026-11-27T14:35:10-05:00`), PDFs en `application/pdf`, errores en `application/problem+json` (RFC 7807 / RFC 9457).

---

## 1. Convenciones Transversales del Contrato

1. **Separación estricta DTO vs Entidad:** Todos los payloads de entrada y salida se modelan con DTOs Java `record` y tipos TypeScript dedicados. Nunca se exponen entidades JPA ni hashes de contraseña.
2. **Precisión y presentación monetaria (`DC-07`, `ADR-008`):**
   - Todo campo monetario almacenado (`valor`) se transmite como número decimal exacto de 2 decimales (ej. `15000.00` o `1500.50`) correspondiente a `BigDecimal` / `NUMERIC(14,2)`.
   - Adicionalmente, los DTOs de respuesta incluyen `valorVisual` (entero redondeado `HALF_UP`, ej. `15000` o `1501`) y/o `valorFormateado` (ej. `"$ 15.000"`), garantizando consistencia entre backend, UI y PDF sin modificar el valor almacenado.
3. **Zona horaria (`America/Bogota`):** Todas las marcas temporales (`fecha`, `createdAt`, `anuladoEn`) se devuelven en ISO-8601 con zona `-05:00` (`America/Bogota`). Los filtros por rango (`fechaDesde`, `fechaHasta`) aceptan `YYYY-MM-DD` interpretados como `00:00:00-05:00` hasta `23:59:59.999999-05:00`.
4. **Transporte de sesión (`ADR-010`, aprobado — `DEC-GATE-03: Opción A`):**
   - Sesión HTTP server-side con Cookie **`HttpOnly; Secure; SameSite=Lax`** + protección CSRF (`CookieCsrfTokenRepository` + `XorCsrfTokenRequestAttributeHandler`); las peticiones mutantes (`POST`) envían `X-XSRF-TOKEN`. Prohibido almacenar tokens en `localStorage`/`sessionStorage`.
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
| `400 Bad Request` | `validation-error` | Campos faltantes, `valor < 1000.00`, `motivo` vacío/espacios, rango de fechas invertido. |
| `401 Unauthorized` | `authentication-failed` | Credenciales inválidas, usuario inactivo o cuenta temporalmente bloqueada (mensaje genérico idéntico sin enumeración) o sesión ausente/expirada. |
| `403 Forbidden` | `access-denied` / `password-change-required` | Rol sin permiso (`ACCOUNTANT` creando egreso; `SELLER`/`ACCOUNTANT` anulando egreso), fallo CSRF o usuario con `must_change_password = true` intentando operar antes de cambiar contraseña. |
| `404 Not Found` | `resource-not-found` | Egreso `{numero}` inexistente. |
| `409 Conflict` | `business-conflict` | Intento de anular un egreso que ya está en estado `ANULADO`. |
| `429 Too Many Requests` | `rate-limit-exceeded` | Exceso de intentos por IP en `/api/v1/auth/login` (incluye cabecera `Retry-After`). |
| `405 Method Not Allowed` | `method-not-allowed` | Intento de `PUT`, `PATCH` o `DELETE` sobre `/api/v1/egresos`. |

---

## 3. Endpoints del Módulo `auth`

### 3.1 `POST /api/v1/auth/login`
- **Acceso:** Público.
- **Request:**
  ```json
  {
    "codigo": "001",
    "password": "********"
  }
  ```
- **Response `200 OK`:** *(establece cookie de sesión `HttpOnly` según Opción A de `ADR-010`)*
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
- **Errores:** `400` (campos vacíos), `401` (credenciales inválidas, usuario inactivo o cuenta bloqueada temporalmente — respuesta idéntica sin enumeración), `429` (límite de intentos por IP con `Retry-After`).

### 3.2 `POST /api/v1/auth/logout`
- **Acceso:** Autenticado (`ADMIN`, `ACCOUNTANT`, `SELLER`).
- **Response:** `204 No Content` (invalida sesión en servidor y expira cookie de sesión).

### 3.3 `GET /api/v1/auth/me`
- **Acceso:** Autenticado (`ADMIN`, `ACCOUNTANT`, `SELLER`).
- **Response `200 OK`:** Mismo DTO de identidad que `/login` (sin datos sensibles).
- **Errores:** `401` si no hay sesión activa.

### 3.4 `POST /api/v1/auth/change-password`
- **Acceso:** Autenticado (`ADMIN`, `ACCOUNTANT`, `SELLER`, permitido incluso cuando `mustChangePassword == true`).
- **Request:** `{ "currentPassword": "********", "newPassword": "************" }` (`newPassword` mínimo 12 caracteres, máximo 72 si BCrypt, distinta de la actual).
- **Comportamiento:** Valida contraseña actual, actualiza `password_hash`, establece `must_change_password = false` y rota sesión/CSRF.
- **Response:** `204 No Content` (o `200 OK` con confirmación).
- **Errores:** `400` (política de longitud/igualdad), `401` (contraseña actual incorrecta).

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
- **Acceso:** `ADMIN`, `SELLER` (`ACCOUNTANT` recibe `403 Forbidden`).
- **Comportamiento:** Valida `nombre`, `concepto` y `valor >= 1000.00`, calcula `letras` con `NumberToWordsService`, adquiere consecutivo definitivo con `SELECT ... FOR UPDATE` dentro de la misma transacción, inserta en `caja_menor` con `estado = 'ACTIVO'` y auditoría `created_by`/`created_at`.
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
- **Response `201 Created`** (`Location: /api/v1/egresos/1002`):
  ```json
  {
    "id": 15,
    "numero": 1002,
    "numeroCambioRespectoProvisional": false,
    "nombre": "PAPELERIA CENTRAL S.A.S.",
    "valor": 45000.00,
    "valorVisual": 45000,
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
- **Query params (todos opcionales):**
  - `numero` (`Long`, búsqueda exacta)
  - `nombre` (`String`, búsqueda parcial insensible a mayúsculas, parametrizada)
  - `estado` (`ACTIVO` | `ANULADO`)
  - `fechaDesde` (`YYYY-MM-DD`, zona `America/Bogota`)
  - `fechaHasta` (`YYYY-MM-DD`, zona `America/Bogota`)
  - `page` (`int`, default `0`), `size` (`int`, default `20`, máximo `100`), `sort` (whitelist segura: `numero,desc`, `fecha,desc`, `valor,desc`)
- **Response `200 OK`:** Página estándar con `content`, `page`, `size`, `totalElements`, `totalPages`, `totalValorActivoVisual` (resumen informativo de registros activos en el filtro).

### 4.4 `GET /api/v1/egresos/{numero}`
- **Acceso:** `ADMIN`, `ACCOUNTANT`, `SELLER`.
- **Response `200 OK`:** DTO completo del egreso. Si `estado == "ANULADO"`, `anulacion` contiene obligatoriamente:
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
- **Acceso:** **Exclusivamente `ADMIN`** (`ACCOUNTANT` y `SELLER` reciben `403 Forbidden`).
- **Request:**
  ```json
  {
    "motivo": "Error en el nombre del beneficiario registrado"
  }
  ```
  - Validación: `@NotBlank`, longitud mínima `5` caracteres (ajustable), máxima `500`.
- **Comportamiento:** Bloquea el egreso con `FOR UPDATE`, valida `estado == 'ACTIVO'` (si ya está `ANULADO` retorna `409 Conflict`), conserva intactos todos los datos originales, cambia `estado = 'ANULADO'` y registra `anulado_por`, `anulado_en` (`America/Bogota`) y `motivo_anulacion`.
- **Response `200 OK`:** DTO completo actualizado del egreso con el bloque `anulacion` poblado.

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
| `POST /api/v1/auth/login` | `200`/`401`/`423` | `200`/`401` | `200`/`401` | `200`/`401` |
| `POST /api/v1/auth/logout` | `401` | `204` | `204` | `204` |
| `GET /api/v1/auth/me` | `401` | `200` | `200` | `200` |
| `GET /api/v1/egresos` | `401` | `200` | `200` | `200` |
| `GET /api/v1/egresos/siguiente-numero-provisional` | `401` | `200` | `200` | `200` |
| `GET /api/v1/egresos/{numero}` | `401` | `200` | `200` | `200` |
| `GET /api/v1/egresos/{numero}/pdf` | `401` | `200` | `200` | `200` |
| `POST /api/v1/egresos` | `401` | **`403`** | **`201`** | **`201`** |
| `POST /api/v1/egresos/{numero}/anular` | `401` | **`403`** | **`403`** | **`200`** |
| `PUT` / `PATCH` / `DELETE /api/v1/egresos/{numero}` | `401`/`405` | **`405`/`404`** | **`405`/`404`** | **`405`/`404`** |
