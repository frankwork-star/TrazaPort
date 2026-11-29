package cl.trazaport.recepciones;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record RecepcionResumen(UUID id, String comprobante, String documentoNumero, String patenteCamion,
        int bultosRecibidos, BigDecimal pesoRecibidoKg, String estado, String origen, Instant fechaHoraEvento) {
}
