#!/usr/bin/env bash
# T-096: respaldo lógico de la base (formato custom, comprimido). Uso:
#   DB_URL_PG='postgresql://usuario:clave@host/db?sslmode=require' ./scripts/backup.sh [carpeta]
# La cadena de conexión viaja por variable de entorno: nunca la escribas en el repositorio.
set -euo pipefail
: "${DB_URL_PG:?Define DB_URL_PG con la cadena de conexión de PostgreSQL}"
DESTINO="${1:-./respaldos}"
mkdir -p "$DESTINO"
ARCHIVO="$DESTINO/trazaport-$(date +%Y%m%d-%H%M%S).dump"
pg_dump --format=custom --no-owner --no-privileges --file="$ARCHIVO" "$DB_URL_PG"
echo "Respaldo creado: $ARCHIVO ($(du -h "$ARCHIVO" | cut -f1))"
# Conserva solo los 14 más recientes.
ls -1t "$DESTINO"/trazaport-*.dump 2>/dev/null | tail -n +15 | xargs -r rm --
