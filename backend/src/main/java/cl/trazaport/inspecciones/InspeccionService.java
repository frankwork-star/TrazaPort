package cl.trazaport.inspecciones;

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
import cl.trazaport.common.evento.EstadoPolicy.Dimension;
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
 * T-060 / RN-10: una inspección con resultado RETENIDO pasa la unidad a RETENIDA y con LIBERADO a LIBERADA;
 * ambos generan evento (RETENCION / LIBERACION). Los demás resultados solo dejan constancia (evento INSPECCION).
 */
@Service
public class InspeccionService {

    private static final String SELECT = """
            SELECT i.id, i.unidad_id, u.codigo_corto, i.organismo, i.tipo, i.resultado, i.documento_ref,
                   i.observaciones, i.fecha_hora, us.email
              FROM inspecciones i
              JOIN unidades_logisticas u ON u.id = i.unidad_id
              JOIN usuarios us ON us.id = i.registrado_por
            """;

    private static final RowMapper<InspeccionDto> MAPEO = (rs, n) -> new InspeccionDto(
            rs.getObject("id", UUID.class), rs.getObject("unidad_id", UUID.class),
            CodigoService.formatear(rs.getString("codigo_corto")), rs.getString("organismo"), rs.getString("tipo"),
            rs.getString("resultado"), rs.getString("documento_ref"), rs.getString("observaciones"),
            rs.getTimestamp("fecha_hora").toInstant(), rs.getString("email"));

    private final JdbcTemplate jdbc;
    private final UnidadRepository unidades;
    private final EstadoPolicy policy;
    private final EventoService eventos;
    private final AuditoriaService auditoria;
    private final Clock clock;

    public InspeccionService(JdbcTemplate jdbc, UnidadRepository unidades, EstadoPolicy policy,
            EventoService eventos, AuditoriaService auditoria, Clock clock) {
        this.jdbc = jdbc;
        this.unidades = unidades;
        this.policy = policy;
        this.eventos = eventos;
        this.auditoria = auditoria;
        this.clock = clock;
    }

    @Transactional
    public InspeccionDto registrar(UUID unidadId, InspeccionSolicitud s, UUID usuarioId) {
        UnidadLogistica u = unidades.findById(unidadId).orElseThrow(() -> new ReglaNegocioException(
                "RN_NO_ENCONTRADO", "La unidad no existe.", HttpStatus.NOT_FOUND));
        validarCoherencia(s);
        if ("DESPACHADA".equals(u.getEstadoOperativo())) {
            throw new ReglaNegocioException("RN_INSPECCION_ESTADO", "La unidad ya fue despachada: no se inspecciona.");
        }

        String antes = u.getEstadoAduanero();
        String evento = "INSPECCION";
        if ("RETENIDO".equals(s.resultado())) {
            if ("PREPARADA".equals(u.getEstadoOperativo())) {
                throw new ReglaNegocioException("RN_INSPECCION_ESTADO",
                        "La unidad está preparada para un despacho: cancela el despacho antes de retenerla.");
            }
            policy.validar(Dimension.ADUANERO, antes, UnidadLogistica.RETENIDA, u.getId().toString());
            u.setEstadoAduanero(UnidadLogistica.RETENIDA);
            evento = "RETENCION";
        } else if ("LIBERADO".equals(s.resultado())) {
            policy.validar(Dimension.ADUANERO, antes, UnidadLogistica.LIBERADA, u.getId().toString());
            u.setEstadoAduanero(UnidadLogistica.LIBERADA);
            evento = "LIBERACION";
        }
        if (!antes.equals(u.getEstadoAduanero())) {
            unidades.saveAndFlush(u);
        }

        UUID id = UUID.randomUUID();
        var ahora = clock.instant();
        jdbc.update("""
                INSERT INTO inspecciones (id, unidad_id, organismo, tipo, resultado, documento_ref, observaciones,
                                          fecha_hora, registrado_por)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, id, unidadId, s.organismo(), s.tipo(), s.resultado(), vacioANulo(s.documentoRef()),
                vacioANulo(s.observaciones()), Timestamp.from(ahora), usuarioId);

        String detalle = s.organismo() + " · " + s.tipo() + " · " + s.resultado()
                + (vacioANulo(s.observaciones()) == null ? "" : " — " + s.observaciones().trim());
        eventos.registrar(NuevoEvento.simple(unidadId, evento, usuarioId, vacioANulo(s.documentoRef()), detalle,
                "EN_LINEA", ahora));
        auditoria.registrar("INSPECCION_REGISTRADA", "unidad", unidadId.toString(),
                Map.of("estadoAduanero", antes),
                Map.of("estadoAduanero", u.getEstadoAduanero(), "resultado", s.resultado(), "organismo", s.organismo()));
        return obtener(id);
    }

    /** Un tipo RETENCION solo tiene sentido con resultado RETENIDO y LIBERACION con LIBERADO. */
    private static void validarCoherencia(InspeccionSolicitud s) {
        boolean ok = switch (s.tipo()) {
            case "RETENCION" -> "RETENIDO".equals(s.resultado());
            case "LIBERACION" -> "LIBERADO".equals(s.resultado());
            default -> true;
        };
        if (!ok) {
            throw new ReglaNegocioException("RN_INSPECCION_RESULTADO",
                    "El tipo " + s.tipo() + " no es coherente con el resultado " + s.resultado() + ".");
        }
    }

    public InspeccionDto obtener(UUID id) {
        return jdbc.query(SELECT + " WHERE i.id = ?", MAPEO, id).stream().findFirst().orElseThrow(
                () -> new ReglaNegocioException("RN_NO_ENCONTRADO", "La inspección no existe.", HttpStatus.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public Pagina<InspeccionDto> listar(UUID unidadId, String resultado, String organismo, int page, int size) {
        StringBuilder donde = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (unidadId != null) { donde.append(" AND i.unidad_id = ?"); args.add(unidadId); }
        if (resultado != null && !resultado.isBlank()) { donde.append(" AND i.resultado = ?"); args.add(resultado); }
        if (organismo != null && !organismo.isBlank()) { donde.append(" AND i.organismo = ?"); args.add(organismo); }

        Long total = jdbc.queryForObject("SELECT count(*) FROM inspecciones i" + donde, Long.class, args.toArray());
        int tam = Math.min(Math.max(size, 1), 100);
        int pag = Math.max(page, 0);
        List<Object> conPagina = new ArrayList<>(args);
        conPagina.add(tam);
        conPagina.add((long) pag * tam);
        List<InspeccionDto> filas = jdbc.query(
                SELECT + donde + " ORDER BY i.fecha_hora DESC LIMIT ? OFFSET ?", MAPEO, conPagina.toArray());
        return new Pagina<>(filas, pag, tam, total == null ? 0 : total);
    }

    private static String vacioANulo(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
