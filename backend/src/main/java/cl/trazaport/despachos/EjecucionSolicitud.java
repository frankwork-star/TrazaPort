package cl.trazaport.despachos;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EjecucionSolicitud(
        @NotBlank @Size(max = 10) @Pattern(regexp = "[A-Za-z0-9-]{4,10}", message = "Patente no válida") String patente,
        @NotBlank @Size(max = 100) String conductor,
        @Size(max = 12) String rutConductor,
        @NotEmpty List<@Size(max = 60) String> codigos) {
}
