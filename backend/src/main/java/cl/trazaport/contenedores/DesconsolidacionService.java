package cl.trazaport.contenedores;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.common.evento.EventoService;
import cl.trazaport.common.evento.EventoService.NuevoEvento;
import cl.trazaport.incidencias.IncidenciaDto;
import cl.trazaport.incidencias.IncidenciaService;
import cl.trazaport.incidencias.IncidenciaSolicitud;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * T-062 / RN-09 (regla acordada): solo se desconsolida un contenedor RECIBIDO cuyo documento no esté RETENIDO.
 * Se comparan los bultos realmente recibidos en ese contenedor con los declarados en su documento; si no
 * coinciden, el operador debe confirmar y el sistema abre la incidencia (FALTANTE o SOBRANTE) automáticamente.
 * El contenedor pasa a DESCONSOLIDADO y cada unidad recibida en él registra un evento DESCONSOLIDACION.
 */
@Service
public class DesconsolidacionService {

    private final JdbcTemplate jdbc;
    private final IncidenciaService incidencias;
    private final EventoService eventos;
    private final AuditoriaService auditoria;
    private final Clock clock;

    public DesconsolidacionService(JdbcTemplate jdbc, IncidenciaService incidencias, EventoService eventos,
            AuditoriaService auditoria, Clock clock) {
        this.jdbc = jdbc;
        this.incidencias = incidencias;
        this.eventos = eventos;
        this.auditoria = auditoria;
        this.clock = clock;
    }

    /** Datos leídos del contenedor y su documento. */
    record Datos(String numero, String estado, UUID documentoId, String documentoNumero, int bultosDeclarados,
            String estadoAduaneroDocumento) {
    }

    Datos leer(UUID contenedorId) {
        List<Datos> r = jdbc.query("""
                SELECT c.numero, c.estado, c.documento_id, d.numero AS doc_numero, d.bultos_declarados, d.estado_aduanero
                  FROM contenedores c JOIN documentos_transporte d ON d.id = c.documento_id
                 WHERE c.id = ?
                """, (rs, n) -> new Datos(rs.getString("numero").trim(), rs.getString("estado"),
                        rs.getObject("documento_id", UUID.class), rs.getString("doc_numero"),
                        rs.getInt("bultos_declarados"), rs.getString("estado_aduanero")), contenedorId);
        return r.stream().findFirst().orElseThrow(() -> new ReglaNegocioException(
                "RN_NO_ENCONTRADO", "El contenedor no existe.", HttpStatus.NOT_FOUND));
    }

    @Transactional
    public DesconsolidacionDto desconsolidar(UUID contenedorId, DesconsolidarSolicitud s, UUID usuarioId) {
        boolean confirma = s != null && s.confirma();
        String observaciones = s == null || s.observaciones() == null || s.observaciones().isBlank()
                ? null : s.observaciones().trim();

        Datos c = leer(contenedorId);
        if (!"RECIBIDO".equals(c.estado())) {
            throw new ReglaNegocioException("RN_DESCONSOLIDACION_ESTADO",
                    "Solo se desconsolida un contenedor RECIBIDO (este está " + c.estado() + ").");
        }
        if ("RETENIDO".equals(c.estadoAduaneroDocumento())) {
            throw new ReglaNegocioException("RN_DESCONSOLIDACION_DOC_RETENIDO",
                    "El documento " + c.documentoNumero() + " está retenido: no se puede desconsolidar.");
        }

        Integer recibidos = jdbc.queryForObject(
                "SELECT COALESCE(SUM(bultos), 0) FROM unidades_logisticas WHERE contenedor_id = ?",
                Integer.class, contenedorId);
        int bultosRecibidos = recibidos == null ? 0 : recibidos;
        int diferencia = bultosRecibidos - c.bultosDeclarados();

        if (diferencia != 0 && !confirma) {
            throw new ReglaNegocioException("RN_DESCONSOLIDACION_SUMA", "Los bultos recibidos (" + bultosRecibidos
                    + ") no coinciden con los declarados (" + c.bultosDeclarados() + "): diferencia de "
                    + Math.abs(diferencia) + ". Confirma para desconsolidar y abrir una incidencia.");
        }

        int filas = jdbc.update("UPDATE contenedores SET estado = 'DESCONSOLIDADO' WHERE id = ? AND estado = 'RECIBIDO'",
                contenedorId);
        if (filas == 0) {
            throw new ReglaNegocioException("RN_DESCONSOLIDACION_CONFLICTO",
                    "El contenedor cambió de estado mientras lo procesabas: recarga e intenta de nuevo.",
                    HttpStatus.CONFLICT);
        }

        UUID incidenciaId = null;
        if (diferencia != 0) {
            String tipo = diferencia < 0 ? "FALTANTE" : "SOBRANTE";
            IncidenciaDto i = incidencias.crear(new IncidenciaSolicitud(tipo,
                    "Desconsolidación del contenedor " + c.numero() + ": declarados " + c.bultosDeclarados()
                            + " bultos, recibidos " + bultosRecibidos + ".",
                    null, null, c.documentoId(), Math.abs(diferencia), null), usuarioId);
            incidenciaId = i.id();
        }

        List<UUID> unidades = jdbc.query("SELECT id FROM unidades_logisticas WHERE contenedor_id = ?",
                (rs, n) -> rs.getObject("id", UUID.class), contenedorId);
        var ahora = clock.instant();
        for (UUID unidadId : unidades) {
            eventos.registrar(NuevoEvento.simple(unidadId, "DESCONSOLIDACION", usuarioId, c.numero(),
                    "Contenedor " + c.numero() + " desconsolidado" + (observaciones == null ? "" : " — " + observaciones),
                    "EN_LINEA", ahora));
        }

        auditoria.registrar("CONTENEDOR_DESCONSOLIDADO", "contenedor", contenedorId.toString(),
                Map.of("estado", "RECIBIDO"),
                Map.of("estado", "DESCONSOLIDADO", "bultosDeclarados", c.bultosDeclarados(),
                        "bultosRecibidos", bultosRecibidos));
        return new DesconsolidacionDto(contenedorId, c.numero(), "DESCONSOLIDADO", c.bultosDeclarados(),
                bultosRecibidos, diferencia, incidenciaId, unidades.size());
    }
}
