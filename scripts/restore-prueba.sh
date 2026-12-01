#!/usr/bin/env bash
# T-096: prueba de restauración. Restaura un respaldo en una base DISTINTA y compara conteos.
#   DB_URL_PG=<origen> DB_URL_RESTORE=<base vacía de prueba> ./scripts/restore-prueba.sh archivo.dump
# NUNCA apuntes DB_URL_RESTORE a la base real.
set -euo pipefail
: "${DB_URL_RESTORE:?Define DB_URL_RESTORE con una base vacía de prueba}"
ARCHIVO="${1:?Indica el archivo .dump}"
[ "${DB_URL_RESTORE}" != "${DB_URL_PG:-}" ] || { echo "DB_URL_RESTORE no puede ser la base real"; exit 1; }
pg_restore --no-owner --no-privileges --clean --if-exists --dbname="$DB_URL_RESTORE" "$ARCHIVO"
TABLAS="usuarios clientes documentos_transporte unidades_logisticas eventos_trazabilidad recepciones despachos incidencias ubicaciones"
printf '%-28s %10s\n' tabla filas
for t in $TABLAS; do
  n=$(psql "$DB_URL_RESTORE" -Atc "select count(*) from $t")
  printf '%-28s %10s\n' "$t" "$n"
done
echo "Si los conteos coinciden con la base de origen, la restauración es correcta."
