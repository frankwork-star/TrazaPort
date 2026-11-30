package cl.trazaport.inspecciones;

import java.time.Instant;
import java.util.UUID;

public record InspeccionDto(UUID id, UUID unidadId, String unidadCodigo, String organismo, String tipo,
        String resultado, String documentoRef, String observaciones, Instant fechaHora, String registradoPor) {
}
