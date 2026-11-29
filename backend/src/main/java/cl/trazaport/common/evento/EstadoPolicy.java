package cl.trazaport.common.evento;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import org.springframework.stereotype.Component;

/** T-043: máquina de estados de las unidades (sección 7.3). Lo no permitido se audita y se rechaza. */
@Component
public class EstadoPolicy {

    public enum Dimension { OPERATIVO, ADUANERO, FISICO }

    private static final Map<Dimension, Map<String, Set<String>>> TABLA = Map.of(
            Dimension.OPERATIVO, Map.of(
                    "ALMACENADA", Set.of("EN_INSPECCION", "PREPARADA"),
                    "EN_INSPECCION", Set.of("ALMACENADA"),
                    "PREPARADA", Set.of("ALMACENADA", "DESPACHADA")),
            Dimension.ADUANERO, Map.of(
                    "PENDIENTE_DESTINACION", Set.of("LIBERADA", "RETENIDA"),
                    "LIBERADA", Set.of("RETENIDA"),
                    "RETENIDA", Set.of("LIBERADA"),
                    "SOBRANTE_SIN_DOCUMENTO", Set.of("PENDIENTE_DESTINACION")),
            Dimension.FISICO, Map.of(
                    "SIN_DANOS", Set.of("DANADO"),
                    "DANADO", Set.of("SIN_DANOS")));

    private final AuditoriaService auditoria;

    public EstadoPolicy(AuditoriaService auditoria) {
        this.auditoria = auditoria;
    }

    public boolean permitida(Dimension dimension, String desde, String hasta) {
        return TABLA.getOrDefault(dimension, Map.of()).getOrDefault(desde, Set.of()).contains(hasta);
    }

    /** Operativo y aduanero. El físico solo cambia vía incidencia (validarFisico). */
    public void validar(Dimension dimension, String desde, String hasta, String unidadId) {
        if (dimension == Dimension.FISICO || !permitida(dimension, desde, hasta)) {
            rechazar(dimension, desde, hasta, unidadId);
        }
    }

    public void validarFisico(String desde, String hasta, boolean viaIncidencia, String unidadId) {
        if (!viaIncidencia || !permitida(Dimension.FISICO, desde, hasta)) {
            rechazar(Dimension.FISICO, desde, hasta, unidadId);
        }
    }

    private void rechazar(Dimension dimension, String desde, String hasta, String unidadId) {
        Map<String, Object> intento = new LinkedHashMap<>();
        intento.put("dimension", dimension.name());
        intento.put("desde", desde);
        intento.put("hasta", hasta);
        auditoria.registrar("TRANSICION_INVALIDA", "unidad", unidadId, intento, null);
        throw new ReglaNegocioException("RN_TRANSICION_INVALIDA",
                "Transición no permitida (" + dimension.name().toLowerCase() + "): " + desde + " → " + hasta + ".");
    }
}
