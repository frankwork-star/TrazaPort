-- T-083 / RN-15: conciliación (conteo físico) y ajuste de bultos con aprobación de un jefe distinto de quien contó.
CREATE TABLE conciliaciones (
    id             UUID         PRIMARY KEY,
    unidad_id      UUID         NOT NULL REFERENCES unidades_logisticas (id),
    bultos_sistema INT          NOT NULL CHECK (bultos_sistema > 0),
    bultos_fisicos INT          NOT NULL CHECK (bultos_fisicos > 0),
    diferencia     INT          GENERATED ALWAYS AS (bultos_fisicos - bultos_sistema) STORED,
    estado         VARCHAR(14)  NOT NULL CHECK (estado IN ('CONFORME', 'PENDIENTE', 'INVESTIGANDO', 'AJUSTADA')),
    motivo_ajuste  VARCHAR(500),
    contado_por    UUID         NOT NULL REFERENCES usuarios (id),
    aprobado_por   UUID         REFERENCES usuarios (id),
    fecha_hora     TIMESTAMPTZ  NOT NULL,
    aprobada_en    TIMESTAMPTZ,
    -- RN-15 también en la base: quien aprueba no puede ser quien contó.
    CONSTRAINT ck_conciliacion_doble_control CHECK (aprobado_por IS NULL OR aprobado_por <> contado_por),
    -- Si hay diferencia, el motivo es obligatorio.
    CONSTRAINT ck_conciliacion_motivo CHECK (bultos_fisicos = bultos_sistema OR motivo_ajuste IS NOT NULL)
);

CREATE INDEX ix_conciliaciones_unidad ON conciliaciones (unidad_id, fecha_hora DESC);
CREATE INDEX ix_conciliaciones_estado ON conciliaciones (estado);
-- Una sola conciliación abierta por unidad.
CREATE UNIQUE INDEX ux_conciliacion_abierta ON conciliaciones (unidad_id) WHERE estado IN ('PENDIENTE', 'INVESTIGANDO');
