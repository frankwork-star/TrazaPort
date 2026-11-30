package cl.trazaport.incidencias;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Cuerpo de POST /incidencias. Debe indicar al menos una referencia: unidad, recepción o documento. */
public record IncidenciaSolicitud(
        @NotBlank @Pattern(regexp = "DANO|FALTANTE|SOBRANTE|SELLO|OTRA", message = "Tipo no válido") String tipo,
        @NotBlank @Size(min = 5, max = 1000) String descripcion,
        UUID unidadId,
        UUID recepcionId,
        UUID documentoId,
        @Min(0) Integer bultosDiferencia,
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal kilosDiferencia) {
}
