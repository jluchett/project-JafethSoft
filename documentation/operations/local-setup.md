# Guía de Configuración del Entorno Local — JafethSoft Web

**Responsable:** Especialista DevOps e Infraestructura (`devops`)  
**Fecha:** 2026-12-01  
**Etapa:** Ola 1 (Piloto) — Subtarea `E1.1`  
**Estado:** Vigente (alineado con Gate Técnico `E0`, `ADR-010` y `ADR-011`)  

**Documentos vinculados:**
- [phase-2-technical-gate.md](../implementation/phase-2-technical-gate.md)
- [postgresql-target-model.md](../architecture/postgresql-target-model.md)
- [decisions.md](../architecture/decisions.md) (`ADR-008`, `ADR-010`, `ADR-011`)
- [test-plan.md](../qa/test-plan.md) (§2 Aislamiento PostgreSQL 16.3)

> **Reglas inviolables de seguridad y persistencia:**
> 1. **Cero secretos en Git:** Nunca versiones `.env`, contraseñas, tokens ni connection strings reales.
> 2. **Cero operaciones destructivas:** Esta guía no contiene ni autoriza `DROP DATABASE`, `DROP ROLE`, `DROP SCHEMA`, `TRUNCATE` ni `docker compose down -v`.
> 3. **Sistema legado intacto:** `legacy-vbnet/` y `legacy-vbnet/jafeth.mdb` son estrictamente de solo lectura.

---

## 1. Matriz de Requisitos y Stack Aprobado

### 1.1 Toolchain Local Verificado (Windows 11)

| Componente | Versión requerida / verificada | Ubicación en estación Windows 11 | Estado / Acción |
|---|---|---|---|
| **Java JDK** | Oracle JDK **`21.0.6+8-LTS`** | `C:\Program Files\Java\jdk-21` | **Acción obligatoria (§2.1):** Reapuntar `JAVA_HOME` desde JDK 11 (`Amazon Corretto 11.0.23`) hacia JDK 21. |
| **Apache Maven** | **`3.9.9`** (+ `./mvnw.cmd` a partir de `E2`) | `C:\Program Files\Apache\apache-maven-3.9.9` | Fijar codificación **UTF-8** (reemplaza `Cp1252` por defecto de Windows). |
| **Node.js / npm** | **`v26.13.0` Active LTS** / **`npm 11.20.0`** | En `PATH` del sistema | Usar `npm.cmd` en PowerShell o ajustar `ExecutionPolicy` (§2.3). |
| **PostgreSQL** | **`16.3`** nativo (entorno primario local) | `C:\Program Files\PostgreSQL\16\bin\psql.exe` | Servicio `postgresql-x64-16` verificado en ejecución; crear roles y bases aisladas `jafethsoft_dev` y `jafethsoft_test` (§3). |
| **Docker** | Opcional (`postgres:16-alpine`) | No instalado (no requerido localmente) | Alternativa portable y para CI mediante `docker-compose.yml` (§5). |

### 1.2 Stack de Aplicación Aprobado (`ADR-010`, `ADR-011`)

- **Backend:** Java 21 + Spring Boot **`4.1.x`** + Maven + Spring Security (sesión HTTP stateful con Cookie `HttpOnly; Secure; SameSite=Lax` + CSRF + `Argon2id`) + `springdoc-openapi 3.0.x`.
- **Base de Datos y Migraciones:** PostgreSQL **`16.3`** (local) / `postgres:16-alpine` (Docker/CI) + **Flyway `12.x`** (gestionada por BOM de Spring Boot `4.1.3`, **`v12.4.0`**, Apache 2.0; `spring-boot-starter-flyway` + `flyway-database-postgresql`; aprobada en `DEC-IMPL-13`). Fuente única de scripts SQL: **`database/migrations/`** (`DEC-GATE-04: Opción A`).
- **Reportes PDF:** **JasperReports `7.1.1`** + `jasperreports-openpdf:7.1.1` (**OpenPDF 3.x**, 0 dependencias AGPL) + Font Extensions `Liberation Sans` / `Liberation Sans Narrow`.
- **Frontend:** **React 19** + Vite + TypeScript + Bootstrap **5.3** + Vitest / React Testing Library.
- **Zona horaria oficial:** **`America/Bogota`** (`UTC-05:00`) en PostgreSQL, JVM y aplicación.

