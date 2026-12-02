# Gate Técnico de Fase 2 — Validación de Versiones, Licencias, Seguridad y Entorno

**Coordinador:** Arquitecto Principal (`migration-architect`)  
**Especialistas consultados:** `backend-java`, `database-specialist`, `reports-specialist`, `frontend-uiux`, `devops`, `qa-security`  
**Fecha de evaluación:** 2026-11-27  
**Estado:** **GATE TÉCNICO `E0` CERRADO Y APROBADO POR EL PROPIETARIO (`DEC-GATE-01: B`, `DEC-GATE-02: A`, `DEC-GATE-03: A`, `DEC-GATE-04: A`) — PENDIENTE AUTORIZACIÓN PARA INICIAR `E1`**

> **Regla de gobierno:** No se ha creado `backend/pom.xml`, `frontend/package.json`, scripts `.sql` ni plantillas `.jrxml`, ni se han instalado dependencias. Todas las decisiones con alternativas relevantes quedan presentadas explícitamente para aprobación del propietario antes de iniciar la Etapa `E1`.

---

## 1. Diagnóstico Verificado del Entorno Local (2026-11-27)

Verificación directa en modo solo lectura sobre la estación de trabajo actual:

| Componente | Estado en estación local | Evidencia verificada | Hallazgo / Acción requerida antes de `E2`/`E6` |
|---|---|---|---|
| **Java JDK 21** | **Instalado** | Oracle JDK `21.0.6+8-LTS` (`C:\Program Files\Java\jdk-21`) | Compatible con el stack objetivo. |
| **Variable `JAVA_HOME` + Maven** | **ALERTA CRÍTICA DETECTADA** | `mvn.cmd -v` usa Maven `3.9.9`, pero **`JAVA_HOME` apunta actualmente a Amazon Corretto `11.0.23`** (`C:\Program Files\Amazon Corretto\jdk11.0.23_9`) y `platform encoding: Cp1252`. | **Acción obligatoria antes de `E2`:** Reapuntar `JAVA_HOME` a `C:\Program Files\Java\jdk-21` (a nivel de entorno del usuario o wrapper `mvnw`) y fijar `<project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>` en `pom.xml`. |
| **Node.js / npm** | **Instalado (Active LTS)** | Node **`v26.13.0`** ("Lithium", promovido a **Active LTS** el 28-Oct-2026, EOL 30-Abr-2029) + `npm 11.20.0` vía `npm.cmd`. | **Hallazgo positivo:** Node 26.13.0 **sí es Active LTS** (no requiere downgrade). **Nota PowerShell:** `ExecutionPolicy` bloquea `npm.ps1`; usar `npm.cmd` o ejecutar `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned` en sesiones interactivas. |
| **PostgreSQL** | **Instalado (Aprobado para local)** | PostgreSQL **`16.3`** (`C:\Program Files\PostgreSQL\16\bin\psql.exe`, fuera de `PATH`). | **Decisión del propietario confirmada:** Trabajar localmente con PostgreSQL `16.3` nativo usando bases dedicadas (`jafethsoft_dev`, `jafethsoft_test`), manteniendo `docker-compose.yml` como alternativa portable y para CI. |
| **Docker** | **No instalado** | No presente en `PATH` ni en `C:\Program Files\Docker`. | **Confirmado:** No se instalará Docker Desktop por ahora. Las pruebas de integración/concurrencia usarán la base aislada `jafethsoft_test` en PostgreSQL `16.3` local (con perfil alternativo Testcontainers para entornos con Docker/CI). |
| **Git / `.gitignore` / `.gitattributes`** | **Endurecido en `E0.1`** | Commits `2765de0`, `d6041cd`, `7b050e9`. | `/legacy-vbnet`, `.env*`, `target/`, `node_modules/`, `dist/`, `*.pdf`, `*.jasper` protegidos; política `LF` unificada. |
| **Integridad `jafeth.mdb`** | **Verificada (0 cambios)** | SHA-256: `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`. | Intacto en solo lectura. |

