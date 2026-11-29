package cl.trazaport.ubicaciones;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record UbicacionSolicitud(
        @NotBlank String tipoZona,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9]{1,6}", message = "La zona usa 1 a 6 letras o números") String zona,
        @Min(1) @Max(99) int fila,
        @Min(1) @Max(99) int posicion,
        @Min(1) @Max(99) int nivel,
        @Min(1) @Max(32000) int capacidad) {}
