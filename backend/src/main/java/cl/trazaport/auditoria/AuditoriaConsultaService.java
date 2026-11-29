package cl.trazaport.auditoria;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import cl.trazaport.common.Pagina;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Consulta paginada de la auditoría. Solo lee: la escritura vive en AuditoriaService. */
@Service
public class AuditoriaConsultaService {

    private static final String BASE = """
            FROM auditoria a
            LEFT JOIN usuarios u ON u.id = a.usuario_id
            """;

    private final JdbcTemplate jdbc;

    public AuditoriaConsultaService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Pagina<AuditoriaRegistro> buscar(String entidad, String accion, UUID usuarioId,
            Instant desde, Instant hasta, int page, int size) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (entidad != null && !entidad.isBlank()) {
            where.append(" AND a.entidad = ?");
            params.add(entidad.trim());
        }
        if (accion != null && !accion.isBlank()) {
            where.append(" AND a.accion = ?");
            params.add(accion.trim());
        }
        if (usuarioId != null) {
            where.append(" AND a.usuario_id = ?");
            params.add(usuarioId);
        }
        if (desde != null) {
            where.append(" AND a.fecha_hora >= ?");
            params.add(Timestamp.from(desde));
        }
        if (hasta != null) {
            where.append(" AND a.fecha_hora < ?");
            params.add(Timestamp.from(hasta));
        }

        Long total = jdbc.queryForObject("SELECT count(*) " + BASE + where, Long.class, params.toArray());

        List<Object> paramsPagina = new ArrayList<>(params);
        paramsPagina.add(size);
        paramsPagina.add((long) page * size);
        List<AuditoriaRegistro> filas = jdbc.query("""
                SELECT a.id, a.usuario_id, u.email AS usuario_email, a.accion, a.entidad, a.entidad_id,
                       a.valor_anterior::text AS valor_anterior, a.valor_nuevo::text AS valor_nuevo,
                       host(a.ip_origen) AS ip_origen, a.fecha_hora
                """ + BASE + where + " ORDER BY a.fecha_hora DESC, a.id DESC LIMIT ? OFFSET ?",
                (rs, n) -> new AuditoriaRegistro(
                        rs.getLong("id"),
                        rs.getObject("usuario_id", UUID.class),
                        rs.getString("usuario_email"),
                        rs.getString("accion"),
                        rs.getString("entidad"),
                        rs.getString("entidad_id"),
                        rs.getString("valor_anterior"),
                        rs.getString("valor_nuevo"),
                        rs.getString("ip_origen"),
                        rs.getTimestamp("fecha_hora").toInstant()),
                paramsPagina.toArray());

        return new Pagina<>(filas, page, size, total == null ? 0 : total);
    }
}
