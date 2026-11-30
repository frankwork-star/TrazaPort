# TrazaPort

Prototipo (MVP) de trazabilidad de carga para un depósito aduanero. Proyecto de Programación Segura, AIEP San Antonio.
Plan completo: `TrazaPort_plan_de_producción_del_MVP_y_tablero_de_tareas.docx`.

> Prototipo educativo no certificado por Aduanas. La autorización de retiro es una verificación declarativa con doble control.

## Qué hace
Recepción de carga con comprobante e incidencias · inventario con ubicaciones y código de unidad con dígito verificador ·
movimientos con control de concurrencia · despacho con validación de reglas y bloqueo con motivos · autorización de retiro con doble control ·
historial inmutable de eventos · portal de cliente (solo ve lo suyo) · alertas de permanencia · auditoría.

## Tecnología
Java 21 · Spring Boot 4 · PostgreSQL 16 + Flyway · Spring Security (JWT + refresh en cookie HttpOnly) · Angular 22 + Material · GitHub Actions · Render + Vercel + Neon.

## Requisitos
Java 21, Maven 3.9+, Docker (base local y pruebas de integración), Node 22+ y Git.

## Levantar en local (paso a paso)
```bash
# 1. Variables de entorno (.env NO se sube al repositorio)
cp .env.example .env            # edita al menos JWT_SECRET y las contraseñas
set -a; source .env; set +a     # Git Bash / Linux / macOS (en Windows, si falla: sed -i 's/\r$//' .env)

# 2. Base de datos local
docker compose up -d db

# 3. Backend (Flyway crea el esquema al arrancar)
cd backend
mvn spring-boot:run
curl http://localhost:8080/api/v1/health        # {"estado":"ok"}

# 4. Frontend (otra terminal)
cd frontend
npm ci
npm start                                       # http://localhost:4200

# 5. Datos de demostración (otra terminal, backend en marcha, base vacía)
ADMIN_EMAIL=$ADMIN_BOOTSTRAP_EMAIL ADMIN_PASSWORD=$ADMIN_BOOTSTRAP_PASSWORD node scripts/seed-demo.mjs
```
Entra a http://localhost:4200 con `jefe@demo.trazaport.cl` (clave `Demo-Trazaport-2026`) u otro usuario que muestra el script.

## Pruebas y calidad
| Qué | Comando |
|---|---|
| Unitarias + cobertura (≥ 70 % en servicios) | `cd backend && mvn clean verify` → `target/site/jacoco/index.html` |
| Integración con PostgreSQL real (Docker abierto) | `mvn test -Dtest=IntegracionApiTest` |
| Frontend | `cd frontend && npm test -- --watch=false` |
| Carga (k6) | `k6 run -e EMAIL=... -e PASSWORD=... k6/carga.js` |
| Seguridad (ZAP, dependencias) | `docs/seguridad/` y workflow `seguridad` |

## Documentación
- Manual de usuario: `docs/MANUAL_USUARIO.md`
- Demostración de 5 minutos: `docs/demo/GUION_DEMO.md` · checklist previo: `docs/demo/CHECKLIST_PREDEMO.md`
- Seguridad, respaldo y restauración: `docs/seguridad/`
- DER generado: `docs/evidencias/DER.md` · índice de evidencias: `docs/evidencias/INDICE_EVIDENCIAS.md`

## Despliegue
Backend en Render, frontend en Vercel, base en Neon. Variables en los paneles (nunca en el repositorio):
`DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `COOKIE_SECURE=true`, `CORS_ALLOWED_ORIGINS` (URL de Vercel), `ADMIN_BOOTSTRAP_*`.
Antes de una demo: `API_URL=https://… ./scripts/calentar-api.sh`.

## Ramas y commits
`main` (producción) · `develop` (integración) · `feature/T-0xx-nombre`. Conventional Commits. PR con CI en verde.

## Seguridad
Sin secretos en el repositorio. Denegación por defecto y `@PreAuthorize` en cada endpoint (verificado por prueba), CSP/HSTS, CORS restringido,
límite de intentos de login, errores genéricos, auditoría de solo agregado, dependencias vigiladas con Dependabot.
