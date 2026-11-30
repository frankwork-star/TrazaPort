#!/usr/bin/env bash
# T-104: calienta la API antes de la demo y mide el tiempo de respuesta.
#   API_URL=https://tu-backend.onrender.com ./scripts/calentar-api.sh
# Render gratis duerme el servicio: la primera llamada puede tardar hasta ~1 minuto. Repite hasta ver < 2 s.
set -u
API_URL="${API_URL:-http://localhost:8080}"
for i in 1 2 3 4 5 6; do
  t=$(curl -s -o /dev/null -w '%{http_code} %{time_total}' --max-time 90 "$API_URL/api/v1/health" || echo "000 99")
  codigo=${t%% *}; seg=${t##* }
  echo "intento $i: HTTP $codigo en ${seg}s"
  if [ "$codigo" = "200" ] && awk "BEGIN{exit !($seg < 2.0)}"; then
    echo "✓ API lista (< 2 s). Puedes empezar la demo."; exit 0
  fi
  sleep 5
done
echo "✗ La API no respondió en menos de 2 s. Revisa Render (logs) antes de la demo."; exit 1
