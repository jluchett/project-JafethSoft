# Documentación Técnica del Módulo `com.jafethsoft.reporting`

**Responsable:** Especialista Backend Java (`backend-java`) y Especialista de Reportes (`reports-specialist`)  
**Fecha:** 2026-12-10  
**Rama:** `feat/wave1-e5-backend-reporting` (`E5.1`: `84f995f`; `E5.2`: `acd42a7`; `E5.3`: completada y aprobada por auditoría independiente QA `GO` §20 con `345/345` OK en Tomcat `11.0.27` + PostgreSQL `16.3` y `187` deps `0` AGPL)  
**Referencias vinculantes:**
- [decisions.md](../architecture/decisions.md) (`ADR-001`, `ADR-004`, `ADR-008`, `ADR-010`, `ADR-011`)
- [decisions-log.md](decisions-log.md) (`DEC-IMPL-02`, `DEC-IMPL-09`, `DEC-IMPL-13`, `DEC-IMPL-18`)
- [report-mapping.md](../reports/report-mapping.md)
- [wave1-openapi-contract.md](wave1-openapi-contract.md) (§5 y §6)
- [test-plan.md](../qa/test-plan.md) (§1.5, `TC-PDF-01..05`)

---

## 1. Arquitectura de Capas y Fronteras ArchUnit (`ADR-001`, `DEC-IMPL-18`)

El módulo `com.jafethsoft.reporting` genera documentos PDF mediante **JasperReports `7.1.1` + `jasperreports-openpdf:7.1.1` (OpenPDF 3.x)** con desacoplamiento estricto respecto a entidades JPA y a la infraestructura de `treasury` y `auth`:

| Subpaquete | Clases Principales | Restricción de Dependencia (`ModularArchitectureTest` `13/13`) |
|---|---|---|
| `reporting.domain` | `CompanyEmisorConfig`, `CompanyConfigPort`, `ReciboEgresoReportData`, `PdfDocumentResult`, `ReciboEgresoRendererPort`, `ReportGenerationException` | **100 % dominio puro:** cero imports de Spring, JPA, `net.sf.jasperreports.*`, `auth` ni `treasury`. |
| `reporting.application` | `ReciboEgresoPdfService` | Orquesta lectura vía `EgresoService.obtenerPorNumero(long)` (`treasury.application`), `CompanyConfigPort`, `MoneyFormatter` y `Clock` (`America/Bogota`). No mantiene transacciones JDBC abiertas durante el renderizado PDF. |
| `reporting.infrastructure.persistence` | `JdbcCompanyConfigRepository` | Consulta SQL parametrizada de solo lectura sobre la tabla singleton `configuracion_empresa` (`V1`, `0` migraciones nuevas). |
| `reporting.infrastructure.jasper` | `JasperTemplateRegistry`, `WatermarkImageFactory`, `JasperReciboEgresoRenderer` | Compila y cachea `recibo_egreso.jrxml` una sola vez al arranque (*fail-fast*, prohibiendo `<queryString>`), pre-genera y cachea la marca de agua diagonal PNG `ANULADO` con `Liberation Sans Bold` embebida (reutilizable para `ANULADA` en Ola 3) y protege la carga de `logoPath` contra *Path Traversal* (solo `classpath:reports/assets/<archivo>`). |
| `reporting.web` | `ReciboEgresoPdfController`, `ReportingExceptionHandler` | Controlador delgado `GET /api/v1/egresos/{numero}/pdf` con `@PreAuthorize`, `inline`/`attachment`, `filename` construido desde `Long` de dominio y manejo RFC 9457 (`500` con `correlationId`, cero fuga de stack traces ni detalles Jasper). |

### Reglas ArchUnit añadidas en `E5.2` (`ModularArchitectureTest`: `13/13` OK)
- `treasuryShouldNotDependOnReporting`: flujo unidireccional `reporting` → `treasury` (`0` ciclos).
- `reportingShouldNotDependOnAuthOrTreasuryInfrastructureOrWeb`: prohíbe acoplar `reporting` a `auth.infrastructure`, `auth.web`, `treasury.infrastructure` o `treasury.web`.
- `reportingDomainShouldNotDependOnOtherFeatureModulesOrJasper`: pureza estricta de `reporting.domain`.

---

## 2. Endpoint Implementado y Cabeceras de Seguridad (`DEC-IMPL-18`)

| Método y Ruta | Roles (`@PreAuthorize`) | Parámetros | Respuesta Exitosa | Errores RFC 9457 |
|---|---|---|---|---|
| `GET /api/v1/egresos/{numero}/pdf` | `ADMIN`, `ACCOUNTANT`, `SELLER` | `numero` (`Long > 0`), `download` (`boolean`, default `false`) | `200 OK`, `Content-Type: application/pdf`, `Content-Disposition: inline\|attachment; filename="recibo-egreso-{numero}.pdf"` | `400`, `401`, `403`, `404`, `500` |

