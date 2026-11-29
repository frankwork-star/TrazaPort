package cl.trazaport.auditoria;

import java.time.Instant;
import java.util.UUID;

/** Fila de solo lectura de la tabla de auditoría (RN-18). Los valores van como JSON en texto. */
public record AuditoriaRegistro(
        long id,
        UUID usuarioId,
        String usuarioEmail,
        String accion,
        String entidad,
        String entidadId,
        String valorAnterior,
        String valorNuevo,
        String ipOrigen,
        Instant fechaHora) {}
