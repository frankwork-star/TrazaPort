-- V1: base (roles, clientes, usuarios, refresh_tokens, parametros, numeradores, auditoria)
-- Tarjeta T-003. Convenciones: UUID, TIMESTAMPTZ, snake_case.

-- ---------- Roles ----------
CREATE TABLE roles (
    id      SMALLINT    PRIMARY KEY,
    codigo  VARCHAR(30) NOT NULL UNIQUE
);

INSERT INTO roles (id, codigo) VALUES
    (1, 'ADMIN'),
    (2, 'JEFE_OPERACIONES'),
    (3, 'ENCARGADO_INVENTARIO'),
    (4, 'ENCARGADO_DOCUMENTAL'),
    (5, 'OPERADOR'),
    (6, 'PORTERIA'),
    (7, 'CLIENTE');

-- ---------- Clientes ----------
CREATE TABLE clientes (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    rut             VARCHAR(12)  NOT NULL UNIQUE,
    razon_social    VARCHAR(150) NOT NULL,
    tipo            VARCHAR(15)  NOT NULL
        CHECK (tipo IN ('IMPORTADOR', 'EXPORTADOR', 'AGENTE_ADUANA', 'AGENTE_CARGA')),
    email_contacto  VARCHAR(120),
    activo          BOOLEAN      NOT NULL DEFAULT true,
    creado_en       TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- ---------- Usuarios ----------
CREATE TABLE usuarios (
    id                UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    rol_id            SMALLINT     NOT NULL REFERENCES roles (id),
    cliente_id        UUID         REFERENCES clientes (id),
    email             VARCHAR(120) NOT NULL UNIQUE,
    password_hash     VARCHAR(100) NOT NULL,
    nombre_completo   VARCHAR(120) NOT NULL,
    activo            BOOLEAN      NOT NULL DEFAULT true,
    intentos_fallidos SMALLINT     NOT NULL DEFAULT 0,
    bloqueado_hasta   TIMESTAMPTZ,
    ultimo_login      TIMESTAMPTZ,
    creado_en         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_usuarios_email_minusculas CHECK (email = lower(email)),
    -- RN-23: un usuario CLIENTE exige cliente_id (rol 7 = CLIENTE)
    CONSTRAINT ck_usuarios_cliente_requiere_cliente_id CHECK (rol_id <> 7 OR cliente_id IS NOT NULL)
);

CREATE INDEX ix_usuarios_cliente ON usuarios (cliente_id);

-- ---------- Refresh tokens (solo se guarda el hash SHA-256) ----------
CREATE TABLE refresh_tokens (
    id               UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id       UUID        NOT NULL REFERENCES usuarios (id),
    token_hash       CHAR(64)    NOT NULL UNIQUE,
    expira_en        TIMESTAMPTZ NOT NULL,
    revocado         BOOLEAN     NOT NULL DEFAULT false,
    reemplazado_por  UUID        REFERENCES refresh_tokens (id),
    creado_en        TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_refresh_tokens_usuario ON refresh_tokens (usuario_id);

-- ---------- Parámetros de negocio (sección 5.2) ----------
CREATE TABLE parametros (
    clave        VARCHAR(50)  PRIMARY KEY,
    valor        VARCHAR(200) NOT NULL,
    descripcion  VARCHAR(200)
);

INSERT INTO parametros (clave, valor, descripcion) VALUES
    ('plazo_deposito_dias',        '90',       'Plazo de depósito en días corridos (RN-06)'),
    ('alerta_permanencia_dias',    '60,75,85', 'Umbrales de alerta por días transcurridos (RN-20)'),
    ('max_intentos_login',         '5',        'Intentos fallidos antes de bloquear (RN-17)'),
    ('bloqueo_login_minutos',      '15',       'Duración del bloqueo de cuenta'),
    ('max_unidades_por_recepcion', '500',      'Límite de seguridad por recepción'),
    ('prefijo_comprobante',        'CR',       'Prefijo de presentación del comprobante');

-- ---------- Numeradores (correlativo sin saltos, RN-02) ----------
CREATE TABLE numeradores (
    nombre  VARCHAR(30) PRIMARY KEY,
    ultimo  BIGINT      NOT NULL DEFAULT 0
);

INSERT INTO numeradores (nombre, ultimo) VALUES ('comprobante_recepcion', 0);

-- ---------- Auditoría (solo INSERT, RN-18) ----------
CREATE TABLE auditoria (
    id              BIGSERIAL    PRIMARY KEY,
    usuario_id      UUID,
    accion          VARCHAR(40)  NOT NULL,
    entidad         VARCHAR(60)  NOT NULL,
    entidad_id      VARCHAR(60),
    valor_anterior  JSONB,
    valor_nuevo     JSONB,
    ip_origen       INET,
    fecha_hora      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX ix_auditoria_fecha   ON auditoria (fecha_hora DESC);
CREATE INDEX ix_auditoria_entidad ON auditoria (entidad, entidad_id);
CREATE INDEX ix_auditoria_usuario ON auditoria (usuario_id);

-- ---------- Tablas de solo agregado: rechazar UPDATE, DELETE y TRUNCATE ----------
CREATE FUNCTION rechazar_modificacion() RETURNS trigger
LANGUAGE plpgsql AS $fn$
BEGIN
    RAISE EXCEPTION 'La tabla % es de solo agregado: % no está permitido', TG_TABLE_NAME, TG_OP
        USING ERRCODE = 'integrity_constraint_violation';
END;
$fn$;

CREATE TRIGGER trg_auditoria_solo_agregado
    BEFORE UPDATE OR DELETE ON auditoria
    FOR EACH ROW EXECUTE FUNCTION rechazar_modificacion();

CREATE TRIGGER trg_auditoria_sin_truncate
    BEFORE TRUNCATE ON auditoria
    FOR EACH STATEMENT EXECUTE FUNCTION rechazar_modificacion();

-- ---------- Permisos del rol de la aplicación (T-008), si el rol existe ----------
DO $do$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'trazaport_app') THEN
        REVOKE UPDATE, DELETE, TRUNCATE ON auditoria FROM trazaport_app;
    END IF;
END
$do$;
