# Gate Técnico de Fase 2 — Validación de Versiones, Licencias, Seguridad y Entorno

**Coordinador:** Arquitecto Principal (`migration-architect`)  
**Fecha de creación:** 2026-11-27  
**Estado:** **ABIERTO — PENDIENTE DE EJECUCIÓN Y APROBACIÓN PREVIA AL CÓDIGO (ETAPA `E0`)**

> **Regla de gobierno:** No se creará `backend/pom.xml`, `frontend/package.json`, migraciones SQL ni plantillas `.jrxml` hasta completar todas las validaciones de este Gate y contar con la aprobación explícita del propietario.

---

## 1. Diagnóstico del Entorno Local Observado (2026-11-27)

Verificación en modo solo lectura sobre la estación de desarrollo actual:

| Componente | Estado en estación local | Detalle verificado | Acción requerida en Gate `E0` |
|---|---|---|---|
| **Java JDK** | **Instalado** | Oracle JDK `21.0.6+8-LTS` (`C:\Program Files\Java\jdk-21`) | Confirmar compatibilidad LTS con Spring Boot 3.x y Maven 3.9.9. |
| **Apache Maven** | **Instalado** | `3.9.9` (`C:\Program Files\Apache\apache-maven-3.9.9`) | Confirmar inclusión de Maven Wrapper (`mvnw`) para portabilidad. |
| **Node.js / npm** | **Instalado (con alerta)** | Node **`v26.13.0`**; PowerShell bloquea `npm.ps1` por `ExecutionPolicy` (`UnauthorizedAccess`). | **Crítico:** Validar compatibilidad de Vite/TypeScript/Bootstrap/Vitest en Node `v26.13.0` (o recomendar fijar Node 22 LTS vía `.nvmrc`) y documentar uso de `npm.cmd` o ajuste de política `RemoteSigned` para usuario actual. |
| **PostgreSQL** | **Instalado localmente** | PostgreSQL **`16.3`** (`C:\Program Files\PostgreSQL\16\bin\psql.exe`, no está en `PATH`). | Confirmar servicio activo/credenciales locales de desarrollo y bases dedicadas (`jafethsoft_dev`, `jafethsoft_test`). |
| **Docker** | **No encontrado** | `docker` no existe en `PATH` ni en `C:\Program Files\Docker`. | **Crítico:** Definir si se instalará Docker Desktop/Engine para `docker-compose.yml` y Testcontainers, o si el entorno local usará PostgreSQL 16.3 nativo manteniendo `docker-compose.yml` para entornos portables y CI. |
| **`.gitignore`** | **Incompleto** | Solo contiene `/legacy-vbnet`. | Endurecer en `E0.1` antes de cualquier código (`target/`, `node_modules/`, `dist/`, `.env*`, logs, IDE). |
| **Integridad `jafeth.mdb`** | **Verificada** | SHA-256 `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`. | Mantener solo lectura durante toda la migración. |

---

## 2. Matriz de Decisiones Técnicas a Resolver en el Gate (`E0`)

### 2.1 Stack Backend (Java 21 + Spring Boot 3.x + Maven)

| Ítem | Decisión técnica a validar en `E0.2` | Puntos críticos a comprobar | Estado |
|---|---|---|---|
| **Spring Boot 3.x** | Seleccionar versión estable vigente compatible con Java 21 (ej. línea `3.4.x` o `3.5.x`). | Soporte activo de seguridad OSS, compatibilidad con Spring Security 6, `ProblemDetail` nativo y Flyway. | **Pendiente** |
| **PostgreSQL + Flyway** | Validar versión exacta de `postgresql` JDBC y `flyway-core` + **`flyway-database-postgresql`**. | Desde Flyway 10+, el soporte de PostgreSQL requiere obligatoriamente el módulo `flyway-database-postgresql`; validar compatibilidad exacta con PostgreSQL 16.3. | **Pendiente** |
| **Ubicación de migraciones Flyway** | Definir ubicación canónica única entre `database/migrations/` y `backend/src/main/resources/db/migration/` (o mapeo Maven resource desde `database/migrations/`). | Evitar duplicación de scripts SQL entre `database/` y `backend/`. | **Pendiente** |
| **OpenAPI (`springdoc-openapi`)** | Confirmar versión compatible con la versión exacta de Spring Boot 3.x elegida. | Deshabilitable por perfil en producción; licencia Apache 2.0. | **Pendiente** |
| **Pruebas arquitectura y BD** | Validar `ArchUnit`, JUnit 5, Mockito y estrategia de pruebas de integración con PostgreSQL real (Testcontainers vs PostgreSQL local 16.3). | Sin H2 en modo compatibilidad falsa para pruebas de `SELECT FOR UPDATE`, `CHECK` ni `TIMESTAMPTZ`. | **Pendiente** |

---

### 2.2 Reportes: JasperReports, OpenPDF y Fuentes (Alto Riesgo Técnico/Legal)

