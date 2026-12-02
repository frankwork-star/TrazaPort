# Evidencia T-102: análisis con Snyk (complemento de OWASP ZAP)

Fecha: 1-12-2026. Rama `feature/snyk`, PR #46, commit `dff905c`.

## 1. Objetivo y alcance

OWASP ZAP prueba la aplicación en ejecución (DAST). Snyk revisa lo que ZAP no ve: las dependencias declaradas (SCA) y el código fuente (SAST). Se integró en GitHub Actions (`.github/workflows/snyk.yml`) y corre en cada pull request y push a `develop` y `main`, y una vez por semana (lunes 06:00 UTC).

| Análisis | Comando | Alcance |
|---|---|---|
| Dependencias del backend | `snyk test --severity-threshold=high` | `backend/pom.xml` (111 dependencias) |
| Dependencias del frontend | `snyk test --severity-threshold=high` | `frontend/package-lock.json` (14 dependencias de producción) |
| Código fuente | `snyk code test --severity-threshold=high` | Todo el repositorio |

Los resultados se suben a GitHub (pestaña *Security* → *Code scanning*) en formato SARIF. El flujo falla si hay hallazgos de severidad alta o crítica sin resolver.

## 2. Primer escaneo (antes de corregir)

El backend tenía **16 hallazgos abiertos: 8 críticos y 8 altos**.

| Dependencia | Versión | Hallazgos | Ejemplos |
|---|---|---|---|
| PostgreSQL JDBC | 42.7.14 | 7 | Inyección SQL (3 críticas, 1 alta), `Failing Open`, `Replay Attack`, neutralización de byte nulo |
| Spring Security | 7.1.2 | 3 | Suplantación de usuario, `Eval Injection`, rutas no canónicas en decisiones de autorización |
| Spring Framework / Boot | 7.0.10 / 4.1.2 | 4 | Recursos sin límite, validación antes de canonicalizar, archivo temporal inseguro, limpieza ante excepción |
| Jackson (vía Flyway) | 3.1.7 | 1 | Deserialización de datos no confiables |
| `jaxb-core` (vía Hibernate) | 4.0.9 | 1 | XXE (sin versión corregida) |

## 3. Correcciones aplicadas

| Cambio | Antes | Después |
|---|---|---|
| Spring Boot (`spring-boot-starter-parent`) | 4.1.2 | 4.1.3 |
| Spring Security | 7.1.2 | 7.1.3 |
| Hibernate | 7.4.13 | 7.4.15 |
| Jackson (transitiva de Flyway) | 3.1.7 | 3.1.8 |
| PostgreSQL JDBC (`<postgresql.version>` en `pom.xml`) | 42.7.14 | 42.7.15 |

El cambio de Spring Boot es un parche del mismo número menor. Con él bajaron los hallazgos de 16 a 8. La actualización de PostgreSQL JDBC cerró los 7 restantes, salvo el de `jaxb-core`. No hizo falta actualizar Flyway.

Después de cada cambio se ejecutaron las pruebas: el CI del PR (backend y frontend) quedó en verde.

## 4. Hallazgo aceptado: XXE en `jaxb-core`

- **Origen:** dependencia transitiva de Hibernate (`jaxb-runtime` 4.0.9). Snyk indica que no existe versión corregida.
- **Condición de explotación:** requiere que la aplicación procese XML no confiable con JAXB.
- **Evaluación:** el importador de manifiestos de TrazaPort lee archivos CSV, no XML. Una búsqueda en `backend/src` de `jaxb`, `javax.xml`, `jakarta.xml`, `DocumentBuilder`, `SAXParser`, `XMLInputFactory` y `Unmarshaller` descarta el uso de procesamiento XML propio.
- **Decisión:** se ignora en `backend/.snyk` con motivo documentado y vencimiento el 1-3-2027, para reevaluarlo cuando salga una versión corregida.
- **GitHub:** la alerta de *Code scanning* asociada se cierra al analizarse `develop`. Si sigue abierta, se descarta con la razón *Won't fix* y el mismo comentario.

## 5. Resultado final

| Análisis | Resultado |
|---|---|
| Backend (Maven) | 111 dependencias, **0 hallazgos abiertos** (1 ignorado: alta, XXE `jaxb-core`) |
| Frontend (npm) | 14 dependencias, **0 hallazgos** |
| Código fuente (Snyk Code) | **0 hallazgos** de severidad alta o crítica |
| CI (backend y frontend) | Verde |

## 6. Comparación con OWASP ZAP

| | OWASP ZAP | Snyk |
|---|---|---|
| Tipo | DAST, prueba la app desplegada | SCA y SAST, revisa dependencias y código |
| Qué encontró | Cabecera `Cross-Origin-Resource-Policy` ausente (corregida) | 16 vulnerabilidades en dependencias del backend (corregidas o evaluadas) |
| Qué no ve | Vulnerabilidades en librerías que no se ejercitan en las rutas probadas | Errores de configuración y cabeceras en tiempo de ejecución |

Usar ambas cubre los dos planos: el comportamiento de la aplicación y la cadena de suministro de software.

## 7. Limitaciones

- Se aplicó el umbral `--severity-threshold=high`; los hallazgos de severidad media o baja no se muestran en el flujo.
- `snyk test` sobre npm analiza solo dependencias de producción (14). Las de desarrollo (herramientas de build y test) no se incluyen, salvo que se agregue `--dev`.
- Snyk Code analiza el código estático; no reemplaza una revisión manual ni las pruebas de ZAP.
- La base de vulnerabilidades cambia a diario; por eso el escaneo semanal programado.

## 8. Evidencias adjuntas

- Log del primer escaneo (16 hallazgos): `docs/evidencias/snyk-antes.txt`
- Captura del workflow *Snyk* en verde.
- Captura de *Code scanning* con Snyk Open Source y SnykCode.
- Log final del backend con 0 abiertos y 1 ignorado.