---

## 2. Evaluación de Versiones, Compatibilidad y Licencias

### 2.1 Hallazgo Crítico de Ciclo de Vida: Spring Boot `3.5.x` vs Spring Boot `4.x` *(Requiere Aprobación del Propietario)*

Durante la verificación técnica upstream del Gate se confirmó un dato de ciclo de vida relevante a la fecha actual (noviembre 2026):

- **Spring Boot `3.5.16`** fue el último parche comunitario (OSS) de toda la generación Spring Boot 3.x; su **soporte OSS comunitario finalizó el 30 de junio de 2026**.
- **Spring Boot `4.x`** (`4.0` Nov 2025, `4.1` May 2026, `4.2` Nov 2026) es la línea con soporte OSS activo (Spring Framework 7, Jakarta EE 11, Java 17+ / Java 21 de primera clase), **pero introduce Jackson 3 (`tools.jackson.*`)**, mientras que **JasperReports `7.1.1` utiliza Jackson 2 (`com.fasterxml.jackson.*`)** para deserializar plantillas `.jrxml`.

#### Comparativa de Alternativas para el Backend (`DEC-GATE-01`)

| Criterio | Opción A: **Spring Boot `3.5.16`** (Baseline inicial `3.x`) | Opción B: **Spring Boot `4.1.x` / `4.2.x`** (Generación actual OSS) |
|---|---|---|
| **Alineación con baseline inicial** | **100% alineada** con la dirección aprobada (`Spring Boot 3.x`). | Requiere aprobación explícita de cambio de versión mayor (`3.x -> 4.x`). |
| **Soporte OSS de seguridad** | **Finalizado el 30-Jun-2026** (sin nuevos parches OSS gratuitos ante futuros CVEs). | **Activo** (parches comunitarios de seguridad vigentes en 2026–2027+). |
| **Compatibilidad con JasperReports `7.1.1`** | **Nativa y directa (sin fricción):** ambos comparten Jackson 2 (`com.fasterxml.jackson.*`) y Jakarta EE 10. | **Coexistencia posible, pero con riesgo técnico medio:** Jackson 3 (`tools.jackson.*`) y Jackson 2 (`com.fasterxml.jackson.*`) tienen paquetes distintos y pueden coexistir en la JVM, pero requieren gestión explícita de dependencias/exclusiones y validación en `E2`/`E5`. |
| **Compatibilidad con `springdoc-openapi`** | `springdoc-openapi 2.8.x` (maduro y probado en Boot 3.5). | `springdoc-openapi 3.0.x` (más reciente). |
| **Riesgo en Ola 1 (Piloto)** | **Muy bajo** en integración técnica; riesgo a mediano plazo de parches OSS. | **Medio** en integración inicial con JasperReports; mejor postura de seguridad a largo plazo. |

> **Decisión aprobada por el propietario (`DEC-GATE-01: Opción B` — `ADR-011`):**
> - Se adopta **`Spring Boot 4.1.x`** + `springdoc-openapi 3.0.x` (soporte OSS activo, Java 21, Jakarta EE 11).
> - Como control preventivo obligatorio al iniciar `E2`, se ejecutará una prueba de humo Maven validando la coexistencia en classpath de Jackson 3 (Boot 4) + Jackson 2 (JasperReports `7.1.1`), conservando `Spring Boot 3.5.16` solo como contingencia documentada si surgiera un bloqueo insuperable.
> - **Estado:** **Aprobada.**

---

### 2.2 Reportes PDF: JasperReports, OpenPDF y Auditoría de Licencias (`DEC-GATE-02`)

Verificación de arquitectura, coordenadas Maven y cumplimiento legal (eliminación total de riesgo **AGPL**):