---

## 2. Configuración del Toolchain en Windows 11

### 2.1 Corregir `JAVA_HOME` (de JDK 11 a Oracle JDK 21) y Forzar UTF-8

En la auditoría de `E0` se detectó que `JAVA_HOME` apuntaba a `C:\Program Files\Amazon Corretto\jdk11.0.23_9`, causando que Maven se ejecutara con Java 11 y `platform encoding: Cp1252`.

#### Opción A — Cambio permanente para el usuario actual (recomendada)

Ejecuta en PowerShell:

```powershell
[Environment]::SetEnvironmentVariable("JAVA_HOME", "C:\Program Files\Java\jdk-21", "User")
[Environment]::SetEnvironmentVariable("JAVA_TOOL_OPTIONS", "-Dfile.encoding=UTF-8 -Duser.timezone=America/Bogota", "User")
```

Asegúrate de que en las **Variables de entorno del usuario** (`Path`), `%JAVA_HOME%\bin` aparezca **antes** que cualquier ruta de JDK 11 (`Amazon Corretto`). Luego **cierra y vuelve a abrir** la terminal de PowerShell.

#### Opción B — Solo para la sesión actual de PowerShell

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$env:JAVA_TOOL_OPTIONS = "-Dfile.encoding=UTF-8 -Duser.timezone=America/Bogota"
```

#### Verificación obligatoria de Java 21 y Maven 3.9.9

```powershell
java -version
mvn.cmd -v
```

Resultado esperado:
- `java -version` reporta **`21.0.6`**.
- `mvn.cmd -v` reporta **Apache Maven `3.9.9`**, **`Java version: 21.0.6`** y ruta `C:\Program Files\Java\jdk-21`.
- Al construir el backend (`E2`+), `backend/pom.xml` además fijará `<project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>`.

---

### 2.2 Apache Maven `3.9.9` y Ubicación Única de Flyway

- Maven está instalado en `C:\Program Files\Apache\apache-maven-3.9.9`.
- Cuando se inicialice `backend/` en `E2`, se incorporará Maven Wrapper (`backend/mvnw.cmd`) para reproducibilidad entre equipos y CI.
- Los scripts SQL de Flyway residen **exclusivamente** en `database/migrations/` (no duplicar en `backend/src/main/resources/db/migration/`).

---

### 2.3 Node.js `v26.13.0` Active LTS y `npm` en PowerShell

`Node v26.13.0` es **Active LTS** (no requiere downgrade). En Windows PowerShell, la `ExecutionPolicy` por defecto bloquea el script `npm.ps1`. Dispones de dos opciones seguras:

1. **Opción recomendada (sin modificar políticas de Windows):** invocar siempre **`npm.cmd`**:
   ```powershell
   node -v
   npm.cmd -v
   ```
2. **Alternativa para sesiones interactivas de PowerShell:** permitir únicamente scripts locales firmados/descargados para el usuario actual:
   ```powershell
   Set-ExecutionPolicy -Scope CurrentUser RemoteSigned
   ```

---

### 2.4 PostgreSQL `16.3` Nativo y Acceso a `psql.exe`

El binario `psql.exe` está en `C:\Program Files\PostgreSQL\16\bin\psql.exe` (fuera de `PATH`).

1. Verifica que el servicio local de PostgreSQL 16 esté en ejecución:
   ```powershell
   Get-Service -Name "postgresql*"
   ```
2. Para usar `psql` en la sesión actual de PowerShell (o agrégalo al `Path` de usuario si lo prefieres):
   ```powershell
   $env:Path = "C:\Program Files\PostgreSQL\16\bin;$env:Path"
   psql --version
   ```
   *(Resultado esperado: `psql (PostgreSQL) 16.3`.)*

---

## 3. Aprovisionamiento No Destructivo de PostgreSQL 16.3 Local

Esta sección debe ser ejecutada **por el propietario** usando su usuario administrador local de PostgreSQL (habitualmente `postgres`). Nunca pases contraseñas en texto plano como argumento de línea de comandos; deja que `psql` la solicite de forma interactiva.

### 3.1 Paso 1 — Verificación Previa No Destructiva

Conéctate a la base administrativa `postgres`:

```powershell
& "C:\Program Files\PostgreSQL\16\bin\psql.exe" -h localhost -p 5432 -U postgres -d postgres
```

Ejecuta primero estas consultas de solo lectura para confirmar el estado actual del servidor:

```sql
-- 1. Confirmar version, codificacion del servidor y zona horaria actual
SELECT version();
SHOW server_encoding;
SHOW timezone;

