package cl.trazaport.recepciones;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RecepcionDetalle(
        UUID id,
        UUID documentoId,
        String documentoNumero,
        UUID contenedorId,
        String contenedorNumero,
        String patenteCamion,
        String nombreConductor,
        String rutConductor,
        String selloRecibido,
        BigDecimal pesoRecibidoKg,
        String tipoPeso,
        int bultosRecibidos,
        String observaciones,
        String estado,
        String origen,
        Instant fechaHoraEvento,
        Instant fechaHoraRegistro,
        ComprobanteDto comprobante,
        List<UnidadDto> unidades,
        List<IncidenciaDto> incidencias) {

    public record ComprobanteDto(UUID id, String numero, int version, String tipoPeso, BigDecimal pesoKg, int bultos,
            String refAutorizacionAduana, boolean anulado, Instant fechaEmision) {
    }

    public record UnidadDto(UUID id, String codigo, String tipo, String descripcion, int bultos, BigDecimal pesoKg,
            String estadoFisico, String estadoAduanero, String estadoOperativo, UUID documentoId,
            java.time.LocalDate fechaLimiteDeposito) {
    }

    public record IncidenciaDto(UUID id, String tipo, Integer bultosDiferencia, BigDecimal kilosDiferencia,
            String descripcion, String estado, UUID unidadId) {
    }
}
