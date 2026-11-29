package cl.trazaport.common.evento;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import cl.trazaport.common.error.ReglaNegocioException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** T-043 / RN-14: único punto de inserción de eventos de trazabilidad (tabla de solo agregado). */
@Service
public class EventoService {

    static final Set<String> TIPOS = Set.of("INGRESO", "UBICACION", "REUBICACION", "DESCONSOLIDACION", "DIVISION",
            "REEMBALAJE", "INSPECCION", "RETENCION", "LIBERACION", "PREPARACION", "DESPACHO", "TRASLADO_EXTERNO",
            "AJUSTE", "INCIDENCIA");

    private static final String SQL = """
            INSERT INTO eventos_trazabilidad (unidad_id, tipo_evento, ubicacion_origen_id, ubicacion_destino_id,
                usuario_id, equipo, documento_ref, observaciones, origen, fecha_hora_evento)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private final JdbcTemplate jdbc;

    public EventoService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record NuevoEvento(UUID unidadId, String tipo, UUID ubicacionOrigenId, UUID ubicacionDestinoId,
            UUID usuarioId, String equipo, String documentoRef, String observaciones, String origen,
            Instant fechaHoraEvento) {

        public static NuevoEvento simple(UUID unidadId, String tipo, UUID usuarioId, String documentoRef,
                String observaciones, String origen, Instant fechaHoraEvento) {
            return new NuevoEvento(unidadId, tipo, null, null, usuarioId, null, documentoRef, observaciones, origen,
                    fechaHoraEvento);
        }
    }

    public void registrar(NuevoEvento e) {
        if (!TIPOS.contains(e.tipo())) {
            throw new ReglaNegocioException("RN_EVENTO_TIPO_INVALIDO", "Tipo de evento no válido: " + e.tipo());
        }
        jdbc.update(SQL, e.unidadId(), e.tipo(), e.ubicacionOrigenId(), e.ubicacionDestinoId(), e.usuarioId(),
                e.equipo(), e.documentoRef(), e.observaciones(), e.origen() == null ? "EN_LINEA" : e.origen(),
                Timestamp.from(e.fechaHoraEvento()));
    }
}
