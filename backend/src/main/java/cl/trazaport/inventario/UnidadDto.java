package cl.trazaport.inventario;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import cl.trazaport.common.codigo.CodigoService;

public record UnidadDto(UUID id, String codigo, String codigoExterno, String tipo, String descripcion, int bultos,
        BigDecimal pesoKg, UUID documentoId, String documentoNumero, UUID clienteId, String clienteNombre,
        UUID ubicacionId, String ubicacionCodigo, String estadoFisico, String estadoAduanero, String estadoOperativo,
        LocalDate fechaRecepcion, LocalDate fechaLimiteDeposito, long diasEnDeposito, int nivelAlerta,
        boolean vencida, int version) {

    public static UnidadDto de(UnidadLogistica u, String documentoNumero, String clienteNombre, String ubicacionCodigo,
            LocalDate hoy, List<Integer> umbrales) {
        long dias = Permanencia.dias(u.getFechaRecepcion(), hoy);
        boolean enDeposito = !"DESPACHADA".equals(u.getEstadoOperativo());
        return new UnidadDto(u.getId(), CodigoService.formatear(u.getCodigoCorto()), u.getCodigoExterno(), u.getTipo(),
                u.getDescripcion(), u.getBultos(), u.getPesoKg(), u.getDocumentoId(), documentoNumero,
                u.getClienteId(), clienteNombre, u.getUbicacionId(), ubicacionCodigo, u.getEstadoFisico(),
                u.getEstadoAduanero(), u.getEstadoOperativo(), u.getFechaRecepcion(), u.getFechaLimiteDeposito(),
                dias, enDeposito ? Permanencia.nivel(dias, umbrales) : 0,
                enDeposito && Permanencia.vencida(u.getFechaLimiteDeposito(), hoy), u.getVersion());
    }
}
