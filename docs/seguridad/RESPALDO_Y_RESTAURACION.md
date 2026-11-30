# T-096 — Respaldo y prueba de restauración

Neon ya hace respaldo continuo (restauración a un punto en el tiempo, según el plan). Además se mantiene
un respaldo lógico propio con `pg_dump`, para poder demostrar que la restauración funciona.

## Requisitos
Cliente PostgreSQL 16 o superior (`pg_dump`, `pg_restore`, `psql`). En Windows viene con la instalación de PostgreSQL o con
`winget install PostgreSQL.PostgreSQL.16`.

## Respaldar
```
export DB_URL_PG='postgresql://USUARIO:CLAVE@HOST/BASE?sslmode=require'   # cadena de Neon (NO subir al repo)
./scripts/backup.sh            # crea ./respaldos/trazaport-AAAAMMDD-HHMMSS.dump
```
## Probar la restauración (evidencia para el informe)
1. En Neon crea una rama/base **vacía** de prueba y copia su cadena de conexión.
2. ```
   export DB_URL_RESTORE='postgresql://...base-de-prueba...'
   ./scripts/restore-prueba.sh respaldos/trazaport-XXXX.dump
   ```
3. Compara los conteos impresos con los de la base original (`select count(*) …`). Captura la pantalla.
4. Borra la base de prueba.

`respaldos/` está en `.gitignore` (añade la línea `respaldos/` si no está): los respaldos contienen datos.
