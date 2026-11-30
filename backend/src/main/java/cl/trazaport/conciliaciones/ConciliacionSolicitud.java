package cl.trazaport.conciliaciones;

import java.util.UUID;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Cuerpo de POST /conciliaciones: conteo físico de una unidad. El motivo es obligatorio si hay diferencia. */
public record ConciliacionSolicitud(
        @NotNull UUID unidadId,
        @NotNull @Min(value = 1, message = "Si no encuentras la unidad, registra una incidencia de faltante") Integer bultosFisicos,
        @Size(max = 500) String motivo) {
}
