package cl.trazaport.despachos;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** clienteId lo indica el personal; para un CLIENTE se ignora y se usa el suyo. */
public record DespachoSolicitud(
        UUID clienteId,
        @NotEmpty List<@Valid Linea> unidades,
        @Size(max = 60) String documentoRef) {

    public record Linea(@NotNull UUID unidadId, @Min(1) int bultos) {
    }
}
