package cl.trazaport.recepciones;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Una versión de un comprobante: el número y la fecha de emisión se conservan entre versiones (RN-19). */
public record ComprobanteVersionDto(UUID id, UUID recepcionId, String numero, int version, String tipoPeso,
        BigDecimal pesoKg, int bultos, String refAutorizacionAduana, String motivo, boolean anulado, UUID reemplazaA,
        Instant fechaEmision) {
}
