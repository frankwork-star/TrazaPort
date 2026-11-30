package cl.trazaport.ingresos;

import java.time.LocalDate;
import java.util.UUID;

/** Un documento (MASTER o BL único) esperado en el recinto, con su estado de ingreso (T-035). */
public record IngresoEsperadoDto(UUID documentoId, String numero, String tipoOperacion, String cliente,
        LocalDate fechaArriboEstimada, String estadoAduanero, String naviera, String naveViaje, String contenedores,
        long recepciones, String ultimaPatente, String estadoIngreso) {
}
