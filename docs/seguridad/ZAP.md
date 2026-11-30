# T-094 — Escaneo OWASP ZAP (baseline)

El baseline es un escaneo **pasivo** (no ataca): revisa cabeceras, cookies y fugas de información.
Ejecútalo SOLO contra tu propio entorno de pruebas.

## Con Docker (local)
1. Levanta el backend (`mvn spring-boot:run`, con las variables de entorno cargadas).
2. Ejecuta (Git Bash, en la raíz del repo):
   ```
   mkdir -p docs/seguridad/zap && docker run --rm -v "$(pwd)/docs/seguridad/zap:/zap/wrk:rw" \
     -t ghcr.io/zaproxy/zaproxy:stable zap-baseline.py \
     -t http://host.docker.internal:8080/api/v1/health -r zap-informe.html -I
   ```
   (`-I` evita que un aviso haga fallar el comando; revisa el informe igualmente.)
3. Abre `docs/seguridad/zap/zap-informe.html`. Guarda ese informe como evidencia (T-102).

## Cómo interpretar
| Hallazgo típico | Qué hacer |
|---|---|
| Falta cabecera (CSP, X-Frame…) | Ya están en `SecurityConfig`; si aparece, revisa que el escaneo no sea contra otra URL. |
| Cookie sin `Secure` | En local `COOKIE_SECURE=false` es esperado; en Render debe ser `true`. |
| Fuga de versión en cabecera `Server` | Anótalo como riesgo bajo aceptado o desactiva con `server.server-header=` vacío. |
| Cualquier "Alto" | Se corrige antes de la demo (criterio del plan: 0 altos). |

## Escaneo contra Render
Define la variable de repositorio `ZAP_TARGET_URL` (URL pública del backend) y ejecuta el flujo
`seguridad` a mano desde la pestaña Actions: el job `zap-baseline` guarda el informe.
