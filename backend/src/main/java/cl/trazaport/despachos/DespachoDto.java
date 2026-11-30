package cl.trazaport.despachos;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record DespachoDto(UUID id, String numero, UUID clienteId, String clienteNombre, String estado,
        String documentoRef, List<Motivo> motivosBloqueo, List<LineaDto> lineas, String patenteCamion,
        String nombreConductor, Instant creadoEn, Instant validadoEn, Instant ejecutadoEn) {

    /** Un motivo de bloqueo: código de regla, unidad afectada (código corto) y explicación. */
    public record Motivo(String codigo, String unidad, String detalle) {
    }

    public record LineaDto(UUID unidadId, String codigo, String descripcion, int bultosRetirados,
            int bultosDisponibles, String estadoOperativo, String estadoAduanero, String ubicacion) {
    }
}
