package cl.trazaport.reportes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Unidad con el plazo de depósito vencido (T-081). */
public record SubastableFila(UUID unidadId, String codigo, String descripcion, String cliente, String documento,
        int bultos, BigDecimal pesoKg, LocalDate fechaRecepcion, LocalDate fechaLimite, long diasVencida,
        String ubicacion) {
}