| Opción | Artefactos Maven | Motor PDF y Licencia | Ventajas / Riesgos |
|---|---|---|---|
| **Opción A (Recomendada):** **JasperReports `7.1.1` + `jasperreports-openpdf` `7.1.1`** | `net.sf.jasperreports:jasperreports:7.1.1`<br>`net.sf.jasperreports:jasperreports-openpdf:7.1.1`<br>`net.sf.jasperreports:jasperreports-jdt:7.1.1` *(si se compila `.jrxml` en runtime)*<br>`net.sf.jasperreports:jasperreports-fonts:7.1.1` *(o Font Extension propio)* | **OpenPDF 3.x** (`org.openpdf.*`, diseñado para Java 21) — **LGPL-3.0 / MPL-2.0**. **Cero AGPL.** | 1) Como reconstruimos `recibo_egreso.jrxml` y `cuenta_cobro.jrxml` **desde cero**, no hay costo de migración de plantillas v6.<br>2) Elimina Apache Commons Digester (legacy) reemplazándolo por parser XML moderno basado en Jackson.<br>3) OpenPDF 3.x soporta nativamente Java 21 sin código obsoleto de iText 2.1.7. |
| **Opción B:** **JasperReports `7.1.1` + `jasperreports-pdf` `7.1.1`** | `net.sf.jasperreports:jasperreports:7.1.1`<br>`net.sf.jasperreports:jasperreports-pdf:7.1.1` | **OpenPDF 1.x** (`com.lowagie.*`) — **LGPL-2.1+ / MPL-2.0**. **Cero AGPL.** | Alternativa segura dentro de la rama 7.1.1 si se prefiere el módulo clásico de OpenPDF 1.x (muy probado). |
| **Opción C (No recomendada):** **JasperReports `6.21.3`** | `net.sf.jasperreports:jasperreports:6.21.3` | Fork legacy de iText 2.1.7 / OpenPDF — LGPL/MPL. | Rama anterior en mantenimiento; requiere Apache Commons Digester y obliga a migrar todos los JRXML en el futuro al pasar a v7. |

#### Cumplimiento de Licencias (Resumen Legal)
- **Prohibición estricta de AGPL:** Ningún artefacto seleccionado utiliza iText 5+ ni iText 7+ (AGPL). En Etapa `E2`/`E5` se ejecutará `mvn dependency:tree` y verificación de licencias para certificar **0 dependencias AGPL/GPL-sin-excepción**.
- **Obligaciones LGPL-3.0 / MPL-2.0 (JasperReports + OpenPDF):** Al usarse como dependencias JAR enlazadas dinámicamente en un sistema backend interno (sin modificar el código fuente de JasperReports ni OpenPDF), es compatible con aplicaciones comerciales propietarias preservando avisos de copyright/licencia y manteniendo los JARs reemplazables.
- **Fuentes tipográficas portables (Font Extensions):** Reemplazar `Arial` y `Arial Narrow` (propietarias Windows) por **Liberation Sans** (licencia **SIL OFL 1.1**, métricamente equivalente a Arial) o **DejaVu Sans** (licencia permisiva Bitstream Vera), empaquetadas en el proyecto para render idéntico en Windows y Linux.

---

### 2.3 Matriz Consolidada de Versiones y Licencias Recomendadas

