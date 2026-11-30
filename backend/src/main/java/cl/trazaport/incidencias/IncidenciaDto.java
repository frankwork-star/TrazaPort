package cl.trazaport.incidencias;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record IncidenciaDto(UUID id, String tipo, String estado, String descripcion, Integer bultosDiferencia,
        BigDecimal kilosDiferencia, UUID unidadId, String unidadCodigo, UUID recepcionId, UUID documentoId,
        String documentoNumero, String detectadaPor, Instant creadoEn, String resolucion, Instant cerradaEn) {
}
