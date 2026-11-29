package cl.trazaport.movimientos;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Se identifica la unidad por código (corto, externo o SSCC) o por id. */
public record MovimientoSolicitud(
        @Size(max = 60) String codigo,
        UUID unidadId,
        @NotNull UUID ubicacionDestinoId,
        @NotNull Integer version,
        @Size(max = 40) String equipo,
        @Size(max = 500) String observaciones) {
}
