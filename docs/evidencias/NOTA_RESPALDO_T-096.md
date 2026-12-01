# Nota de evidencia — Respaldo y prueba de restauración (T-096 / T-102)

**Proyecto:** TrazaPort (MVP de trazabilidad de carga para recinto de depósito aduanero)
**Asignatura:** Programación Segura — AIEP San Antonio
**Fecha:** 1 de diciembre de 2026
**Base de origen:** PostgreSQL 18.7 en Neon (plan gratuito), base de producción de la aplicación
**Herramientas:** `pg_dump` y `pg_restore` 18 ejecutados desde la imagen Docker `postgres:18-alpine`; base de prueba en un contenedor `postgres:18-alpine` local, desechable.

## 1. Objetivo y criterio (plan, T-096)
Contar con un respaldo lógico propio con `pg_dump` y demostrar que se restaura en una base vacía sin errores. Criterio de aceptación: **se restaura en una base vacía sin errores**.

Neon ofrece además restauración a un punto en el tiempo; el respaldo lógico es un mecanismo independiente que permite recuperar los datos fuera de ese proveedor.

## 2. Procedimiento
1. **Respaldo.** Con la cadena de conexión directa de Neon (sin el conector agrupado) guardada en la variable de entorno `DB_URL_PG` —nunca escrita en el repositorio—:
   ```
   pg_dump --format=custom --no-owner --no-privileges --file=trazaport-20261201-051327.dump "$DB_URL_PG"
   ```
   El formato `custom` es comprimido y permite restauración selectiva. Se omiten propietarios y privilegios para que el respaldo sea portable.
2. **Base de prueba.** Se levantó un contenedor PostgreSQL 18 vacío, sin relación con Neon.
3. **Restauración.**
   ```
   pg_restore --no-owner --no-privileges -U postgres -d postgres < trazaport-20261201-051327.dump
   ```
4. **Verificación.** Se compararon los conteos de filas de las tablas principales entre la base de origen y la restaurada.
5. **Limpieza.** Se eliminó el contenedor de prueba.

Incidente menor: un primer intento con el cliente `pg_dump` 17 fue rechazado por la herramienta con `server version mismatch` (servidor 18.7). El comportamiento es correcto y evita generar respaldos incompatibles; se repitió con la imagen 18 y el respaldo se generó sin errores.

## 3. Resultados
Código de salida de `pg_restore`: **0** (sin errores).

| Tabla | Filas en origen | Filas restauradas | Resultado |
|---|---|---|---|
| usuarios | 8 | 8 | OK |
| clientes | 3 | 3 | OK |
| documentos_transporte | 4 | 4 | OK |
| unidades_logisticas | 3 | 3 | OK |
| eventos_trazabilidad | 6 | 6 | OK |
| recepciones | 1 | 1 | OK |
| despachos | 0 | 0 | OK |
| incidencias | 0 | 0 | OK |
| ubicaciones | 15 | 15 | OK |
| flyway_schema_history | 7 | 7 | OK |

Las diez tablas coinciden. Los conteos corresponden a los datos de demostración cargados (T-100): 3 clientes, 1 documento MASTER con 3 HOUSE (4 documentos), 15 ubicaciones, 1 recepción con 3 unidades y sus 6 eventos de trazabilidad (3 de recepción y 3 de ubicación). La coincidencia de `flyway_schema_history` (7 migraciones, V1 a V7) confirma que el esquema completo se restauró.

## 4. Interpretación y limitaciones
- La restauración es correcta para el esquema y para los datos que existían: estructura, restricciones e historial de migraciones.
- Se hicieron dos pruebas. La primera, con la base recién desplegada (2 usuarios y el resto de las tablas vacío), validó la restauración del esquema. La segunda, con los datos de demostración cargados, validó también la restauración de datos de negocio: los conteos de las tablas con contenido coinciden.
- Los volúmenes son pequeños (datos de demo). La prueba demuestra el procedimiento y la integridad de la restauración, no el tiempo de recuperación con un recinto en operación.
- El respaldo contiene datos de la base, por lo que la carpeta `respaldos/` está excluida del repositorio (`.gitignore`) y no se comparte.
- El respaldo se hizo de forma manual. Para la demo se deja uno reciente hecho (T-104); un respaldo periódico automático queda fuera del alcance del MVP.

## 5. Conclusión
El respaldo lógico con `pg_dump` se restaura en una base vacía sin errores y con conteos idénticos, cumpliendo el criterio de la T-096. La prueba se hizo dos veces, con la base vacía y con los datos de demostración, con el mismo resultado.

## 6. Evidencia adjunta
- Captura de `pg_dump` y del tamaño de los archivos `.dump` (76 KB con la base vacía; 81 KB con los datos de demostración).
- Captura de `pg_restore` con código de salida `0`.
- Captura de la tabla de conteos (origen vs. restaurada).
- `scripts/backup.sh` y `scripts/restore-prueba.sh` (versión con las tablas corregidas).
