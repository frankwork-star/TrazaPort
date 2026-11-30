package cl.trazaport.inspecciones;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Cuerpo de POST /unidades/{id}/inspecciones. */
public record InspeccionSolicitud(
        @NotBlank @Pattern(regexp = "ADUANAS|SAG|SALUD|OTRO", message = "Organismo no válido") String organismo,
        @NotBlank @Pattern(regexp = "AFORO|INSPECCION|RETENCION|LIBERACION", message = "Tipo no válido") String tipo,
        @NotBlank @Pattern(regexp = "CONFORME|OBSERVADO|RETENIDO|LIBERADO", message = "Resultado no válido") String resultado,
        @Size(max = 60) String documentoRef,
        @Size(max = 500) String observaciones) {
}
