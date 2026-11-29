-- V3: documentos de transporte (MASTER / HOUSE) y contenedores

CREATE TABLE documentos_transporte (
    id                          UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    numero                      VARCHAR(30)   NOT NULL UNIQUE,
    tipo                        VARCHAR(6)    NOT NULL CHECK (tipo IN ('MASTER', 'HOUSE')),
    documento_padre_id          UUID          REFERENCES documentos_transporte (id),
    cliente_id                  UUID          NOT NULL REFERENCES clientes (id),
    agente_id                   UUID          REFERENCES clientes (id),
    manifiesto                  VARCHAR(30),
    naviera                     VARCHAR(60),
    nave_viaje                  VARCHAR(60),
    tipo_operacion              VARCHAR(12)   NOT NULL CHECK (tipo_operacion IN ('IMPORTACION', 'EXPORTACION')),
    bultos_declarados           INT           NOT NULL CHECK (bultos_declarados > 0),
    peso_declarado_kg           NUMERIC(12,2) NOT NULL CHECK (peso_declarado_kg > 0),
    volumen_declarado_m3        NUMERIC(10,3) CHECK (volumen_declarado_m3 IS NULL OR volumen_declarado_m3 > 0),
    valor_cif_usd               NUMERIC(14,2) CHECK (valor_cif_usd IS NULL OR valor_cif_usd >= 0),
    estado_aduanero             VARCHAR(25)   NOT NULL DEFAULT 'PENDIENTE_DESTINACION'
        CHECK (estado_aduanero IN ('PENDIENTE_DESTINACION', 'LIBERADO', 'RETENIDO')),
    autorizacion_ref            VARCHAR(60),
    autorizacion_fecha          DATE,
    autorizacion_registrada_por UUID          REFERENCES usuarios (id),
    autorizacion_confirmada_por UUID          REFERENCES usuarios (id),
    fecha_arribo_estimada       DATE,
    creado_en                   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    -- Un MASTER no tiene padre; un HOUSE siempre lo tiene.
    CONSTRAINT ck_documento_padre CHECK (
        (tipo = 'MASTER' AND documento_padre_id IS NULL) OR (tipo = 'HOUSE' AND documento_padre_id IS NOT NULL)),
    -- RN-12 también en la base: quien confirma no puede ser quien registró.
    CONSTRAINT ck_autorizacion_doble_control CHECK (
        autorizacion_confirmada_por IS NULL OR autorizacion_confirmada_por <> autorizacion_registrada_por)
);

CREATE INDEX ix_documentos_padre   ON documentos_transporte (documento_padre_id);
CREATE INDEX ix_documentos_cliente ON documentos_transporte (cliente_id);
CREATE INDEX ix_documentos_estado  ON documentos_transporte (estado_aduanero);

CREATE TABLE contenedores (
    id            UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    numero        CHAR(11)    NOT NULL UNIQUE CHECK (numero ~ '^[A-Z]{4}[0-9]{7}$'),
    tipo_tamano   VARCHAR(10),
    documento_id  UUID        NOT NULL REFERENCES documentos_transporte (id),
    sello         VARCHAR(30),
    estado        VARCHAR(15) NOT NULL DEFAULT 'ESPERADO'
        CHECK (estado IN ('ESPERADO', 'RECIBIDO', 'DESCONSOLIDADO', 'DESPACHADO')),
    creado_en     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_contenedores_documento ON contenedores (documento_id);
