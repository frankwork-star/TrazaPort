package cl.trazaport.incidencias;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import cl.trazaport.common.Pagina;
import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.codigo.CodigoService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.common.evento.EstadoPolicy;
import cl.trazaport.common.evento.EventoService;
import cl.trazaport.common.evento.EventoService.NuevoEvento;
import cl.trazaport.inventario.UnidadLogistica;
import cl.trazaport.inventario.UnidadRepository;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * T-061: incidencias manuales (daño, faltante, sobrante, sello, otra) con estados ABIERTA → EN_INVESTIGACION → RESUELTA.
 * Se cierran solo con resolución. Un daño sobre una unidad la marca DANADO (única vía de cambio del estado físico).
 */
@Service
public class IncidenciaService {

    private static final String SELECT = """
            SELECT i.id, i.tipo, i.estado, i.descripcion, i.bultos_diferencia, i.kilos_diferencia, i.unidad_id,
                   u.codigo_corto, i.recepcion_id, i.documento_id, d.numero AS documento_numero, us.email,
                   i.creado_en, i.resolucion, i.cerrada_en
              FROM incidencias i
              LEFT JOIN unidades_logisticas u ON u.id = i.unidad_id
              LEFT JOIN documentos_transporte d ON d.id = i.documento_id
              JOIN usuarios us ON us.id = i.detectada_por
            """;

    private static final RowMapper<IncidenciaDto> MAPEO = (rs, n) -> {
        String corto = rs.getString("codigo_corto");
        Timestamp cerrada = rs.getTimestamp("cerrada_en");
        return new IncidenciaDto(rs.getObject("id", UUID.class), rs.getString("tipo"), rs.getString("estado"),
                rs.getString("descripcion"), (Integer) rs.getObject("bultos_diferencia"),
                rs.getBigDecimal("kilos_diferencia"), rs.getObject("unidad_id", UUID.class),
                corto == null ? null : CodigoService.formatear(corto), rs.getObject("recepcion_id", UUID.class),
                rs.getObject("documento_id", UUID.class), rs.getString("documento_numero"), rs.getString("email"),
                rs.getTimestamp("creado_en").toInstant(), rs.getString("resolucion"),
                cerrada == null ? null : cerrada.toInstant());
    };

    private final JdbcTemplate jdbc;
    private final UnidadRepository unidades;
    private final EstadoPolicy policy;
    private final EventoService eventos;
    private final AuditoriaService auditoria;
    private final Clock clock;

    public IncidenciaService(JdbcTemplate jdbc, UnidadRepository unidades, EstadoPolicy policy,
            EventoService eventos, AuditoriaService auditoria, Clock clock) {
        this.jdbc = jdbc;
        this.unidades = unidades;
        this.policy = policy;
        this.eventos = eventos;
        this.auditoria = auditoria;
        this.clock = clock;
    }

    @Transactional
    public IncidenciaDto crear(IncidenciaSolicitud s, UUID usuarioId) {
        if (s.unidadId() == null && s.recepcionId() == null && s.documentoId() == null) {
            throw new ReglaNegocioException("RN_INCIDENCIA_REFERENCIA",
                    "Indica a qué se refiere la incidencia: una unidad, una recepción o un documento.");
        }
        boolean diferencia = "FALTANTE".equals(s.tipo()) || "SOBRANTE".equals(s.tipo());
        if (diferencia && s.bultosDiferencia() == null && s.kilosDiferencia() == null) {
            throw new ReglaNegocioException("RN_INCIDENCIA_DIFERENCIA",
                    "Un faltante o sobrante debe indicar los bultos o los kilos de diferencia.");
        }
        existe(s.recepcionId(), "recepciones", "La recepción no existe.");
        existe(s.documentoId(), "documentos_transporte", "El documento no existe.");

        UnidadLogistica u = null;
        if (s.unidadId() != null) {
            u = unidades.findById(s.unidadId()).orElseThrow(() -> new ReglaNegocioException(
                    "RN_NO_ENCONTRADO", "La unidad no existe.", HttpStatus.NOT_FOUND));
        }

        UUID id = UUID.randomUUID();
        var ahora = clock.instant();
        jdbc.update("""
                INSERT INTO incidencias (id, unidad_id, recepcion_id, documento_id, tipo, bultos_diferencia,
                                         kilos_diferencia, descripcion, estado, detectada_por, creado_en)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'ABIERTA', ?, ?)
                """, id, s.unidadId(), s.recepcionId(), s.documentoId(), s.tipo(), s.bultosDiferencia(),
                s.kilosDiferencia(), s.descripcion().trim(), usuarioId, Timestamp.from(ahora));

        if (u != null) {
            if ("DANO".equals(s.tipo()) && UnidadLogistica.SIN_DANOS.equals(u.getEstadoFisico())) {
                policy.validarFisico(u.getEstadoFisico(), UnidadLogistica.DANADO, true, u.getId().toString());
                u.setEstadoFisico(UnidadLogistica.DANADO);
                unidades.saveAndFlush(u);
            }
            eventos.registrar(NuevoEvento.simple(u.getId(), "INCIDENCIA", usuarioId, null,
                    s.tipo() + ": " + s.descripcion().trim(), "EN_LINEA", ahora));
        }
        auditoria.registrar("INCIDENCIA_CREADA", "incidencia", id.toString(), null,
                Map.of("tipo", s.tipo(), "estado", "ABIERTA"));
        return obtener(id);
    }