-- 2. Verificar si ya existen las bases de datos objetivo (esperado: 0 filas en instalacion nueva)
SELECT datname, pg_encoding_to_char(encoding) AS encoding, datcollate, datctype
FROM pg_database
WHERE datname IN ('jafethsoft_dev', 'jafethsoft_test')
ORDER BY datname;

-- 3. Verificar si ya existen los roles aislados (esperado: 0 filas en instalacion nueva)
SELECT rolname, rolcanlogin, rolsuper, rolcreatedb, rolcreaterole
FROM pg_roles
WHERE rolname IN ('jafethsoft_dev_user', 'jafethsoft_test_user')
ORDER BY rolname;
```

> **Alto si ya existen objetos:** Si alguna base o rol ya existe en tu instancia, **NO ejecutes `DROP DATABASE` ni `DROP ROLE`**. Inspecciona primero su contenido y propietario antes de continuar.

---

### 3.2 Paso 2 — Crear Roles Aislados (`dev` y `test`) sin Contraseñas en Historial (`SEC-E1-02`)

Crea primero los roles sin contraseña en la sentencia DDL y asigna luego cada contraseña de forma interactiva con **`\password`** (evita que la clave quede registrada en texto plano en `psql_history` o logs DDL del servidor; usa dos contraseñas distintas de al menos 16 caracteres y guárdalas únicamente en tu archivo local `.env`):

```sql
CREATE ROLE jafethsoft_dev_user
    LOGIN
    NOSUPERUSER
    NOCREATEDB
    NOCREATEROLE
    NOINHERIT
    NOREPLICATION;

CREATE ROLE jafethsoft_test_user
    LOGIN
    NOSUPERUSER
    NOCREATEDB
    NOCREATEROLE
    NOINHERIT
    NOREPLICATION;

-- Asigna contraseñas seguras de forma interactiva (no quedan en historial ni logs DDL):
\password jafethsoft_dev_user
\password jafethsoft_test_user
```

---

### 3.3 Paso 3 — Crear Bases de Datos Aisladas (`UTF8` y `America/Bogota`)

```sql
CREATE DATABASE jafethsoft_dev
    WITH OWNER = jafethsoft_dev_user
         ENCODING = 'UTF8'
         TEMPLATE = template0;

CREATE DATABASE jafethsoft_test
    WITH OWNER = jafethsoft_test_user
         ENCODING = 'UTF8'
         TEMPLATE = template0;

ALTER DATABASE jafethsoft_dev SET timezone TO 'America/Bogota';
ALTER DATABASE jafethsoft_test SET timezone TO 'America/Bogota';
```

*(Nota Windows: `TEMPLATE = template0` garantiza creación en `UTF8` de forma limpia. Si PostgreSQL en Windows solicitara locale explícito, usa el locale UTF-8 instalado en el servidor, por ejemplo `LOCALE_PROVIDER = libc` con el `datcollate` reportado en el Paso 1.)*

---

### 3.4 Paso 4 — Revocar Privilegios Cruzados y Endurecer Aislamiento

Este paso cumple el requisito de seguridad `qa-security` (`test-plan.md` §2): `jafethsoft_test_user` **no puede conectarse ni operar sobre `jafethsoft_dev`**, y viceversa.

```sql
-- Revocar acceso publico por defecto sobre ambas bases
REVOKE ALL ON DATABASE jafethsoft_dev FROM PUBLIC;
REVOKE ALL ON DATABASE jafethsoft_test FROM PUBLIC;

