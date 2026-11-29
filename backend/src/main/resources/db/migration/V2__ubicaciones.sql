-- V2: ubicaciones del almacén (RN-07 las usa en la épica de movimientos)
CREATE TABLE ubicaciones (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    codigo      VARCHAR(20) NOT NULL UNIQUE,
    tipo_zona   VARCHAR(12) NOT NULL
        CHECK (tipo_zona IN ('NORMAL', 'INSPECCION', 'RETENIDA', 'SUBASTA', 'DESPACHO')),
    zona        VARCHAR(6)  NOT NULL,
    fila        SMALLINT    NOT NULL CHECK (fila BETWEEN 1 AND 99),
    posicion    SMALLINT    NOT NULL CHECK (posicion BETWEEN 1 AND 99),
    nivel       SMALLINT    NOT NULL DEFAULT 1 CHECK (nivel BETWEEN 1 AND 99),
    capacidad   SMALLINT    NOT NULL CHECK (capacidad > 0),
    activa      BOOLEAN     NOT NULL DEFAULT true,
    creada_en   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_ubicaciones_zona ON ubicaciones (tipo_zona, activa);