    @Transactional
    public IncidenciaDto investigar(UUID id) {
        IncidenciaDto i = obtener(id);
        if (!"ABIERTA".equals(i.estado())) {
            throw new ReglaNegocioException("RN_INCIDENCIA_ESTADO",
                    "Solo una incidencia ABIERTA pasa a investigación (estado actual: " + i.estado() + ").");
        }
        cambiar(id, "ABIERTA", "EN_INVESTIGACION", null);
        auditoria.registrar("INCIDENCIA_EN_INVESTIGACION", "incidencia", id.toString(),
                Map.of("estado", "ABIERTA"), Map.of("estado", "EN_INVESTIGACION"));
        return obtener(id);
    }

    @Transactional
    public IncidenciaDto cerrar(UUID id, String resolucion) {
        if (resolucion == null || resolucion.isBlank()) {
            throw new ReglaNegocioException("RN_INCIDENCIA_RESOLUCION", "Una incidencia se cierra solo con resolución.");
        }
        IncidenciaDto i = obtener(id);
        if ("RESUELTA".equals(i.estado())) {
            throw new ReglaNegocioException("RN_INCIDENCIA_ESTADO", "La incidencia ya está resuelta.");
        }
        cambiar(id, i.estado(), "RESUELTA", resolucion.trim());
        auditoria.registrar("INCIDENCIA_CERRADA", "incidencia", id.toString(),
                Map.of("estado", i.estado()), Map.of("estado", "RESUELTA"));
        return obtener(id);
    }

    /** UPDATE condicionado al estado leído: si otro usuario la cambió antes, falla con 409. */
    private void cambiar(UUID id, String desde, String hasta, String resolucion) {
        int filas = "RESUELTA".equals(hasta)
                ? jdbc.update("UPDATE incidencias SET estado = ?, resolucion = ?, cerrada_en = ? WHERE id = ? AND estado = ?",
                        hasta, resolucion, Timestamp.from(clock.instant()), id, desde)
                : jdbc.update("UPDATE incidencias SET estado = ? WHERE id = ? AND estado = ?", hasta, id, desde);
        if (filas == 0) {
            throw new ReglaNegocioException("RN_INCIDENCIA_CONFLICTO",
                    "La incidencia cambió mientras la editabas: recarga e intenta de nuevo.", HttpStatus.CONFLICT);
        }
    }

    public IncidenciaDto obtener(UUID id) {
        return jdbc.query(SELECT + " WHERE i.id = ?", MAPEO, id).stream().findFirst().orElseThrow(
                () -> new ReglaNegocioException("RN_NO_ENCONTRADO", "La incidencia no existe.", HttpStatus.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public Pagina<IncidenciaDto> listar(String estado, String tipo, UUID unidadId, UUID recepcionId, int page, int size) {
        StringBuilder donde = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (estado != null && !estado.isBlank()) { donde.append(" AND i.estado = ?"); args.add(estado); }
        if (tipo != null && !tipo.isBlank()) { donde.append(" AND i.tipo = ?"); args.add(tipo); }
        if (unidadId != null) { donde.append(" AND i.unidad_id = ?"); args.add(unidadId); }
        if (recepcionId != null) { donde.append(" AND i.recepcion_id = ?"); args.add(recepcionId); }

        Long total = jdbc.queryForObject("SELECT count(*) FROM incidencias i" + donde, Long.class, args.toArray());
        int tam = Math.min(Math.max(size, 1), 100);
        int pag = Math.max(page, 0);
        List<Object> conPagina = new ArrayList<>(args);
        conPagina.add(tam);
        conPagina.add((long) pag * tam);
        List<IncidenciaDto> filas = jdbc.query(
                SELECT + donde + " ORDER BY i.creado_en DESC LIMIT ? OFFSET ?", MAPEO, conPagina.toArray());
        return new Pagina<>(filas, pag, tam, total == null ? 0 : total);
    }

    private void existe(UUID id, String tabla, String mensaje) {
        if (id == null) {
            return;
        }
        Integer n = jdbc.queryForObject("SELECT count(*) FROM " + tabla + " WHERE id = ?", Integer.class, id);
        if (n == null || n == 0) {
            throw new ReglaNegocioException("RN_NO_ENCONTRADO", mensaje, HttpStatus.NOT_FOUND);
        }
    }
}
