-- T-060: inspecciones (aforos, retenciones y liberaciones de la autoridad) por unidad.
CREATE TABLE inspecciones (
    id             UUID         PRIMARY KEY,
    unidad_id      UUID         NOT NULL REFERENCES unidades_logisticas (id),
    organismo      VARCHAR(10)  NOT NULL CHECK (organismo IN ('ADUANAS', 'SAG', 'SALUD', 'OTRO')),
    tipo           VARCHAR(12)  NOT NULL CHECK (tipo IN ('AFORO', 'INSPECCION', 'RETENCION', 'LIBERACION')),
    resultado      VARCHAR(10)  NOT NULL CHECK (resultado IN ('CONFORME', 'OBSERVADO', 'RETENIDO', 'LIBERADO')),
    documento_ref  VARCHAR(60),
    observaciones  VARCHAR(500),
    fecha_hora     TIMESTAMPTZ  NOT NULL,
    registrado_por UUID         NOT NULL REFERENCES usuarios (id),
    creado_en      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX ix_inspecciones_unidad ON inspecciones (unidad_id, fecha_hora DESC);
CREATE INDEX ix_inspecciones_fecha  ON inspecciones (fecha_hora DESC);
