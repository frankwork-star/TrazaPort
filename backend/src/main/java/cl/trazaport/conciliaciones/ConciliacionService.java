package cl.trazaport.conciliaciones;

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
 * T-083 / RN-15: el encargado de inventario cuenta; si el conteo difiere del sistema queda PENDIENTE y solo
 * un jefe de operaciones distinto de quien contó puede aprobar el ajuste, que corrige los bultos y deja un
 * evento AJUSTE (RN-14: una corrección es un evento, no se edita la historia).
 */
@Service
public class ConciliacionService {

    private static final String SELECT = """
            SELECT c.id, c.unidad_id, u.codigo_corto, u.descripcion, c.bultos_sistema, c.bultos_fisicos, c.diferencia,
                   c.estado, c.motivo_ajuste, uc.email AS contado_por, ua.email AS aprobado_por, c.fecha_hora, c.aprobada_en
              FROM conciliaciones c
              JOIN unidades_logisticas u ON u.id = c.unidad_id
              JOIN usuarios uc ON uc.id = c.contado_por
              LEFT JOIN usuarios ua ON ua.id = c.aprobado_por
            """;

    private static final RowMapper<ConciliacionDto> MAPEO = (rs, n) -> {
        Timestamp aprobada = rs.getTimestamp("aprobada_en");
        return new ConciliacionDto(rs.getObject("id", UUID.class), rs.getObject("unidad_id", UUID.class),
                CodigoService.formatear(rs.getString("codigo_corto")), rs.getString("descripcion"),
                rs.getInt("bultos_sistema"), rs.getInt("bultos_fisicos"), rs.getInt("diferencia"),
                rs.getString("estado"), rs.getString("motivo_ajuste"), rs.getString("contado_por"),
                rs.getString("aprobado_por"), rs.getTimestamp("fecha_hora").toInstant(),
                aprobada == null ? null : aprobada.toInstant());
    };

    private final JdbcTemplate jdbc;
    private final UnidadRepository unidades;
    private final EventoService eventos;
    private final AuditoriaService auditoria;
    private final Clock clock;

    public ConciliacionService(JdbcTemplate jdbc, UnidadRepository unidades, EventoService eventos,
            AuditoriaService auditoria, Clock clock) {
        this.jdbc = jdbc;
        this.unidades = unidades;
        this.eventos = eventos;
        this.auditoria = auditoria;
        this.clock = clock;
    }

