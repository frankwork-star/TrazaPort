package cl.trazaport.reportes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Mercancía recepcionada y si ya fue entregada (despachada) o no (T-082). */
public record RecepcionadaFila(UUID unidadId, String codigo, String descripcion, String cliente, String documento,
        int bultos, BigDecimal pesoKg, LocalDate fechaRecepcion, String estadoOperativo, boolean entregada) {
}
