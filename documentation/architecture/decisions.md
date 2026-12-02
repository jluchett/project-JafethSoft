# Registro de Decisiones Arquitectónicas (ADRs) — Migración JafethSoft

> Registro actualizado el **2026-11-27 (Ronda 2)** con las nuevas decisiones comerciales y funcionales confirmadas por el propietario. Cada ADR distingue claramente su estado: **`Confirmada`**, **`Aprobada como dirección técnica`** (sujeta a validación de versiones/licencias o diseño detallado) o **`Pendiente`**.

---

## ADR-001: Estilo Arquitectónico — Monolito Modular frente a Microservicios
- **Estado:** **Aprobada** *(versiones exactas fijadas en Gate Técnico `E0` — ver `ADR-011`)*
- **Contexto:** `JafethSoft1.0` tiene 18 formularios, 14 tablas en Access, 2 reportes activos y operaciones transaccionales fuertemente acopladas (consecutivos atómicos, facturación, abonos, caja menor, anulación con devolución inmediata de inventario).
- **Opciones consideradas:** (1) Monolito modular en Spring Boot + Java 21 + Maven; (2) Microservicios separados.
- **Decisión:** **Opción 1 — Monolito modular** (`auth`, `catalog`, `inventory`, `billing`, `receivables`, `treasury`, `reporting`, `shared`) sobre **Java 21 + Spring Boot `4.1.x` + Maven** (`ADR-011`).
- **Consecuencias y riesgos:** Transacciones ACID locales simples (esenciales para anulación + devolución kardex + `SELECT FOR UPDATE`) y bajo costo operativo. Riesgo de acoplamiento interno mitigado mediante fronteras estrictas de paquete.

---

## ADR-002: Base de Datos Destino — PostgreSQL + Flyway (Sin Migración de Datos Históricos)
- **Estado:** **Confirmada (exclusión de datos históricos y replicación de esquema)** / **Aprobada como dirección técnica (PostgreSQL + Flyway)**
- **Contexto:** El propietario confirmó que `jafeth.mdb` contiene la estructura real del sistema, pero la mayoría de registros fueron eliminados intencionalmente por privacidad y los restantes son solo ejemplos.
- **Decisión:** **NO migrar registros de Access** ni reconstruir registros eliminados. Replicar en PostgreSQL tablas, tipos adaptados (`NUMERIC(14,2)` COP, `NUMERIC(14,3)` inventario admitiendo saldo negativo, `TIMESTAMPTZ` `America/Bogota`, `DATE`), PKs `IDENTITY`, FKs con `ON DELETE RESTRICT`, índices, restricciones `CHECK`/`UNIQUE` y semillas iniciales controladas.

---

## ADR-003: Seguridad, Roles Definitivos e Inmutabilidad Operativa
- **Estado:** **Confirmada (Matriz RBAC e Inmutabilidad)** / **Aprobada como dirección técnica (Spring Security + BCrypt/Argon2)**
- **Contexto:** El sistema legado carece de autorización por rol en el 95% de funciones, usa cifrado reversible `+127` y concatena SQL en el 100% de consultas.
- **Decisión:**
  1. Mantener los 3 roles confirmados: `01 Administrador` (consultar todo; crear facturas, egresos y abonos; **anular facturas, egresos y abonos**; administrar usuarios y roles), `02 Contador` (exclusivamente consulta de todas las operaciones y reportes) y `03 Vendedor` (consultar todo; crear facturas, egresos y abonos; sin anulación ni administración de usuarios).
  2. Aplicar la **matriz definitiva de permisos** y la inmutabilidad operativa en **backend y frontend** (enforcement obligatorio en backend mediante Spring Security `@PreAuthorize` y reglas de negocio, y controles coherentes en React).
  3. Garantizar **inmutabilidad total** de operaciones guardadas: una vez guardadas, las facturas, los egresos y los abonos **no se pueden editar ni eliminar** (sin endpoints de edición ni borrado) y **únicamente se pueden anular** (exclusivamente por `Administrador`), conservando el registro original y registrando `usuario`, `fecha`, `hora` y `motivo`.
  4. Usar **BCrypt/Argon2id**, protección contra fuerza bruta sin enumeración de usuarios y 100% consultas parametrizadas.
- **Pendiente técnico (Gate Fase 2):** Elección final entre cookie de sesión `HttpOnly + Secure + SameSite=Strict` vs. JWT Bearer de vida corta.

---

