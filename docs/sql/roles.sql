-- T-008: roles de base de datos. Ejecutar UNA vez como administrador de la base (Neon: rol dueño).
-- Uso:
--   psql "$DB_ADMIN_URL" -v dbname=neondb -v app_password='...' -v migration_password='...' -f docs/sql/roles.sql
-- Las contraseñas se pasan por variable; nunca se escriben en el repositorio.

CREATE ROLE trazaport_migration LOGIN PASSWORD :'migration_password';
CREATE ROLE trazaport_app       LOGIN PASSWORD :'app_password';

-- El rol de migración es dueño del esquema (crea tablas, triggers, índices).
GRANT CONNECT ON DATABASE :"dbname" TO trazaport_app;
GRANT USAGE, CREATE ON SCHEMA public TO trazaport_migration;
GRANT USAGE ON SCHEMA public TO trazaport_app;

-- La aplicación recibe DML sobre lo que Flyway cree (sin DDL).
ALTER DEFAULT PRIVILEGES FOR ROLE trazaport_migration IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO trazaport_app;
ALTER DEFAULT PRIVILEGES FOR ROLE trazaport_migration IN SCHEMA public
    GRANT USAGE, SELECT ON SEQUENCES TO trazaport_app;

-- Nota: las migraciones (V1 en adelante) revocan UPDATE/DELETE/TRUNCATE sobre
-- auditoria y eventos_trazabilidad al rol trazaport_app.