| Capa | Tecnología / Artefacto | Versión recomendada | Licencia | Notas de compatibilidad |
|---|---|---|---|---|
| **Runtime Backend** | Java (Oracle JDK / Temurin) | **`21.0.6` LTS** (ya instalado) | LTS / GPLv2+CE (Temurin) | Reapuntar `JAVA_HOME` de JDK 11 a JDK 21 antes de `E2`. |
| **Build Backend** | Apache Maven | **`3.9.9`** (ya instalado) + `mvnw` | Apache 2.0 | Configurar UTF-8 explícito en `pom.xml`. |
| **Framework Backend** | Spring Boot | **`4.1.x`** *(Aprobado `DEC-GATE-01: B`)* | Apache 2.0 | Incluye Spring Security, Data JPA, Validation, Actuator, `ProblemDetail`. Prueba de humo Jackson 3 + JR 7.1.1 en `E2`. |
| **Base de Datos** | PostgreSQL | **`16.3`** (instalado local) / `postgres:16-alpine` (Docker) | PostgreSQL License | `TIMESTAMPTZ` en `America/Bogota`, `NUMERIC(14,2)`, `FOR UPDATE`. |
| **Driver JDBC** | `org.postgresql:postgresql` | Gestionada por Boot (`42.7.x`) | BSD-2-Clause | Compatible con PG 16 y Java 21. |
| **Migraciones BD** | `spring-boot-starter-flyway` + `org.flywaydb:flyway-database-postgresql` | Gestionada por BOM de Spring Boot `4.1.x` (**`12.4.0`**, aprobada `DEC-IMPL-13`) | Apache 2.0 | **Obligatorio** incluir `spring-boot-starter-flyway` (Boot 4) y `flyway-database-postgresql` (Flyway 10+). Alineada con Jackson 3 y PostgreSQL 16. Fuente única: `database/migrations/` (`DEC-GATE-04: A`). |
| **Documentación API** | `springdoc-openapi-starter-webmvc-ui` | **`3.0.x`** *(para Boot `4.1.x`)* | Apache 2.0 | Deshabilitable por perfil en producción. |
| **Reportes PDF** | `net.sf.jasperreports:jasperreports` + `jasperreports-openpdf` | **`7.1.1`** *(Aprobado `DEC-GATE-02: A`)* | LGPL-3.0 / MPL-2.0 | **0 dependencias AGPL**; OpenPDF 3.x + Font Extensions `Liberation Sans` / `Liberation Sans Narrow` (SIL OFL 1.1). |
| **Hashing Claves** | `Argon2PasswordEncoder` (`org.bouncycastle:bcprov-jdk18on`) bajo `DelegatingPasswordEncoder` | Gestionado / MIT *(Aprobado `DEC-GATE-03: A`)* | MIT (`BouncyCastle`) / Apache 2.0 | `Argon2id` (`m=19456 KiB, t=2, p=1, salt=16, hash=32`) sobre `VARCHAR(255)`. |
| **Tests Arquitectura** | `com.tngtech.archunit:archunit-junit5` | **`1.5.1`** | Apache 2.0 | Valida fronteras del monolito modular en `E2`+. |
| **Tests PDF** | `org.apache.pdfbox:pdfbox` (`scope=test`) | **`3.0.8`** | Apache 2.0 | Inspección automatizada de texto, marca `ANULADO` y auditoría en PDFs. |
| **Runtime Frontend** | Node.js / npm | **`26.13.0` Active LTS** / `npm 11.20.0` | MIT | Ya instalado; usar `npm.cmd` o ajustar `ExecutionPolicy` en PowerShell. |
| **UI Framework** | React + React DOM + React Router | **`React 19.x`** (`^19.2`/`19.3`) + `react-router` `^7.x` | MIT | Verificar cero conflictos peer deps al inicializar `E6`. |
| **Build Frontend** | Vite + `@vitejs/plugin-react` + TypeScript | **`Vite 7.x`** (estable conservadora) o **`Vite 8.x`** + `TypeScript 5.x` | MIT / Apache 2.0 | Compatibles con Node 26 LTS (`>=22.12`). Se recomienda **Vite 7.x** o **8.x** alineado con Vitest. |
| **Estilos UI** | Bootstrap 5 + Bootstrap Icons + CSS Tokens | **`bootstrap 5.3.x`** + `bootstrap-icons` | MIT | Sin jQuery; componentes interactivos controlados por estado React + tokens CSS propios. |
| **Tests Frontend** | Vitest + React Testing Library + `jsdom` | **`Vitest 4.x/5.x`** (compatible con la versión de Vite elegida) | MIT | Unitarias, componentes, RBAC visual y a11y. |

