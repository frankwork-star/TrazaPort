package cl.trazaport.usuarios;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UsuarioActualizar(
        @NotBlank @Size(max = 120) String nombreCompleto,
        @NotBlank @Size(max = 30) String rol,
        UUID clienteId) {}
