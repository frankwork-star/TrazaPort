package cl.trazaport.auth;

import java.util.UUID;

/** Principal que viaja en el contexto de seguridad (sale de los claims del JWT). */
public record UsuarioAutenticado(UUID id, String email, String rol, UUID clienteId) {}