-- Revocar explicitamente privilegios cruzados entre roles
REVOKE ALL ON DATABASE jafethsoft_dev FROM jafethsoft_test_user;
REVOKE ALL ON DATABASE jafethsoft_test FROM jafethsoft_dev_user;

-- Conceder acceso exclusivamente a su rol propietario
GRANT CONNECT, TEMP ON DATABASE jafethsoft_dev TO jafethsoft_dev_user;
GRANT CONNECT, TEMP ON DATABASE jafethsoft_test TO jafethsoft_test_user;

-- Endurecer esquema public en jafethsoft_dev
\c jafethsoft_dev
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT ALL ON SCHEMA public TO jafethsoft_dev_user;

-- Endurecer esquema public en jafethsoft_test
\c jafethsoft_test
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT ALL ON SCHEMA public TO jafethsoft_test_user;

\q
```

---

### 3.5 Paso 5 — Verificar Conectividad y Aislamiento Real

1. **Verificación positiva `dev`:**
   ```powershell
   & "C:\Program Files\PostgreSQL\16\bin\psql.exe" -h localhost -p 5432 -U jafethsoft_dev_user -d jafethsoft_dev -c "SELECT current_database(), current_user, current_setting('TimeZone') AS tz, pg_encoding_to_char(encoding) AS enc FROM pg_database WHERE datname = current_database();"
   ```
   Esperado: `jafethsoft_dev | jafethsoft_dev_user | America/Bogota | UTF8`.

2. **Verificación positiva `test`:**
   ```powershell
   & "C:\Program Files\PostgreSQL\16\bin\psql.exe" -h localhost -p 5432 -U jafethsoft_test_user -d jafethsoft_test -c "SELECT current_database(), current_user, current_setting('TimeZone') AS tz, pg_encoding_to_char(encoding) AS enc FROM pg_database WHERE datname = current_database();"
   ```
   Esperado: `jafethsoft_test | jafethsoft_test_user | America/Bogota | UTF8`.

3. **Verificación negativa de aislamiento (debe ser RECHAZADA):**
   ```powershell
   & "C:\Program Files\PostgreSQL\16\bin\psql.exe" -h localhost -p 5432 -U jafethsoft_test_user -d jafethsoft_dev -c "SELECT 1;"
   ```
   Esperado: error `FATAL: permission denied for database "jafethsoft_dev"`.

4. **Verificación de esquema `V1`/`V2` y batería QA (`TC-DB-01` a `TC-DB-06`, exclusivamente sobre `jafethsoft_test`):**
   ```powershell
   & "C:\Program Files\PostgreSQL\16\bin\psql.exe" -h localhost -p 5432 -U jafethsoft_test_user -d jafethsoft_test -v ON_ERROR_STOP=1 -f database\migrations\V1__init_security_and_company.sql
   & "C:\Program Files\PostgreSQL\16\bin\psql.exe" -h localhost -p 5432 -U jafethsoft_test_user -d jafethsoft_test -v ON_ERROR_STOP=1 -f database\migrations\V2__create_caja_menor.sql
   & "C:\Program Files\PostgreSQL\16\bin\psql.exe" -h localhost -p 5432 -U jafethsoft_test_user -d jafethsoft_test -v ON_ERROR_STOP=1 -f database\tests\e1_verify_tc_db.sql
   ```
   *(Nota: `jafethsoft_dev` se mantiene limpia para que Flyway `12.4.0` ejecute sus migraciones desde cero al iniciar el backend en `E2`.)*

---

## 4. Variables de Entorno, Secretos y Protección de Datos

### 4.1 Crear `.env` Local (Ignorado por Git)

Desde la raíz del repositorio:

```powershell
Copy-Item .env.example .env
```

Edita `.env` con tus contraseñas reales locales (`DB_PASSWORD`, `TEST_DB_PASSWORD`, `APP_BOOTSTRAP_ADMIN_PASSWORD`) y confirma que Git lo ignora:

```powershell
git check-ignore -v .env
```

Resultado esperado: `.gitignore:5:.env    .env`. Si el comando no devuelve coincidencia, **detente** y revisa `.gitignore` antes de continuar.

### 4.2 Cargar `.env` en la Sesión Actual de PowerShell (Sin Imprimir Secretos)

```powershell
Get-Content .env | ForEach-Object {
    $line = $_.Trim()
    if ($line -and -not $line.StartsWith("#") -and $line.Contains("=")) {
        $parts = $line.Split("=", 2)
        [Environment]::SetEnvironmentVariable($parts[0].Trim(), $parts[1].Trim(), "Process")
    }
}
```

### 4.3 Reglas Críticas de Secretos, Bootstrap y Flyway

1. **Bootstrap del Administrador (`ADR-010`):**
   - `APP_BOOTSTRAP_ADMIN_CODE`, `APP_BOOTSTRAP_ADMIN_NAME` y `APP_BOOTSTRAP_ADMIN_PASSWORD` (`>= 12` caracteres obligatorios) solo actúan cuando `usuarios` tiene `0` registros.
   - Si la contraseña tiene menos de 12 caracteres o falta con la tabla vacía, el backend aborta al arranque (*fail-fast*) sin imprimir el valor en logs.
   - El administrador inicial se crea con `must_change_password = true`; tras completar el primer cambio en `POST /api/v1/auth/change-password`, retira `APP_BOOTSTRAP_ADMIN_*` del entorno.
2. **Protección contra `flyway.clean()` accidental (`TC-DB-06`):**
   - `spring.flyway.clean-disabled=true` es **obligatorio** en `application.yml`, `dev` y `prod`.
   - Solo el perfil `test` habilita `clean-disabled=false` junto con una verificación programática que exige que `current_database()` termine en `_test`.
3. **Verificación de integridad del sistema legado (solo lectura):**
   ```powershell
   Get-FileHash .\legacy-vbnet\jafeth.mdb -Algorithm SHA256
   ```
   SHA-256 esperado invariante: `3DF1C372559C7ABFB89CC3F53E7044E7D4E61F9517E08872DA4F31E445147C1B`.

---

## 5. Alternativa Portable con Docker Compose (Otros Equipos y CI)

> **Nota:** En la estación local actual **no** es necesario instalar Docker Desktop. Usa esta sección únicamente en equipos con Docker o runners de CI.

1. Copia `.env.example` a `.env` y asigna contraseñas seguras a **ambas** variables (`DB_PASSWORD` y `TEST_DB_PASSWORD`; ambas se dejan vacías en `.env.example` para activar *fail-fast* si se omite su configuración).
   - **Importante (`QA-E1-04`):** Si usas el perfil `test` en Docker junto con `dev`, cambia obligatoriamente `TEST_DB_PORT=5433` en `.env` para evitar colisión con el puerto `5432` del servicio `postgres`.
   - Si el equipo ya tiene PostgreSQL nativo escuchando en `5432`, configura `DB_PORT=5434` en `.env`.
   - **Nota CI (`QA-E1-05`):** En pipelines CI se recomienda fijar la imagen exacta `postgres:16.3-alpine` (o su digest SHA-256) en lugar del tag flotante `postgres:16-alpine` para reproducibilidad estricta.
2. Levanta únicamente la base de desarrollo (`jafethsoft_dev`):
   ```powershell
   docker compose up -d
   docker compose ps
   ```
3. Levanta desarrollo + base aislada de pruebas (`jafethsoft_test` en puerto `TEST_DB_PORT`):
   ```powershell
   docker compose --profile test up -d
   docker compose --profile test ps
   ```
4. Verifica salud y logs sin exponer secretos:
   ```powershell
   docker compose logs --tail=50 postgres
   ```
5. Para detener los contenedores **conservando los datos persistentes**:
   ```powershell
   docker compose down
   ```
   > **PROHIBIDO:** No ejecutes `docker compose down -v` ni `docker volume rm` sobre datos que deban conservarse.

---

## 6. Matriz de Perfiles y Comandos de Build/Test

### 6.1 Segregación de Perfiles

| Dimensión | `dev` (Desarrollo local) | `test` (Pruebas automatizadas / CI) | `prod` (Producción — referencia) |
|---|---|---|---|
| **Base de datos** | `jafethsoft_dev` (`jafethsoft_dev_user`) | `jafethsoft_test` (`jafethsoft_test_user`) | PostgreSQL dedicado / gestionado |
| **`spring.flyway.clean-disabled`** | **`true`** | `false` (solo si `current_database()` termina en `_test`) | **`true`** |
| **`COOKIE_SECURE`** | `false` (solo `http://localhost`) | `false` (MockMvc / `localhost`) | **`true`** (HTTPS obligatorio) |
| **`OPENAPI_ENABLED` (`springdoc`)** | `true` (`api-docs` y `swagger-ui` habilitados) | `api-docs: true` / `swagger-ui: false` *(fijado en `application-test.yml`, `SEC-E3-03`)* | **`false`** *(ambos literales en `application-prod.yml`)* |
| **Secretos** | `.env` local (ignorado por Git) | `.env` local o secretos efímeros de CI | Gestor de secretos / variables inyectadas en runtime |
| **Logs** | Consola legible (`DEBUG`/`INFO`) | Consola / estructurado (`INFO`) | JSON estructurado a `stdout` (`INFO`/`WARN`/`ERROR`) |

