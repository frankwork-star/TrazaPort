# Nota de evidencia — Prueba de carga con k6 (T-095 / T-102)

**Proyecto:** TrazaPort (MVP de trazabilidad de carga para recinto de depósito aduanero)
**Asignatura:** Programación Segura — AIEP San Antonio
**Fecha:** 1 de diciembre de 2026
**Herramienta:** k6 (imagen Docker `grafana/k6`), script `k6/carga.js`
**Objetivo:** backend en producción, `https://trazaport.onrender.com` (Render, plan gratuito; base de datos Neon). Sistema propio del autor.

## 1. Qué se probó
Carga ligera y sostenida con **10 usuarios virtuales concurrentes durante 2 minutos**, cada uno ejecutando en bucle tres consultas de lectura del uso diario del recinto, con una pausa de 1 segundo entre iteraciones:

| Consulta | Endpoint |
|---|---|
| Ingresos esperados y búsqueda para portería | `GET /api/v1/ingresos-esperados` |
| Informe de unidades subastables | `GET /api/v1/reportes/subastables` |
| Informe de faltantes y sobrantes | `GET /api/v1/reportes/faltantes-sobrantes` |

Antes de medir, el script despierta el servicio con llamadas a `/api/v1/health`, de modo que **el arranque en frío de Render no cuenta** (criterio de la T-095). Se inicia sesión una sola vez (el limitador permite 10 intentos de login por minuto por IP) y el token se comparte entre los usuarios virtuales, con un usuario de rol JEFE_OPERACIONES.

Comando:
```
MSYS_NO_PATHCONV=1 docker run --rm -i -v "$(pwd -W)/k6:/scripts" \
  -e BASE_URL=https://trazaport.onrender.com -e EMAIL=<usuario> -e PASSWORD="$CLAVE" \
  grafana/k6 run --summary-export=/scripts/resultado-k6.json /scripts/carga.js
```

## 2. Criterio de aceptación (plan, T-095)
p95 inferior a 1,5 s sin contar el arranque en frío, y menos de 1 % de errores.

## 3. Resultados

| Métrica | Resultado | Umbral | Estado |
|---|---|---|---|
| Latencia p95 (`http_req_duration`) | **241,01 ms** | < 1.500 ms | Cumple |
| Latencia media / mediana | 178,82 ms / 158,93 ms | — | — |
| Latencia p90 | 190,28 ms | — | — |
| Latencia mínima / máxima | 149,26 ms / 1,19 s | — | — |
| Peticiones fallidas (`http_req_failed`) | **0,00 %** (0 de 2.362) | < 1 % | Cumple |
| Verificaciones (`checks`) | **100,00 %** (2.359 de 2.359) | > 99 % | Cumple |
| Peticiones totales / tasa | 2.362 / 18,4 por segundo | — | — |
| Iteraciones completas | 786 (6,1 por segundo) | — | — |
| Usuarios virtuales | 10 (máximo) | 10 | Cumple |

Las cuatro verificaciones (login, ingresos-esperados, subastables, faltantes-sobrantes) respondieron `200` en todas las ocasiones. Duración total medida: 2 min 8,7 s.

## 4. Interpretación
- El p95 es unas seis veces menor que el límite, y no hubo errores bajo 10 usuarios concurrentes. El sistema cumple el criterio de rendimiento del plan para la demostración.
- La latencia máxima de 1,19 s corresponde a una petición aislada (p95 de 241 ms); es compatible con una consulta más lenta en el plan gratuito y no afecta al criterio.
- El grupo de latencias (mínimo de 149 ms) incluye el tiempo de red desde la ubicación del autor hasta el servidor, por lo que representa lo que verá un usuario real.

## 5. Alcance y limitaciones
- La prueba cubre **lecturas** (consultas e informes). No incluye operaciones de escritura (recepción, movimientos, despachos), que no se repiten sobre producción para no alterar datos.
- Con el volumen de datos de demostración (pocos registros), las consultas son más rápidas que con un recinto en operación. Es una prueba de humo de rendimiento, no un dimensionamiento de capacidad.
- Se usó un único token para todos los usuarios virtuales, por lo que no se midió la autenticación bajo carga.
- El plan gratuito de Render duerme el servicio tras un periodo de inactividad: antes de la demo se debe hacer una llamada de calentamiento (T-104).

## 6. Conclusión
La API soporta 10 usuarios concurrentes con latencia p95 de 241 ms y sin errores, cumpliendo el criterio de la T-095.

## 7. Evidencia adjunta
- `k6/carga.js` — script de la prueba.
- `k6/resultado-k6.json` — resumen exportado por k6.
- Captura de la salida final de k6 en la terminal.
