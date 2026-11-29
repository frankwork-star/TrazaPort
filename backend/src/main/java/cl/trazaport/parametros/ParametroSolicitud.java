package cl.trazaport.parametros;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ParametroSolicitud(@NotBlank @Size(max = 200) String valor) {}