---

## 3. Evaluación de Seguridad, Autenticación y Sesión (`ADR-010` — Propuesto)

Las alternativas completas están registradas en `ADR-010` dentro de [decisions.md](../architecture/decisions.md) y revisadas de forma independiente por `qa-security` en [test-plan.md](../qa/test-plan.md). Resumen de decisiones pendientes de tu aprobación:

### 3.1 Transporte de Sesión (`DEC-GATE-03A`)
- **Opción A (Recomendada por Arquitecto y `qa-security`):** **Sesión HTTP stateful en servidor con Cookie `HttpOnly; Secure; SameSite=Lax` + protección CSRF (`CookieCsrfTokenRepository` + `XorCsrfTokenRequestAttributeHandler`)**.
  - *Ventajas:* Inmune a robo de token por XSS (`localStorage` prohibido), **revocación inmediata real** al ejecutar `logout` o desactivar un usuario, soporte nativo y seguro para abrir/descargar PDFs autenticados (`GET /api/v1/egresos/{numero}/pdf`) sin pasar tokens por URL, y simplicidad operativa ideal para un monolito modular.
  - *Trade-off:* Requiere envío del header `X-XSRF-TOKEN` desde el cliente HTTP React (trivial y estándar en Spring Security 6) y cookies `Secure` en HTTPS (en `localhost` desarrollo funciona sobre HTTP con perfil `dev`).
- **Opción B:** **JWT Bearer de vida corta (10–15 min) en memoria de React + Refresh Token en Cookie `HttpOnly` + tabla de sesiones revocadas en BD**.
  - *Ventajas:* Útil si se prevén múltiples microservicios independientes o apps móviles nativas a corto plazo.
  - *Desventajas:* Mayor complejidad sin beneficio en un monolito modular interno; exige revocación en BD igualmente y complica la vista previa de PDFs (obliga a `fetch` -> `Blob URL`).

### 3.2 Algoritmo de Hashing de Contraseñas (`DEC-GATE-03B`)
- **Opción A (Recomendada):** **`Argon2id`** (`Argon2PasswordEncoder` nativo en Spring Security + `org.bouncycastle:bcprov-jdk18on`, licencia MIT; ej. memoria 64 MiB, 3 iteraciones, paralelismo 1). Estándar moderno OWASP (memory-hard frente a GPUs/ASICs).
- **Opción B:** **`BCrypt` (cost 12)**. Nativo en Spring Security sin dependencias adicionales; robusto y ampliamente probado.

### 3.3 Protección contra Fuerza Bruta y Bootstrap Inicial *(Propuesta reforzada con auditoría `qa-security` en `ADR-010`)*
- **Anti-enumeración estricta:** `POST /api/v1/auth/login` retorna **siempre el mismo `401 Unauthorized`** con mensaje genérico (`"Credenciales inválidas"`) ante usuario inexistente, clave incorrecta, usuario inactivo y cuenta temporalmente bloqueada (evitando que `423 Locked` delate cuentas válidas), más verificación contra *dummy hash* para mitigar *timing attacks*.
- **Bloqueo temporal por cuenta + Rate limit por IP:** Tras **5 intentos fallidos consecutivos**, la cuenta se bloquea temporalmente por **15 minutos** (`failed_login_attempts`, `locked_until` en `usuarios`, sin DoS permanente) y se reinicia a `0` tras login exitoso. Adicionalmente, rate limit por IP (`20 intentos / 15 min` → `429 Too Many Requests` + `Retry-After`).
- **Bootstrap del Administrador inicial y cambio obligatorio:** `AdminBootstrapRunner` idempotente (actúa solo si `COUNT(*) = 0` en `usuarios`), leyendo `APP_BOOTSTRAP_ADMIN_*` desde entorno (*fail-fast* si clave `< 12` chars, cero secretos en Git), creando la cuenta con `must_change_password = true`. Se incorpora **`POST /api/v1/auth/change-password`** y guardia backend `403` (`PASSWORD_CHANGE_REQUIRED`) sobre recursos operativos hasta completar el cambio inicial.