## ADR-004: Estrategia de Reportes — JasperReports/JRXML + PDF (2 Reportes Activos y Formato de Anulados)
- **Estado:** **Confirmada (alcance de 2 reportes, formato visual de anulados y presentación COP sin decimales)** / **Aprobada como dirección técnica (JasperReports)**
- **Contexto:** Crystal Reports 10.5 (x86) tiene 2 reportes activos (`rpt_factura.rpt`, `rpt_egreso.rpt`) y 1 inactivo con esquema roto (`rpt_factura_cont.rpt`).
- **Decisión:**
  1. Reconstruir manualmente en **JasperReports / JRXML** únicamente `rpt_egreso.rpt` (`recibo_egreso.jrxml`) y `rpt_factura.rpt` (`cuenta_cobro.jrxml`), empaquetando Font Extensions libres y parametrizando datos del emisor en `configuracion_empresa`.
  2. Dejar `rpt_factura_cont.rpt` fuera de la implementación inicial como referencia histórica.
  3. **Visualización obligatoria de documentos anulados (UI y PDF):** aviso superior **`DOCUMENTO ANULADO`**, marca de agua diagonal **`ANULADO`** / **`ANULADA`** según corresponda, e información de auditoría (**usuario, fecha, hora y motivo**).
  4. **Presentación monetaria en PDF:** valores monetarios sin decimales, redondeando al peso más cercano sin alterar el dato almacenado (`NUMERIC(14,2)`).
- **Condición previa al cierre visual y Gate Fase 2:** Validar versión y licencia de JasperReports/OpenPDF; recibir muestras PDF/escaneadas, logo oficial, confirmación de firma `"Autorizado"`, tamaño físico de papel y datos tributarios/textos legales vigentes.

---

## ADR-005: Frontend SPA — React + Vite + TypeScript + Bootstrap 5
- **Estado:** **Aprobada como dirección técnica** *(sujeta a validación de versiones/licencias en Gate Fase 2)*
- **Decisión:** **React + Vite + TypeScript + Bootstrap 5 + sistema visual corporativo CSS propio**, con presentación COP sin decimales (redondeo al peso más cercano), banner `DOCUMENTO ANULADO` + auditoría en documentos anulados, advertencia visual (no bloqueante) de stock insuficiente en facturación, y controles coherentes con la matriz de roles e inmutabilidad.

---

## ADR-006: Estrategia Incremental — Piloto Vertical en Auth + Layout + Caja Menor
- **Estado:** **Aprobada como dirección técnica** *(pendiente de aprobación explícita del propietario para iniciar el Gate técnico de Fase 2)*
- **Decisión:** Ejecutar **Ola 1 (Piloto)** con **Autenticación/RBAC + Layout Web + Caja Menor (Egresos mínimo `\$1.000` COP + Recibo PDF)**, validando tabla de control de consecutivos (`SELECT FOR UPDATE`), inmutabilidad, anulación auditada por Administrador con aviso `DOCUMENTO ANULADO` + marca de agua `ANULADO`, presentación COP sin decimales y pipeline JasperReports PDF.

---

## ADR-007: Control de Consecutivos — Tabla de Control con `SELECT FOR UPDATE` y Continuidad Productiva
- **Estado:** **Confirmada**
- **Contexto:** Al abrir un documento se muestra `ultimo + 1` como número **provisional sin reservar**; al guardar se reconsulta y asigna atómicamente el siguiente disponible (pudiendo diferir si otro usuario guardó antes). Se conservará la continuidad de la numeración del sistema anterior.
- **Decisión:**
  1. Implementar **tabla de control de consecutivos (`control_consecutivos`) + bloqueo de fila `SELECT ... FOR UPDATE`** dentro de la **misma transacción** del guardado + restricción `UNIQUE` en el documento. Prohibido `MAX(numero) + 1` sin protección transaccional.
  2. **No establecer todavía los números iniciales definitivos:** en desarrollo y pruebas se usarán semillas temporales configurables; los valores definitivos serán proporcionados por el propietario cuando la aplicación esté completamente funcional, antes de su puesta en producción.

---

## ADR-008: Reglas Comerciales Confirmadas de Moneda, Caja Menor y Facturación
- **Estado:** **Confirmada**
- **Decisión:**
  1. **Facturación sin IVA y sin descuentos:** prohibido implementar cálculos de IVA o descuentos en backend, frontend o reportes; validado en backend y BD.
  2. **Caja Menor:** monto mínimo de **`\$1.000` COP** por egreso (`CHECK (valor >= 1000.00)` y validación backend/frontend).
  3. **Moneda, precisión y presentación:** moneda `COP`, zona horaria `America/Bogota`, almacenamiento en PostgreSQL con **`NUMERIC(14,2)`** y en Java con **`BigDecimal`**. Presentación en interfaz y PDF **sin decimales**, redondeando al peso más cercano (`RoundingMode.HALF_UP`) **sin modificar el valor almacenado**.