| Ítem | Riesgo / Cuestión a resolver en `E0.2` | Opciones y Criterios de Evaluación | Estado |
|---|---|---|---|
| **Versión de JasperReports (`6.21.x` vs `7.0.x`)** | JasperReports `7.0+` introdujo cambios mayores: formato JRXML refactorizado, modularización en artefactos separados (`jasperreports-pdf`, `jasperreports-fonts`) y cambios en exportadores/dependencias. | Evaluar estabilidad, documentación, compatibilidad con Java 21 + Spring Boot 3.x + Maven Central y disponibilidad de herramientas de diseño (Jaspersoft Studio) antes de fijar `6.21.x` o `7.0.x`. | **Pendiente** |
| **Motor PDF y Licencias (OpenPDF vs iText AGPL)** | **Riesgo legal crítico:** versiones antiguas o transitivas de iText `5.x`/`7.x` usan licencia **AGPL**, incompatible con despliegues comerciales cerrados sin licencia paga. | Verificar el árbol completo de dependencias Maven (`mvn dependency:tree` en validación) garantizando **OpenPDF** (`com.github.librepdf:openpdf`, LGPL/MPL) o artefacto aprobado libre de **AGPL**, documentando obligaciones de licencia (LGPL v3 / MPL 2.0). | **Pendiente** |
| **Font Extensions Portables** | `rpt_egreso.rpt` usa `Arial` y `Arial Narrow` (fuentes propietarias Windows ausentes en Linux). | Seleccionar familia tipográfica libre (ej. **Liberation Sans** / **Carlito** / **Arimo** / **DejaVu Sans**, licencias SIL OFL o Apache 2.0) empaquetada como Font Extension de JasperReports para render idéntico en Windows y Linux. | **Pendiente** |

---

### 2.3 Autenticación, Transporte de Sesión y Seguridad (`ADR-010`)

| Ítem | Opciones a evaluar en `E0.3` | Criterios de decisión | Estado |
|---|---|---|---|
| **Transporte de sesión** | **Opción A (Recomendada a evaluar):** Sesión/Cookie `HttpOnly + Secure + SameSite=Lax/Strict` (con protección CSRF CookieCsrfTokenRepository y revocación inmediata en logout/anulación de usuario).<br>**Opción B:** `JWT Bearer` de vida corta en memoria + Refresh Token en cookie `HttpOnly` (con estrategia de revocación/blacklist). | Menor exposición ante XSS (prohibido guardar JWT en `localStorage`), facilidad para abrir/descargar PDFs autenticados (`GET /api/v1/egresos/{numero}/pdf`), revocación inmediata en `POST /api/v1/auth/logout`, y simplicidad operativa en monolito modular. | **Pendiente (`ADR-010`)** |
| **Hashing de contraseñas** | **BCrypt** (`strength >= 12`, incluido nativamente en Spring Security) vs **Argon2id** (requiere `org.bouncycastle:bcprov-jdk18on`). | Evaluar resistencia criptográfica, latencia en hardware destino y dependencia adicional. | **Pendiente (`ADR-010`)** |
| **Protección contra fuerza bruta** | Bloqueo temporal por cuenta en BD (`failed_login_attempts`, `locked_until`, ej. 5 intentos -> bloqueo 15 min) + rate limiting por IP/endpoint de login. | Evitar denegación de servicio permanente y enumeración de usuarios; mensajes de error genéricos `401`. | **Pendiente (`ADR-010`)** |
| **Bootstrap de Administrador inicial** | `ApplicationRunner` idempotente que solo actúa si `usuarios` está vacía, leyendo `APP_BOOTSTRAP_ADMIN_CODE`, `APP_BOOTSTRAP_ADMIN_NAME`, `APP_BOOTSTRAP_ADMIN_PASSWORD` desde entorno, marcando `must_change_password = true`. | Cero contraseñas en código fuente, `.yml` versionados o scripts SQL de Git. | **Pendiente (`ADR-010`)** |

---

### 2.4 Stack Frontend (React + Vite + TypeScript + Bootstrap 5)

| Ítem | Decisión técnica a validar en `E0.2` | Puntos críticos a comprobar | Estado |
|---|---|---|---|
| **React (`18.3.x` vs `19.x`) + Vite + TypeScript** | Confirmar combinación estable LTS/compatible con React Router, Testing Library y Bootstrap 5. | Evitar conflictos de peer dependencies con librerías de testing o routing. | **Pendiente** |
| **Bootstrap 5 + Sistema Visual Propio** | Bootstrap `5.3.x` (MIT) + CSS custom properties (tokens) sin dependencias pesadas de jQuery ni frameworks redundantes. | Garantizar accesibilidad WCAG 2.2 AA, diseño responsivo y personalización limpia de paleta/logo cuando se entreguen insumos. | **Pendiente** |
| **Entorno Node.js (`v26.13.0` local)** | Verificar compatibilidad de Vite, TypeScript, ESLint y Vitest con Node 26, y política PowerShell de `npm`. | Documentar versión mínima/recomendada en `engines` y `local-setup.md`. | **Pendiente** |

---

## 3. Checklist de Cierre del Gate Técnico (`E0`)

Para autorizar el paso a la **Etapa 1 (`E1`)**, deben cumplirse todos los puntos:

- [ ] `E0.1`: Repositorio Git limpio (Ronda 2 consolidada) y `.gitignore` / `.gitattributes` endurecidos.
- [ ] `E0.2`: Tabla final de versiones exactas y licencias (Backend, BD, JasperReports/OpenPDF, Fuentes, Frontend) validada sin licencias restrictivas/AGPL.
- [ ] `E0.3`: `ADR-010` (transporte de sesión, hashing, fuerza bruta, bootstrap admin) documentado y aprobado.
- [ ] `E0.4`: Estrategia de entorno local (Docker vs PostgreSQL 16.3 nativo + Node/npm) verificada y documentada.
- [ ] `E0.5`: Contrato OpenAPI de Ola 1, modelo físico PostgreSQL y mapeo `recibo_egreso.jrxml` publicados y revisados por los especialistas.
- [ ] Aprobación humana explícita del propietario para iniciar la codificación de la Etapa 1.