---

## 4. Estrategia de Entorno Local y Fuente Única de Migraciones (`DEC-GATE-04`)

### 4.1 Entorno PostgreSQL (`Confirmado por el propietario`)
- **Desarrollo y pruebas locales:** PostgreSQL `16.3` ya instalado en Windows, utilizando dos bases de datos aisladas:
  - `jafethsoft_dev` (desarrollo diario)
  - `jafethsoft_test` (pruebas automatizadas de integración y concurrencia `SELECT ... FOR UPDATE`, limpiables sin afectar `dev`)
- **Portabilidad y CI:** Se mantendrá `docker-compose.yml` en Etapa `E1` como alternativa lista para cualquier máquina con Docker y pipelines CI, sin requerir instalar Docker Desktop ahora.

### 4.2 Ubicación Canónica Única de Migraciones Flyway (`DEC-GATE-04` — Pendiente de confirmación)
Para cumplir la estructura de carpetas del proyecto (`database/` y `backend/`) sin duplicar archivos `.sql`:
- **Opción A (Recomendada):** Almacenar los scripts SQL **únicamente en `database/migrations/`** (propiedad clara de `database-specialist`) y configurar `backend/pom.xml` (`<resources>`) para incluir `../database/migrations` en el classpath bajo `db/migration` durante el build de Maven.
  - *Ventaja:* Respeta exactamente la convención de `AGENTS.md`, una única fuente de verdad y separación limpia de responsabilidades entre `database-specialist` y `backend-java`.
- **Opción B:** Almacenar los scripts SQL únicamente en `backend/src/main/resources/db/migration/` y dejar `database/` solo para documentación/utilidades administrativas (`backup`/`restore`).
  - *Ventaja:* Cero configuración extra en `pom.xml` para empaquetado estándar Spring Boot.

---

## 5. Checklist de Cierre del Gate Técnico (`E0`)

- [x] **`E0.1`:** Documentos de Fase 1 (Ronda 2) y Plan Ola 1 consolidados en Git (`2765de0`, `d6041cd`); `.gitignore` y `.gitattributes` endurecidos (`7b050e9`); `legacy-vbnet/` y `jafeth.mdb` verificados intactos.
- [x] **`E0.2`:** Investigación de versiones, compatibilidad, licencias (0 AGPL) y entorno local (`JAVA_HOME` JDK 11 vs 21, Node 26.13.0 LTS, PG 16.3) completada.
- [x] **`E0.3`:** Alternativas de autenticación, sesión, hashing, fuerza bruta y bootstrap redactadas en `ADR-010` y auditadas por `qa-security`.
- [x] **`E0.4`:** Estrategia de entorno local (PostgreSQL `16.3` nativo + `docker-compose.yml` portable) cerrada según autorización del propietario.
- [x] **`E0.5`:** Contratos pre-código publicados como borrador para revisión:
  - Contrato API Ola 1: [wave1-openapi-contract.md](wave1-openapi-contract.md)
  - Modelo físico PostgreSQL 16: [postgresql-target-model.md](../architecture/postgresql-target-model.md)
  - Mapeo técnico `recibo_egreso.jrxml`: [report-mapping.md](../reports/report-mapping.md)
  - Plan de pruebas y revisión de seguridad: [test-plan.md](../qa/test-plan.md)
- [x] **Cierre de aprobaciones humanas (`DEC-GATE-01: B`, `DEC-GATE-02: A`, `DEC-GATE-03: A`, `DEC-GATE-04: A`) completado el 2026-11-27.**
- [ ] Autorización explícita del propietario para iniciar la implementación de la Etapa `E1`.