### 6.2 Comandos Reproducibles (a partir de `E2` y `E6`)

- **Backend (`backend/`, a partir de `E2`):**
  ```powershell
  # Compilacion, pruebas unitarias, integracion (contra jafethsoft_test) y ArchUnit
  mvn.cmd -B -ntp clean verify

  # Auditoria del arbol de dependencias (verificacion 0 AGPL)
  mvn.cmd -B -ntp dependency:tree
  ```
  *(Una vez generado el wrapper en `E2`, preferir `.\mvnw.cmd -B -ntp clean verify`.)*

- **Frontend (`frontend/`, a partir de `E6`):**
  ```powershell
  npm.cmd ci
  npm.cmd run lint
  npm.cmd test
  npm.cmd run build
  ```

---

## 7. Solución de Problemas Frecuentes (Windows 11)

| Síntoma | Causa probable | Solución |
|---|---|---|
| `mvn.cmd -v` muestra Java 11 o `Cp1252` | `JAVA_HOME` aún apunta a Amazon Corretto 11 o falta `JAVA_TOOL_OPTIONS` | Reaplicar §2.1, verificar orden en `Path` de usuario y reabrir PowerShell. |
| `npm : No se puede cargar el archivo npm.ps1` | `ExecutionPolicy` de PowerShell bloquea scripts `.ps1` | Usar `npm.cmd` (ej. `npm.cmd run build`) o aplicar `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned`. |
| `psql` no se reconoce como comando | `C:\Program Files\PostgreSQL\16\bin` no está en `PATH` | Invocar `& "C:\Program Files\PostgreSQL\16\bin\psql.exe"` o añadir la ruta a `$env:Path` (§2.4). |
| Error `port is already allocated` al usar Docker | PostgreSQL 16.3 nativo ya ocupa el puerto `5432` | Cambiar `DB_PORT=5434` (y `TEST_DB_PORT=5433`) en `.env` sin detener el PostgreSQL nativo. |
| Error `permission denied for database jafethsoft_dev` en tests | Se intentó correr el perfil `test` apuntando por error a `dev` | Confirmar `TEST_DB_NAME=jafethsoft_test` y `TEST_DB_USER=jafethsoft_test_user` en `.env`. |
| Arranque backend aborta en `AdminBootstrapRunner` | `usuarios` está vacía y falta `APP_BOOTSTRAP_ADMIN_PASSWORD` o tiene `< 12` caracteres | Definir en `.env` una contraseña inicial de al menos 12 caracteres y reiniciar el servicio. |
