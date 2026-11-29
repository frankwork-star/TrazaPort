package cl.trazaport.auth;

import cl.trazaport.usuarios.UsuarioDto;

public record LoginRespuesta(String accessToken, long expiresIn, UsuarioDto usuario) {}
