package cl.trazaport.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginSolicitud(
        @NotBlank @Size(max = 120) String email,
        @NotBlank @Size(max = 64) String password) {}
