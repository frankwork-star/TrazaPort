-- V4: recepción, comprobantes, unidades logísticas, eventos de trazabilidad e incidencias

CREATE TABLE recepciones (
    id                     UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    documento_id           UUID          REFERENCES documentos_transporte (id),
    contenedor_id          UUID          REFERENCES contenedores (id),
    usuario_id             UUID          NOT NULL REFERENCES usuarios (id),
    patente_camion         VARCHAR(10)   NOT NULL,
    nombre_conductor       VARCHAR(100)  NOT NULL,
    rut_conductor          VARCHAR(12),
    sello_recibido         VARCHAR(30),
    peso_recibido_kg       NUMERIC(12,2) NOT NULL CHECK (peso_recibido_kg >= 0),
    tipo_peso              VARCHAR(10)   NOT NULL CHECK (tipo_peso IN ('VERIFICADO', 'DOCUMENTAL')),
    bultos_recibidos       INT           NOT NULL CHECK (bultos_recibidos >= 0),
    observaciones_embalaje TEXT,
    estado                 VARCHAR(20)   NOT NULL CHECK (estado IN ('CONFORME', 'CON_OBSERVACIONES')),
    origen                 VARCHAR(10)   NOT NULL CHECK (origen IN ('EN_LINEA', 'DIFERIDO')),
    fecha_hora_evento      TIMESTAMPTZ   NOT NULL,
    fecha_hora_registro    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    idempotency_key        VARCHAR(60)   UNIQUE
);

CREATE INDEX ix_recepciones_documento ON recepciones (documento_id);
CREATE INDEX ix_recepciones_registro  ON recepciones (fecha_hora_registro DESC);

CREATE TABLE comprobantes_recepcion (
    id                      UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    recepcion_id            UUID          NOT NULL REFERENCES recepciones (id),
    numero                  BIGINT        NOT NULL,
    version                 INT           NOT NULL DEFAULT 1 CHECK (version >= 1),
    reemplaza_a             UUID          REFERENCES comprobantes_recepcion (id),
    tipo_peso               VARCHAR(10)   NOT NULL,
    peso_kg                 NUMERIC(12,2) NOT NULL,
    bultos                  INT           NOT NULL,
    ref_autorizacion_aduana VARCHAR(60),
    motivo                  VARCHAR(200),
    anulado                 BOOLEAN       NOT NULL DEFAULT false,
    fecha_emision           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_comprobante_numero_version UNIQUE (numero, version)
);

CREATE INDEX ix_comprobantes_recepcion ON comprobantes_recepcion (recepcion_id);

CREATE TABLE unidades_logisticas (
    id                    UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    codigo_corto          CHAR(8)       NOT NULL UNIQUE CHECK (codigo_corto ~ '^[2-9A-HJ-NP-Z]{8}$'),
    codigo_externo        VARCHAR(60)   UNIQUE,
    sscc                  CHAR(18)      UNIQUE,
    tipo                  VARCHAR(10)   NOT NULL CHECK (tipo IN ('PALLET', 'CAJA', 'BULTO')),
    padre_id              UUID          REFERENCES unidades_logisticas (id),
    contenedor_id         UUID          REFERENCES contenedores (id),
    documento_id          UUID          REFERENCES documentos_transporte (id),
    cliente_id            UUID          REFERENCES clientes (id),
    recepcion_id          UUID          NOT NULL REFERENCES recepciones (id),
    comprobante_id        UUID          REFERENCES comprobantes_recepcion (id),
    ubicacion_id          UUID          REFERENCES ubicaciones (id),
    descripcion           VARCHAR(200)  NOT NULL,
    bultos                INT           NOT NULL CHECK (bultos > 0),
    peso_kg               NUMERIC(12,2) NOT NULL CHECK (peso_kg >= 0),
    volumen_m3            NUMERIC(10,3),
    valor_cif_usd         NUMERIC(14,2),
    estado_fisico         VARCHAR(10)   NOT NULL CHECK (estado_fisico IN ('SIN_DANOS', 'DANADO')),
    estado_aduanero       VARCHAR(30)   NOT NULL CHECK (estado_aduanero IN
        ('PENDIENTE_DESTINACION', 'LIBERADA', 'RETENIDA', 'SOBRANTE_SIN_DOCUMENTO')),
    estado_operativo      VARCHAR(15)   NOT NULL CHECK (estado_operativo IN
        ('ALMACENADA', 'EN_INSPECCION', 'PREPARADA', 'DESPACHADA')),
    identificacion_debil  BOOLEAN       NOT NULL DEFAULT false,
    fecha_recepcion       DATE          NOT NULL,
    fecha_limite_deposito DATE          NOT NULL,
    prorroga_hasta        DATE,
    prorroga_ref          VARCHAR(60),
    version               INT           NOT NULL DEFAULT 0,
    -- Un sobrante no tiene documento, y solo un sobrante no lo tiene.
    CONSTRAINT ck_unidad_sobrante_sin_documento CHECK (
        (estado_aduanero = 'SOBRANTE_SIN_DOCUMENTO') = (documento_id IS NULL)),
    CONSTRAINT ck_unidad_prorroga CHECK (prorroga_hasta IS NULL OR prorroga_ref IS NOT NULL)
);

