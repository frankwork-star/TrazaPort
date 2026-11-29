package cl.trazaport.ubicaciones;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Genera todas las combinaciones de los rangos (ambos extremos incluidos). */
public record GenerarSolicitud(
        @NotBlank String tipoZona,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9]{1,6}", message = "La zona usa 1 a 6 letras o números") String zona,
        @Min(1) @Max(99) int filaDesde, @Min(1) @Max(99) int filaHasta,
        @Min(1) @Max(99) int posicionDesde, @Min(1) @Max(99) int posicionHasta,
        @Min(1) @Max(99) int nivelDesde, @Min(1) @Max(99) int nivelHasta,
        @Min(1) @Max(32000) int capacidad) {}
