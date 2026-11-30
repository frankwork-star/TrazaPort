-- V5: despachos (solicitud, validación, ejecución)

INSERT INTO numeradores (nombre, ultimo) VALUES ('despacho', 0);

CREATE TABLE despachos (
    id               UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    numero           BIGINT       NOT NULL UNIQUE,
    cliente_id       UUID         NOT NULL REFERENCES clientes (id),
    estado           VARCHAR(12)  NOT NULL CHECK (estado IN ('SOLICITADO', 'VALIDADO', 'BLOQUEADO', 'EJECUTADO', 'CANCELADO')),
    documento_ref    VARCHAR(60),
    -- una línea por motivo: CODIGO <tab> UNIDAD <tab> DETALLE
    motivos_bloqueo  TEXT,
    solicitado_por   UUID         NOT NULL REFERENCES usuarios (id),
    validado_por     UUID         REFERENCES usuarios (id),
    ejecutado_por    UUID         REFERENCES usuarios (id),
    patente_camion   VARCHAR(10),
    nombre_conductor VARCHAR(100),
    rut_conductor    VARCHAR(12),
    idempotency_key  VARCHAR(60)  UNIQUE,
    creado_en        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    validado_en      TIMESTAMPTZ,
    ejecutado_en     TIMESTAMPTZ
);

CREATE INDEX ix_despachos_cliente ON despachos (cliente_id, estado);
CREATE INDEX ix_despachos_creado  ON despachos (creado_en DESC);

CREATE TABLE despacho_detalle (
    despacho_id      UUID NOT NULL REFERENCES despachos (id),
    unidad_id        UUID NOT NULL REFERENCES unidades_logisticas (id),
    bultos_retirados INT  NOT NULL CHECK (bultos_retirados > 0),
    PRIMARY KEY (despacho_id, unidad_id)
);

CREATE INDEX ix_despacho_detalle_unidad ON despacho_detalle (unidad_id);
