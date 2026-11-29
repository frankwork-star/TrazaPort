package cl.trazaport.contenedores;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ContenedorSolicitud(
        @NotBlank @Size(max = 15) String numero,
        @Pattern(regexp = "[0-9]{2}[A-Z]{2}", message = "El tipo y tamaño tiene formato 20DV, 40HC…") String tipoTamano,
        @NotNull UUID documentoId,
        @Size(max = 30) String sello) {}
