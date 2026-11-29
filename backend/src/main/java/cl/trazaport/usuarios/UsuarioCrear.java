package cl.trazaport.usuarios;

import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UsuarioCrear(
        @NotBlank @Email @Size(max = 120) String email,
        @NotBlank @Size(max = 120) String nombreCompleto,
        @NotBlank @Size(max = 30) String rol,
        UUID clienteId,
        @NotBlank @Size(min = 12, max = 64) String password) {}
