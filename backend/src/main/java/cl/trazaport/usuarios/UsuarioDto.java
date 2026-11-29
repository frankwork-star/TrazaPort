package cl.trazaport.usuarios;

import java.time.Instant;
import java.util.UUID;

/** Nunca incluye el hash de la contraseña. */
public record UsuarioDto(
        UUID id,
        String email,
        String nombreCompleto,
        String rol,
        UUID clienteId,
        boolean activo,
        Instant ultimoLogin) {

    public static UsuarioDto de(Usuario u) {
        return new UsuarioDto(u.getId(), u.getEmail(), u.getNombreCompleto(), u.getRol().getCodigo(),
                u.getClienteId(), u.isActivo(), u.getUltimoLogin());
    }
}
