# Nota de evidencia — Escaneo de seguridad OWASP ZAP (T-094 / T-102)

**Proyecto:** TrazaPort (MVP de trazabilidad de carga para recinto de depósito aduanero)
**Asignatura:** Programación Segura — AIEP San Antonio
**Fechas de los escaneos:** 30 de noviembre y 1 de diciembre de 2026
**Herramienta:** OWASP ZAP 2.17.1 (imagen `ghcr.io/zaproxy/zaproxy:stable`), script `zap-baseline.py`
**Tipo de escaneo:** baseline (pasivo: observa las respuestas, no ataca ni modifica datos)
**Objetivos:** (1) backend en entorno local, `http://host.docker.internal:8080`; (2) backend en producción, `https://trazaport.onrender.com`. Ambos son sistemas propios del autor.

## 1. Qué se hizo
Se ejecutó ZAP en modo baseline sobre `/api/v1/health`. El baseline revisa cabeceras de seguridad, cookies, política de caché y fugas de información en las respuestas que recorre. Se hicieron tres escaneos: uno inicial local, uno local tras corregir el único hallazgo de riesgo bajo y uno final contra el despliegue en Render con la corrección ya publicada.

Comandos (desde la raíz del repositorio):

```
# Local
docker run --rm -v "$(pwd -W)/docs/seguridad/zap:/zap/wrk:rw" \
  -t ghcr.io/zaproxy/zaproxy:stable zap-baseline.py \
  -t http://host.docker.internal:8080/api/v1/health -r zap-informe.html -I

# Producción (Render)
docker run --rm -v "$(pwd -W)/docs/seguridad/zap:/zap/wrk:rw" \
  -t ghcr.io/zaproxy/zaproxy:stable zap-baseline.py \
  -t https://trazaport.onrender.com/api/v1/health -r zap-informe-render.html -I
```

## 2. Resultados

| Riesgo | Escaneo 1 (local, antes) | Escaneo 2 (local, tras la corrección) | Escaneo 3 (Render, producción) |
|---|---|---|---|
| Alto | 0 | 0 | 0 |
| Medio | 0 | 0 | 0 |
| Bajo | 1 | 0 | 0 |
| Informativo | 1 | 1 | 1 |
| Falsos positivos | 0 | 0 | 0 |

Criterio de aceptación del plan: **0 hallazgos de riesgo alto antes de la demo. Se cumple** en los tres escaneos, incluido el entorno de producción.

## 3. Hallazgos y decisión

| # | Alerta (ID de plugin) | Riesgo | Decisión | Detalle |
|---|---|---|---|---|
| 1 | Cross-Origin-Resource-Policy Header Missing or Invalid (90004) | Bajo | **Corregido** | Las respuestas no incluían la cabecera `Cross-Origin-Resource-Policy`. Se configuró en `SecurityConfig` con el valor `same-origin`, para que otros sitios no puedan incrustar las respuestas de la API como recurso. No afecta al frontend, que consume la API mediante solicitudes CORS. Los escaneos 2 y 3 ya no reportan la alerta. |
| 2 | Non-Storable Content (10049) | Informativo | **Aceptado** | Las respuestas llevan `Cache-Control: no-store`. Es intencional: la API devuelve datos autenticados y de negocio (cargas, clientes, usuarios) que no deben guardarse en cachés compartidas ni de proxy. ZAP lo señala solo como oportunidad de rendimiento. No se modifica. |

### Incidente detectado y resuelto durante la corrección
Al aplicar la corrección del hallazgo 1, una edición manual de `SecurityConfig` eliminó por error las dos líneas que registran el filtro de autenticación JWT y el filtro de límite de intentos de login. La suite de pruebas de integración lo detectó antes de publicar: 52 pruebas fallaron con `401 No autenticado`. El código se restauró, se mantuvo la cabecera y se agregó una aserción de la cabecera `Cross-Origin-Resource-Policy` en `IntegracionApiTest` para proteger la configuración ante futuros cambios. Nunca llegó a producción.

## 4. Verificaciones adicionales sobre producción (Render)
Además del escaneo, se comprobó manualmente con `curl` sobre `https://trazaport.onrender.com`:
- `/api/v1/health` responde `200` con cabeceras `Strict-Transport-Security`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Content-Security-Policy` restrictiva, `Referrer-Policy: no-referrer` y `Cache-Control: no-store`; sin versión de servidor ni `X-Powered-By`.
- `/actuator`, `/actuator/env` y `/v3/api-docs` responden `404`; `/api/v1/clientes` sin token responde `401`.
- CORS: un origen ajeno recibe `403 Invalid CORS request`; el origen del frontend (Vercel) recibe `Access-Control-Allow-Origin` con su URL exacta, con credenciales permitidas.
- Login: devuelve la cookie del refresh token con `HttpOnly`, `Secure` y `SameSite=Strict`, con ruta restringida a `/api/v1/auth`.

## 5. Alcance y limitaciones
- El baseline es **pasivo**: no prueba inyecciones ni lógica de autenticación o autorización. Esa parte se cubre con las pruebas automáticas del proyecto (`IntegracionApiTest`: 401 sin token, 403 por rol, aislamiento entre clientes RN-16, límite de intentos de login, cabeceras y errores genéricos) y con el escaneo de dependencias (OWASP Dependency-Check y Dependabot).
- Se recorrieron 6 endpoints; el 75 % de las respuestas fue 4xx (rutas inexistentes como `robots.txt` y `sitemap.xml`, o que exigen autenticación), comportamiento esperado.
- ZAP marcó como lentas el 100 % de las respuestas del escaneo en Render, atribuible a la latencia de la red y al plan gratuito del servicio (arranque en frío); es un dato informativo, no un hallazgo.
- Los escaneos cubren solo el backend. El frontend en Vercel no se escaneó.

## 6. Conclusión
La API, tanto en local como en producción, no presenta hallazgos de riesgo alto, medio ni bajo en el escaneo baseline. El único hallazgo de riesgo bajo fue corregido y verificado en dos escaneos posteriores; el hallazgo informativo restante es una decisión de diseño deliberada. Se cumple el criterio del plan para la demo.

## 7. Evidencia adjunta
- `docs/seguridad/zap/zap-informe.html` — escaneo 1 (local, con la alerta baja). *Si el archivo fue sobrescrito por el segundo escaneo, guardar este informe con otro nombre.*
- `docs/seguridad/zap/zap-informe-2.html` — escaneo 2 (local, tras la corrección).
- `docs/seguridad/zap/zap-informe-render.html` — escaneo 3 (producción, Render, 1-12-2026).
- Captura del resumen de alertas de cada informe.

Referencias: OWASP ZAP baseline (https://www.zaproxy.org/docs/docker/baseline-scan/); alerta 90004 (https://www.zaproxy.org/docs/alerts/90004/); alerta 10049 (https://www.zaproxy.org/docs/alerts/10049/).