### Cabeceras de seguridad aplicadas exclusivamente al endpoint PDF (`SecurityConfig.java`)
Mediante `PathPatternRequestMatcher` (`GET /api/v1/egresos/{numero}/pdf`, inmune a *percent-encoding* CWE-436):
- **Endpoint PDF:** `X-Frame-Options: SAMEORIGIN`, `Content-Security-Policy: default-src 'none'; frame-ancestors 'self'`, `Cache-Control: no-store, no-cache, must-revalidate, max-age=0`, `Pragma: no-cache`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`.
- **Resto de la API:** conserva `X-Frame-Options: DENY` sin alteración.

---

## 3. Reglas Funcionales y Antifraude Verificadas

1. **Moneda COP sin decimales (`ADR-008`):** Presentación vía `MoneyFormatter.formatearCopSinDecimales` (`HALF_UP`) sin modificar el `BigDecimal` escala `2` almacenado.
2. **Zona horaria determinista (`America/Bogota`):** Fechas del recibo (`d 'de' MMMM 'de' yyyy`), creación, anulación (`dd/MM/yyyy` y `HH:mm:ss`) e impresión convertidas explícitamente a `TimeConfig.BOGOTA_ZONE`, verificadas con la JVM en `UTC`.
3. **Egresos `ANULADO` (`ADR-004`):** Activan simultáneamente aviso superior **`DOCUMENTO ANULADO`**, marca de agua diagonal **`ANULADO`** en `<background>` (`usingCache="true"`) y bloque **`INFORMACIÓN DE ANULACIÓN`** (`Usuario`, `Fecha`, `Hora`, `Motivo`). Guardia explícita en `ReciboEgresoPdfService` impide emitir un PDF anulado con auditoría incompleta.
4. **Fuente única de plantillas y Font Extensions (`DEC-IMPL-18`):** `reports/templates/recibo_egreso.jrxml` y `reports/fonts/` (`Liberation Sans` v2.1.5 SIL OFL 1.1 + `Liberation Sans Narrow` v1.07.6 GPL-2.0 con Font Exception; `0` AGPL) mapeados por `<resources>` en `backend/pom.xml`.

---

## 4. Cobertura de Pruebas (`E5.1`–`E5.2`)

- **Verificado en `E5.1` (`84f995f`):** `ReciboEgresoTemplateTest` (`3/3` OK).
- **Verificado en `E5.2` (`mvn clean verify` — `BUILD SUCCESS` en `57.552 s`, Oracle JDK `21.0.6`, PostgreSQL `16.3` `jafethsoft_test`: `297/297` Surefire + `43/43` Failsafe = `340/340` OK):**
  - `ReciboEgresoPdfServiceTest` (`4/4` OK — `ACTIVO`/`ANULADO`, `HALF_UP`, determinismo `America/Bogota` con JVM en `UTC`, `configuracion_empresa` faltante, propagación `400`/`404`).
  - `JasperReciboEgresoRendererTest` (`3/3` OK — verificación de los `8` `.ttf` oficiales en classpath, caché de plantilla y marca de agua `ANULADO`/`ANULADA`, protección anti-Path-Traversal en `logoPath`, renderizado literal con `markup="none"`).
  - `ReciboEgresoPdfControllerWebMvcTest` (`4/4` OK — RBAC 3 roles, `inline`/`attachment`, cabeceras `DEC-IMPL-18` `SAMEORIGIN`+`CSP` exclusivas del PDF vs `DENY` en `/csrf`, anónimo `401`, `must_change_password` `403`, errores RFC 9457 `400`/`404`/`500` sin fuga interna).
  - `ModularArchitectureTest` (`13/13` OK — `3` nuevas reglas de frontera para `reporting`).
  - `CompanyConfigPersistenceIT` (`1/1` OK — lectura real de `configuracion_empresa` en PostgreSQL `16.3` `jafethsoft_test`).
- **Verificado en `E5.3` (Gate `E5 → E7/E8`, `2026-12-10` — `mvn clean verify` `BUILD SUCCESS` en `01:03 min`, Tomcat `11.0.27` + PostgreSQL `16.3` `jafethsoft_test`: `297/297` Surefire + `48/48` Failsafe = `345/345` OK):**
  - `ReciboEgresoPdfIT` (`5/5` OK en `4.313 s`, `0` mocks, `0` `Thread.sleep`): RBAC 3 roles + `must_change_password` + CWE-436 `%61pi` + `activo=false` (`401` + `Max-Age=0`) + CSRF + cabeceras `DEC-IMPL-18` (`SAMEORIGIN`+`CSP` solo en PDF vs `DENY` en JSON); PDF `ACTIVO` (`HALF_UP` `1002.50 -> $ 1.003` sin alterar BD, `America/Bogota` con JVM en `UTC`, `100 %` fuentes Liberation embebidas, render visual 150 DPI con `PDFRenderer` sin franja roja); PDF `ANULADO` (franja roja `#B91C1C` `> 5 000` px, marca de agua diagonal `> 5 000` px tintados + XObject, auditoría completa y textos largos UTF-8); negativos/path traversal RFC 9457 sin fuga interna; concurrencia `12` hilos simultáneos (`12/12` `200 OK`).
  - Auditoría fresca de licencias (`THIRD-PARTY.txt` + `dependency-tree.txt`): **`187` artefactos, `0` AGPL, `0` `itext`/`lowagie`**.
  - Dictamen independiente `qa-security` ([security-findings.md](../qa/security-findings.md) §20): **`GO — ETAPA E5 APROBADA PARA CIERRE FORMAL E INTEGRACIÓN`** (`0` hallazgos abiertos; cierre estético final `PD-03` trazado para `E8`).
