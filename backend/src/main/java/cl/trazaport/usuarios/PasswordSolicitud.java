package cl.trazaport.usuarios;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordSolicitud(@NotBlank @Size(min = 12, max = 64) String password) {}