---

## ADR-009: Anulación de Facturas con Abonos Activos y Reglas Transaccionales de Inventario/Kardex
- **Estado:** **Confirmada**
- **Contexto:** En el sistema legado, anular una factura dejaba intactos los abonos y las salidas de inventario, y el control de stock estaba comentado.
- **Decisión:**
  1. **Prelación de abonos al anular factura:** una factura **no puede anularse mientras tenga abonos activos**; el Administrador debe anular primero individualmente todos los abonos activos asociados. Los abonos anulados se conservan con trazabilidad (`usuario`, `fecha`, `hora`, `motivo`) y no afectan saldos ni cierre diario.
  2. **Devolución automática de inventario en anulación de factura:** al confirmarse la anulación, dentro de la **misma transacción** y de forma inmediata (sin segunda autorización), el sistema devuelve al stock las cantidades de la factura mediante **movimientos compensatorios en el kardex**, conservando los movimientos originales, evitando devoluciones duplicadas (validación de estado bajo bloqueo `FOR UPDATE` + restricción `UNIQUE` en movimiento compensatorio por detalle de factura) y dejando el stock disponible inmediatamente incluso si hubo ventas posteriores.
  3. **Ventas con inventario insuficiente:** el sistema **NO bloquea** ventas por falta de stock; permite guardar la factura, muestra una **advertencia visual** de existencias insuficientes, admite **stock negativo** y registra el movimiento de salida en el kardex.
- **Consecuencias y riesgos:** Elimina descuadres entre cartera, facturación y kardex manteniendo operación comercial ágil sin bloqueos en caja. Sigue pendiente comercialmente definir el catálogo oficial de unidades de medida (aclarando `"/32 Kg"` vs `250g`) antes de Ola 2/4.

---

## ADR-010: Autenticación, Transporte de Sesión, Hashing de Contraseñas y Protección contra Fuerza Bruta
- **Estado:** **Aprobada (Cierre Gate Técnico `E0` — `DEC-GATE-03: Opción A`)**
- **Fecha:** 2026-11-27
- **Contexto:** `JafethSoft1.0` usaba cifrado reversible `+127`, permitía enumeración de usuarios al salir de `txt_codigo` y no aplicaba límite de intentos (`CANTINTENTO` sin uso). La aplicación web SPA (React + Vite) consumirá el monolito modular Spring Boot, incluyendo endpoints de descarga/visualización de PDF (`GET /api/v1/egresos/{numero}/pdf`) y acciones restringidas por los 3 roles confirmados (`ADMIN`, `ACCOUNTANT`, `SELLER`).
- **Supuestos clave:** Monolito modular con concurrencia operativa pequeña/mediana (equipos de oficina/ventas internos), operación sobre HTTPS en producción y sin requisito inmediato de federación multi-microservicio ni aplicación móvil nativa.
- **Opciones evaluadas:**
  1. **Transporte de sesión:**
     - **Opción A (Aprobada):** Sesión HTTP stateful en servidor respaldada por Cookie `HttpOnly; Secure; SameSite=Lax` + protección CSRF estándar de Spring Security (`CookieCsrfTokenRepository` + `XorCsrfTokenRequestAttributeHandler`).
     - **Opción B (Descartada):** `JWT Bearer` de vida corta (10–15 min) en memoria de React + Refresh Token en Cookie `HttpOnly` + revocación en BD.
  2. **Algoritmo de hashing:**
     - **Opción A (Aprobada):** `Argon2id` (`Argon2PasswordEncoder` + `org.bouncycastle:bcprov-jdk18on`, licencia MIT) bajo `DelegatingPasswordEncoder`.
     - **Opción B (Alternativa no seleccionada):** `BCrypt` (`strength = 12`, sin dependencia externa adicional).
