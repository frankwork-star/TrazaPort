# Nota de evidencia — Escaneo de seguridad OWASP ZAP (T-094 / T-102)

**Proyecto:** TrazaPort (MVP de trazabilidad de carga para recinto de depósito aduanero)
**Asignatura:** Programación Segura — AIEP San Antonio
**Fecha de los escaneos:** 30 de noviembre de 2026
**Herramienta:** OWASP ZAP 2.17.1 (imagen `ghcr.io/zaproxy/zaproxy:stable`), script `zap-baseline.py`
**Tipo de escaneo:** baseline (pasivo: observa las respuestas, no ataca ni modifica datos)
**Objetivo:** API del backend en entorno local de pruebas, `http://host.docker.internal:8080` (sistema propio del autor)

## 1. Qué se hizo
Se levantó el backend en local con su configuración de pruebas y se ejecutó ZAP en modo baseline apuntando a `/api/v1/health`. El baseline revisa cabeceras de seguridad, cookies, política de caché y fugas de información en las respuestas que recorre. Se hicieron dos escaneos: uno inicial y otro después de corregir el único hallazgo de riesgo bajo.

Comando utilizado (desde la raíz del repositorio):

```
docker run --rm -v "$(pwd -W)/docs/seguridad/zap:/zap/wrk:rw" \
  -t ghcr.io/zaproxy/zaproxy:stable zap-baseline.py \
  -t http://host.docker.internal:8080/api/v1/health -r zap-informe.html -I
```

## 2. Resultados

| Riesgo | Escaneo 1 (06:32 UTC) | Escaneo 2 (06:41 UTC, tras la corrección) |
|---|---|---|
| Alto | 0 | 0 |
| Medio | 0 | 0 |
| Bajo | 1 | 0 |
| Informativo | 1 | 1 |
| Falsos positivos | 0 | 0 |

Criterio de aceptación del plan: **0 hallazgos de riesgo alto antes de la demo. Se cumple** (0 altos y 0 medios en ambos escaneos).

## 3. Hallazgos y decisión

| # | Alerta (ID de plugin) | Riesgo | Decisión | Detalle |
|---|---|---|---|---|
| 1 | Cross-Origin-Resource-Policy Header Missing or Invalid (90004) | Bajo | **Corregido** | Las respuestas no incluían la cabecera `Cross-Origin-Resource-Policy`. Se configuró en `SecurityConfig` con el valor `same-origin`, para que otros sitios no puedan incrustar las respuestas de la API como recurso. No afecta al frontend, que consume la API mediante solicitudes CORS. El escaneo 2 ya no reporta la alerta. |
| 2 | Non-Storable Content (10049) | Informativo | **Aceptado** | Las respuestas llevan `Cache-Control: no-store`. Es intencional: la API devuelve datos autenticados y de negocio (cargas, clientes, usuarios) que no deben guardarse en cachés compartidas ni de proxy. ZAP lo señala solo como oportunidad de rendimiento. No se modifica. |

## 4. Alcance y limitaciones
- El baseline es **pasivo**: no prueba inyecciones ni lógica de autenticación o autorización. Esa parte se cubre con las pruebas automáticas del proyecto (`IntegracionApiTest`: 401 sin token, 403 por rol, aislamiento entre clientes RN-16, límite de intentos de login y cabeceras/errores) y con el escaneo de dependencias (OWASP Dependency-Check y Dependabot).
- Se recorrieron 6 endpoints; el 75 % de las respuestas fue 4xx (rutas inexistentes como `robots.txt` y `sitemap.xml`, o que exigen autenticación), comportamiento esperado.
- El escaneo se hizo sobre el entorno local, donde las cookies no llevan el atributo `Secure` (`COOKIE_SECURE=false`). En producción (Render) se configura `COOKIE_SECURE=true`.
- Pendiente de repetir contra el despliegue en Render mediante el flujo `seguridad` de GitHub Actions (variable de repositorio `ZAP_TARGET_URL`).

## 5. Conclusión
La API no presenta hallazgos de riesgo alto ni medio en el escaneo baseline. El único hallazgo de riesgo bajo fue corregido y verificado con un segundo escaneo; el hallazgo informativo restante es una decisión de diseño deliberada. Se cumple el criterio del plan para la demo.

## 6. Evidencia adjunta
- `docs/seguridad/zap/zap-informe.html` — informe del escaneo 1 (con la alerta baja).
- `docs/seguridad/zap/zap-informe-2.html` — informe del escaneo 2 (tras la corrección). *Si el archivo conserva el nombre `zap-informe.html`, renómbralo antes de generar el segundo para no sobrescribir el primero.*
- Captura del resumen de alertas de cada informe.

Referencias: OWASP ZAP baseline (https://www.zaproxy.org/docs/docker/baseline-scan/); alerta 90004 (https://www.zaproxy.org/docs/alerts/90004/); alerta 10049 (https://www.zaproxy.org/docs/alerts/10049/).
