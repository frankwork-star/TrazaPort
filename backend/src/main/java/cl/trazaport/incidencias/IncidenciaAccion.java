package cl.trazaport.incidencias;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cuerpos de PATCH /{id}/estado y POST /{id}/cerrar. */
public final class IncidenciaAccion {

    private IncidenciaAccion() {}

    public record Estado(@NotBlank @jakarta.validation.constraints.Pattern(regexp = "EN_INVESTIGACION",
            message = "Solo se puede pasar a EN_INVESTIGACION; para resolver usa cerrar") String estado) {
    }

    /** Una incidencia se cierra solo con resolución (T-061). */
    public record Cierre(@NotBlank @Size(min = 10, max = 1000, message = "Describe la resolución (mínimo 10 caracteres)")
            String resolucion) {
    }
}