- **Decisión aprobada (`DEC-GATE-03: Opción A`):**
  1. Adoptar **Sesión HTTP stateful con Cookie `HttpOnly; Secure; SameSite=Lax` + CSRF (`CookieCsrfTokenRepository` + handler SPA `XorCsrfTokenRequestAttributeHandler`)**, `sessionFixation().changeSessionId()`, timeout de inactividad `30 min` (máximo absoluto `8 h`), proxy *same-origin* en Vite dev, prohibiendo almacenar tokens en `localStorage`/`sessionStorage`, garantizando revocación inmediata en `POST /api/v1/auth/logout` y acceso autenticado seguro a PDFs sin tokens en URL.
  2. Adoptar **`DelegatingPasswordEncoder`** con **`Argon2id`** (`m=19456 KiB`, `t=2`, `p=1`, `salt=16`, `hash=32`, + `org.bouncycastle:bcprov-jdk18on` MIT) sobre `usuarios.password_hash VARCHAR(255)`.
  3. Aplicar **anti-enumeración estricta** (respuesta uniforme `401 Unauthorized` para usuario inexistente, clave incorrecta, inactivo y bloqueado + *dummy hash* contra *timing attacks*), **bloqueo temporal por cuenta** tras **5 intentos fallidos por 15 minutos** (`failed_login_attempts`, `locked_until`, sin DoS permanente) + **rate limit por IP** (`20 intentos / 15 min` → `429 Too Many Requests` + `Retry-After`).
  4. Bootstrap idempotente del `Administrador` inicial vía variables de entorno (`APP_BOOTSTRAP_ADMIN_*`, *fail-fast* si clave `< 12` chars, sin secretos en Git) con `must_change_password = true`, acompañado obligatoriamente de **`POST /api/v1/auth/change-password`** y guardia backend `403 Forbidden` (`PASSWORD_CHANGE_REQUIRED`) sobre recursos operativos hasta completar el cambio inicial.
- **Riesgos y mitigación:**
  - *CSRF sobre cookies:* Mitigado mediante `SameSite=Lax` + `CookieCsrfTokenRepository` + validación de origen CORS explícito.
  - *Pérdida de sesión al reiniciar servidor (en memoria):* Aceptable en Ola 1; si se requiere persistencia de sesiones en producción, se puede activar Spring Session JDBC sobre PostgreSQL sin cambiar contratos frontend.

---

## ADR-011: Selección de Generación Spring Boot (`4.1.x`) y Motor JasperReports `7.1.1` / OpenPDF `3.x`
- **Estado:** **Aprobada (Cierre Gate Técnico `E0` — `DEC-GATE-01: Opción B`, `DEC-GATE-02: Opción A`, `DEC-GATE-04: Opción A`)**
- **Fecha:** 2026-11-27
- **Contexto:** En el Gate Técnico de Fase 2 (noviembre 2026) se verificó que: (1) el soporte comunitario (OSS) de **Spring Boot `3.5.16`** finalizó el 30 de junio de 2026, mientras **Spring Boot `4.1.x`** tiene soporte OSS activo y adopta Jackson 3 (`tools.jackson.*`); y (2) **JasperReports `7.1.1`** ofrece el módulo **`jasperreports-openpdf:7.1.1`** (OpenPDF 3.x nativo para Java 21, licencia LGPL-3.0/MPL-2.0, **0 dependencias AGPL**) y utiliza Jackson 2 (`com.fasterxml.jackson.*`) para parseo de `.jrxml`.
- **Decisión aprobada:**
  1. **Framework Backend (`DEC-GATE-01: Opción B`):** Adoptar **Spring Boot `4.1.x`** (`4.1.3` verificada en `E2.1`, soporte OSS activo, Java 21, Jakarta EE 11, `springdoc-openapi 3.0.3`, con **Flyway `12.x` (`12.4.0`, Apache 2.0)** gestionada por el BOM oficial de Spring Boot `4.1.3` — aprobada explícitamente por el propietario el `2026-12-02` en `DEC-IMPL-13`, sustituyendo la referencia preliminar a Flyway `11.x` del baseline anterior Boot `3.5`/`4.0`). La prueba de humo de `E2.1` confirmó la coexistencia limpia en classpath de Jackson 3 (`tools.jackson.* 3.1.8`) + Jackson 2 (`com.fasterxml.jackson.* 2.21.8` de JasperReports `7.1.1`) sin requerir contingencia.
  2. **Motor de Reportes (`DEC-GATE-02: Opción A`):** Fijar **JasperReports `7.1.1` + `jasperreports-openpdf:7.1.1`** (OpenPDF 3.x, Java 21, LGPL-3.0/MPL-2.0, **0 dependencias AGPL**) + Font Extensions con **`Liberation Sans`** y **`Liberation Sans Narrow`** (SIL OFL 1.1) + marca de agua diagonal por imagen SVG/PNG en banda `<background>`.
  3. **Fuente única de migraciones Flyway (`DEC-GATE-04: Opción A`):** Mantener los scripts `.sql` exclusivamente en `database/migrations/` e incluirlos en `classpath:db/migration` mediante `<resources>` en `backend/pom.xml` (cero duplicación).
