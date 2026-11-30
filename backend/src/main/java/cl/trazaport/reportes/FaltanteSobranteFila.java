package cl.trazaport.reportes;

import java.math.BigDecimal;

/** Una fila del informe por manifiesto/documento: bultos y kilos faltantes y sobrantes (T-080). */
public record FaltanteSobranteFila(String manifiesto, String documento, String cliente, long bultosFaltantes,
        long bultosSobrantes, BigDecimal kilosFaltantes, BigDecimal kilosSobrantes, long incidencias) {
}
