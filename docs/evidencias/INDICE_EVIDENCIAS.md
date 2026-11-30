# Índice de evidencias para el documento — T-102

Para cerrar cada marca `[COMPLETAR]` del documento principal. Guarda los archivos en `docs/evidencias/` (imágenes) con el nombre indicado.

| # | Evidencia | Cómo obtenerla | Archivo sugerido | ✔ |
|---|---|---|---|---|
| 1 | Modelo de amenazas (Threat Dragon) | Abre el modelo en Threat Dragon → *Export JSON* y captura el diagrama con sus amenazas y mitigaciones. | `threat-model.json`, `threat-model.png` | ☐ |
| 2 | BPMN de los procesos (recepción, despacho con doble control) | Exporta desde bpmn.io/Camunda Modeler a PNG y `.bpmn`. | `bpmn-recepcion.png`, `bpmn-despacho.png` | ☐ |
| 3 | UML (casos de uso, clases/secuencia) | Exporta desde tu herramienta (draw.io, PlantUML) a PNG. | `uml-*.png` | ☐ |
| 4 | DER | `docs/evidencias/DER.md` ya está generado desde las migraciones V1–V5: ábrelo en GitHub y captura, o exporta desde mermaid.live. | `DER.png` | ☐ |
| 5 | CI/CD | GitHub → *Actions*: captura el workflow `ci` en verde (backend y frontend) y el workflow `seguridad`. Incluye un PR con los checks. | `ci-verde.png`, `seguridad.png` | ☐ |
| 6 | Cobertura de pruebas | `backend/target/site/jacoco/index.html` tras `mvn clean verify`. | `jacoco.png` | ☐ |
| 7 | Pruebas de integración | Salida de `mvn test -Dtest=IntegracionApiTest` con 11 pruebas verdes. | `integracion.png` | ☐ |
| 8 | OWASP ZAP | Informe HTML según `docs/seguridad/ZAP.md`. | `zap-informe.html` | ☐ |
| 9 | Carga (k6) | Resumen final de `k6 run k6/carga.js` con los umbrales en ✓. | `k6-resumen.png` | ☐ |
| 10 | Respaldo y restauración | Conteos de tablas antes/después según `docs/seguridad/RESPALDO_Y_RESTAURACION.md`. | `restauracion.png` | ☐ |
| 11 | Dependencias | Resultado de `npm audit` y artefacto `dependency-check` del workflow `seguridad`. | `deps-*.png` | ☐ |
| 12 | Despliegue | Paneles de Render (servicio *Live*) y Vercel (deployment *Ready*) + el login en la URL pública. | `deploy-render.png`, `deploy-vercel.png` | ☐ |
| 13 | Hallazgos de seguridad y su corrección | Ver abajo. | (texto en el informe) | ☐ |

## Hallazgos reales para citar en el informe (T-093)
1. La página de descubrimiento de Actuator respondía 200 aunque los endpoints estaban desactivados → se desactivó (`management.endpoints.web.discovery.enabled=false`) y una prueba lo verifica.
2. Spring valida el cuerpo de la petición antes de evaluar `@PreAuthorize`: un usuario sin permiso recibe un error de validación (422) en lugar de 403; no se ejecuta ninguna acción ni se filtran datos. **Riesgo bajo aceptado**; mitigable con reglas por ruta.
3. Las pruebas de integración contra PostgreSQL real detectaron que la configuración de Flyway podía apuntar a otra base que la de la aplicación (variables de entorno): se fijó explícitamente en las pruebas.

## Desviaciones del plan para declarar
- Dígito verificador del código de unidad con pesos impares (2·i+1) en vez de lo descrito en el plan 8.2 A.
- El comprobante de recepción se consulta dentro del detalle de la recepción.
- Épica 6 (inspecciones/desconsolidación) y T-034/T-035 quedaron fuera del MVP (cartas *Should/Could*).