    @Transactional
    public ConciliacionDto contar(ConciliacionSolicitud s, UUID usuarioId) {
        UnidadLogistica u = unidades.findById(s.unidadId()).orElseThrow(() -> new ReglaNegocioException(
                "RN_NO_ENCONTRADO", "La unidad no existe.", HttpStatus.NOT_FOUND));
        if ("DESPACHADA".equals(u.getEstadoOperativo())) {
            throw new ReglaNegocioException("RN_CONCILIACION_ESTADO", "La unidad ya fue despachada: no se concilia.");
        }
        if (abiertas(s.unidadId()) > 0) {
            throw new ReglaNegocioException("RN_CONCILIACION_ABIERTA",
                    "La unidad ya tiene una conciliación abierta: resuélvela antes de contar de nuevo.");
        }

        int sistema = u.getBultos();
        int fisicos = s.bultosFisicos();
        boolean difiere = fisicos != sistema;
        String motivo = s.motivo() == null || s.motivo().isBlank() ? null : s.motivo().trim();
        if (difiere && motivo == null) {
            throw new ReglaNegocioException("RN_AJUSTE_SIN_MOTIVO",
                    "El conteo difiere del sistema (" + sistema + " vs " + fisicos + "): indica el motivo.");
        }

        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO conciliaciones (id, unidad_id, bultos_sistema, bultos_fisicos, estado, motivo_ajuste,
                                            contado_por, fecha_hora)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, id, s.unidadId(), sistema, fisicos, difiere ? "PENDIENTE" : "CONFORME", motivo, usuarioId,
                Timestamp.from(clock.instant()));
        auditoria.registrar("CONCILIACION_REGISTRADA", "unidad", s.unidadId().toString(), null,
                Map.of("bultosSistema", sistema, "bultosFisicos", fisicos, "estado", difiere ? "PENDIENTE" : "CONFORME"));
        return obtener(id);
    }

    @Transactional
    public ConciliacionDto investigar(UUID id) {
        ConciliacionDto c = obtener(id);
        if (!"PENDIENTE".equals(c.estado())) {
            throw new ReglaNegocioException("RN_CONCILIACION_ESTADO",
                    "Solo una conciliación PENDIENTE pasa a investigación (estado actual: " + c.estado() + ").");
        }
        if (marcarInvestigando(id) == 0) {
            throw conflicto();
        }
        auditoria.registrar("CONCILIACION_EN_INVESTIGACION", "conciliacion", id.toString(),
                Map.of("estado", "PENDIENTE"), Map.of("estado", "INVESTIGANDO"));
        return obtener(id);
    }

    @Transactional
    public ConciliacionDto ajustar(UUID id, UUID aprobadorId) {
        ConciliacionDto c = obtener(id);
        if (!"PENDIENTE".equals(c.estado()) && !"INVESTIGANDO".equals(c.estado())) {
            throw new ReglaNegocioException("RN_CONCILIACION_ESTADO",
                    "Solo se ajusta una conciliación PENDIENTE o INVESTIGANDO (estado actual: " + c.estado() + ").");
        }
        if (aprobadorId.equals(contador(id))) {
            throw new ReglaNegocioException("RN_AJUSTE_SIN_APROBACION",
                    "El ajuste debe aprobarlo un jefe distinto de quien contó.");
        }
        UnidadLogistica u = unidades.findById(c.unidadId()).orElseThrow(() -> new ReglaNegocioException(
                "RN_NO_ENCONTRADO", "La unidad no existe.", HttpStatus.NOT_FOUND));
        if ("DESPACHADA".equals(u.getEstadoOperativo())) {
            throw new ReglaNegocioException("RN_CONCILIACION_ESTADO", "La unidad ya fue despachada: no se ajusta.");
        }
        if ("PREPARADA".equals(u.getEstadoOperativo())) {
            throw new ReglaNegocioException("RN_CONCILIACION_ESTADO",
                    "La unidad está preparada para un despacho: cancela el despacho antes de ajustar sus bultos.");
        }
        if (u.getBultos() != c.bultosSistema()) {
            throw new ReglaNegocioException("RN_CONCILIACION_DESACTUALIZADA", "Los bultos de la unidad cambiaron ("
                    + c.bultosSistema() + " → " + u.getBultos() + ") después del conteo: repite el conteo.",
                    HttpStatus.CONFLICT);
        }

        var ahora = clock.instant();
        if (marcarAjustada(id, aprobadorId, ahora) == 0) {
            throw conflicto();
        }
        int antes = u.getBultos();
        u.setBultos(c.bultosFisicos());
        unidades.saveAndFlush(u);

        eventos.registrar(NuevoEvento.simple(u.getId(), "AJUSTE", aprobadorId, null,
                "Ajuste de bultos " + antes + " → " + c.bultosFisicos() + ". Motivo: " + c.motivo()
                        + ". Contó " + c.contadoPor(), "EN_LINEA", ahora));
        auditoria.registrar("AJUSTE_APROBADO", "unidad", u.getId().toString(),
                Map.of("bultos", antes), Map.of("bultos", c.bultosFisicos(), "conciliacion", id.toString()));
        return obtener(id);
    }

    /** Conciliaciones abiertas (PENDIENTE o INVESTIGANDO) de la unidad. */
    protected int abiertas(UUID unidadId) {
        Integer n = jdbc.queryForObject("""
                SELECT count(*) FROM conciliaciones WHERE unidad_id = ? AND estado IN ('PENDIENTE', 'INVESTIGANDO')
                """, Integer.class, unidadId);
        return n == null ? 0 : n;
    }

    /** UPDATE condicionado al estado: devuelve 0 filas si otro usuario cambió la conciliación antes. */
    protected int marcarAjustada(UUID id, UUID aprobadorId, java.time.Instant ahora) {
        return jdbc.update("""
                UPDATE conciliaciones SET estado = 'AJUSTADA', aprobado_por = ?, aprobada_en = ?
                 WHERE id = ? AND estado IN ('PENDIENTE', 'INVESTIGANDO')
                """, aprobadorId, Timestamp.from(ahora), id);
    }

    protected int marcarInvestigando(UUID id) {
        return jdbc.update("UPDATE conciliaciones SET estado = 'INVESTIGANDO' WHERE id = ? AND estado = 'PENDIENTE'", id);
    }

    /** Id del usuario que realizó el conteo. */
    protected UUID contador(UUID id) {
        return jdbc.queryForObject("SELECT contado_por FROM conciliaciones WHERE id = ?", UUID.class, id);
    }

    private static ReglaNegocioException conflicto() {
        return new ReglaNegocioException("RN_CONCILIACION_CONFLICTO",
                "La conciliación cambió mientras la editabas: recarga e intenta de nuevo.", HttpStatus.CONFLICT);
    }

    public ConciliacionDto obtener(UUID id) {
        return jdbc.query(SELECT + " WHERE c.id = ?", MAPEO, id).stream().findFirst().orElseThrow(
                () -> new ReglaNegocioException("RN_NO_ENCONTRADO", "La conciliación no existe.", HttpStatus.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public Pagina<ConciliacionDto> listar(String estado, UUID unidadId, int page, int size) {
        StringBuilder donde = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (estado != null && !estado.isBlank()) { donde.append(" AND c.estado = ?"); args.add(estado); }
        if (unidadId != null) { donde.append(" AND c.unidad_id = ?"); args.add(unidadId); }

        Long total = jdbc.queryForObject("SELECT count(*) FROM conciliaciones c" + donde, Long.class, args.toArray());
        int tam = Math.min(Math.max(size, 1), 100);
        int pag = Math.max(page, 0);
        List<Object> conPagina = new ArrayList<>(args);
        conPagina.add(tam);
        conPagina.add((long) pag * tam);
        List<ConciliacionDto> filas = jdbc.query(
                SELECT + donde + " ORDER BY c.fecha_hora DESC LIMIT ? OFFSET ?", MAPEO, conPagina.toArray());
        return new Pagina<>(filas, pag, tam, total == null ? 0 : total);
    }
}
