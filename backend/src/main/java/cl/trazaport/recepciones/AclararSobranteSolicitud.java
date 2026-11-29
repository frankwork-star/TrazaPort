package cl.trazaport.recepciones;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record AclararSobranteSolicitud(@NotNull UUID documentoId) {
}
