package cl.trazaport.conciliaciones;

import java.time.Instant;
import java.util.UUID;

public record ConciliacionDto(UUID id, UUID unidadId, String unidadCodigo, String descripcion, int bultosSistema,
        int bultosFisicos, int diferencia, String estado, String motivo, String contadoPor, String aprobadoPor,
        Instant fechaHora, Instant aprobadaEn) {
}