CREATE INDEX ix_unidades_documento  ON unidades_logisticas (documento_id);
CREATE INDEX ix_unidades_cliente    ON unidades_logisticas (cliente_id, estado_operativo);
CREATE INDEX ix_unidades_limite     ON unidades_logisticas (fecha_limite_deposito);
CREATE INDEX ix_unidades_ubicacion  ON unidades_logisticas (ubicacion_id);
CREATE INDEX ix_unidades_recepcion  ON unidades_logisticas (recepcion_id);

CREATE TABLE eventos_trazabilidad (
    id                   BIGSERIAL    PRIMARY KEY,
    unidad_id            UUID         NOT NULL REFERENCES unidades_logisticas (id),
    tipo_evento          VARCHAR(20)  NOT NULL CHECK (tipo_evento IN ('INGRESO', 'UBICACION', 'REUBICACION',
        'DESCONSOLIDACION', 'DIVISION', 'REEMBALAJE', 'INSPECCION', 'RETENCION', 'LIBERACION', 'PREPARACION',
        'DESPACHO', 'TRASLADO_EXTERNO', 'AJUSTE', 'INCIDENCIA')),
    ubicacion_origen_id  UUID         REFERENCES ubicaciones (id),
    ubicacion_destino_id UUID         REFERENCES ubicaciones (id),
    usuario_id           UUID         NOT NULL REFERENCES usuarios (id),
    equipo               VARCHAR(40),
    documento_ref        VARCHAR(60),
    observaciones        TEXT,
    origen               VARCHAR(10)  NOT NULL DEFAULT 'EN_LINEA' CHECK (origen IN ('EN_LINEA', 'DIFERIDO')),
    fecha_hora_evento    TIMESTAMPTZ  NOT NULL,
    fecha_hora_registro  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    hash_anterior        CHAR(64),
    hash_evento          CHAR(64)
);

CREATE INDEX ix_eventos_unidad ON eventos_trazabilidad (unidad_id, fecha_hora_registro);

-- RN-14: los eventos son de solo agregado (mismo mecanismo que la auditoría).
CREATE TRIGGER trg_eventos_solo_agregado
    BEFORE UPDATE OR DELETE ON eventos_trazabilidad
    FOR EACH ROW EXECUTE FUNCTION rechazar_modificacion();

CREATE TRIGGER trg_eventos_sin_truncate
    BEFORE TRUNCATE ON eventos_trazabilidad
    FOR EACH STATEMENT EXECUTE FUNCTION rechazar_modificacion();

CREATE TABLE incidencias (
    id               UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    unidad_id        UUID          REFERENCES unidades_logisticas (id),
    recepcion_id     UUID          REFERENCES recepciones (id),
    documento_id     UUID          REFERENCES documentos_transporte (id),
    tipo             VARCHAR(10)   NOT NULL CHECK (tipo IN ('DANO', 'FALTANTE', 'SOBRANTE', 'SELLO', 'OTRA')),
    bultos_diferencia INT,
    kilos_diferencia NUMERIC(12,2),
    descripcion      TEXT          NOT NULL,
    estado           VARCHAR(16)   NOT NULL DEFAULT 'ABIERTA'
        CHECK (estado IN ('ABIERTA', 'EN_INVESTIGACION', 'RESUELTA')),
    detectada_por    UUID          NOT NULL REFERENCES usuarios (id),
    resolucion       TEXT,
    creado_en        TIMESTAMPTZ   NOT NULL DEFAULT now(),
    cerrada_en       TIMESTAMPTZ
);

CREATE INDEX ix_incidencias_recepcion ON incidencias (recepcion_id);
CREATE INDEX ix_incidencias_estado    ON incidencias (estado);

-- Permisos del rol de la aplicación (si existe): los eventos no se modifican ni se borran.
DO $do$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'trazaport_app') THEN
        REVOKE UPDATE, DELETE, TRUNCATE ON eventos_trazabilidad FROM trazaport_app;
    END IF;
END
$do$;
