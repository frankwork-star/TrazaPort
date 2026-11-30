# Lista de verificación previa a la demo — T-104

Marca cada punto el día de la demo (idealmente 30 minutos antes).

## Entorno
- [ ] Render (backend) y Vercel (frontend) en verde; rama `main` desplegada = la que se presenta.
- [ ] `API_URL=https://… ./scripts/calentar-api.sh` termina con **✓ API lista (< 2 s)**.
- [ ] Variables en Render: `COOKIE_SECURE=true`, `CORS_ALLOWED_ORIGINS` = solo la URL de Vercel, `JWT_SECRET` ≥ 32 caracteres.
- [ ] La URL de Vercel abre el login y el login funciona.

## Datos
- [ ] Base con el seed cargado (`node scripts/seed-demo.mjs` mostró el cuadro final).
- [ ] `HBL-DEMO-0001` aparece en Documentos sin recepciones; `HBL-DEMO-0002` aparece con 3 pallets en inventario.
- [ ] Iniciaste sesión en cada pestaña: operador, documental, jefe, cliente1.

## Respaldo
- [ ] `./scripts/backup.sh` ejecutado hoy y archivo `.dump` guardado fuera del repositorio.
- [ ] (Una vez) prueba de restauración hecha y documentada.

## Plan B
- [ ] Ejecutaste el sistema en local (`mvn spring-boot:run` + `ng serve`) por si falla internet.
- [ ] Capturas de pantalla / video corto de la demo funcionando, por si todo falla.
- [ ] Guion impreso o en segunda pantalla: `docs/demo/GUION_DEMO.md`.

## Seguridad antes de mostrar
- [ ] Ningún `.env`, clave o token visible en pantalla ni en la terminal compartida.
- [ ] Pestañas ajenas cerradas; notificaciones silenciadas.
