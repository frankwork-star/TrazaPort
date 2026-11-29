# TrazaPort

Prototipo de trazabilidad de carga para depósito aduanero (proyecto de Programación Segura, AIEP San Antonio).
Plan completo: `TrazaPort_plan_de_producción_del_MVP_y_tablero_de_tareas.docx`.

> Prototipo no certificado por Aduanas. La autorización de retiro es una verificación declarativa con doble control.

## Estado
Épica 0 (fundaciones): en curso. Ver tarjetas T-001 a T-008.

## Requisitos
Java 21, Maven 3.9+, Docker, Node (la versión que pida Angular 22) y Git.

## Levantar en local

```bash
# 1. Variables (el archivo .env NO se sube al repositorio)
cp .env.example .env          # edita las contraseñas
set -a; source .env; set +a   # exporta las variables a tu shell

# 2. Base de datos local
docker compose up -d db

# 3. Backend (Flyway crea el esquema al arrancar)
cd backend
SPRING_PROFILES_ACTIVE=dev mvn spring-boot:run
curl http://localhost:8080/api/v1/health      # {"estado":"ok"}

# 4. Pruebas
mvn verify
```

Frontend: ver `frontend/SETUP_ANGULAR.md`.

## Verificar T-003 (auditoría de solo agregado)
```bash
docker exec -it trazaport-db psql -U trazaport_migration -d trazaport -c \
 "INSERT INTO auditoria (accion, entidad) VALUES ('PRUEBA','x'); UPDATE auditoria SET accion='X';"
# Debe fallar: La tabla auditoria es de solo agregado: UPDATE no está permitido
```

## Ramas y commits
`main` (producción) · `develop` (integración) · `feature/T-0xx-nombre`. Commits con Conventional Commits.

## Seguridad
Sin secretos en el repositorio. Variables en los paneles de Render/Vercel y en `.env` local.
# TrazaPort
