package cl.trazaport.despachos;

import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Acceso a despacho_detalle (clave primaria compuesta). */
@Repository
public class DespachoLineas {

    public record Linea(UUID unidadId, int bultos) {
    }

    private final JdbcTemplate jdbc;

    public DespachoLineas(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void guardar(UUID despachoId, List<Linea> lineas) {
        for (Linea l : lineas) {
            jdbc.update("INSERT INTO despacho_detalle (despacho_id, unidad_id, bultos_retirados) VALUES (?, ?, ?)",
                    despachoId, l.unidadId(), l.bultos());
        }
    }

    public List<Linea> de(UUID despachoId) {
        return jdbc.query("""
                SELECT d.unidad_id, d.bultos_retirados FROM despacho_detalle d
                JOIN unidades_logisticas u ON u.id = d.unidad_id
                WHERE d.despacho_id = ? ORDER BY u.codigo_corto
                """, (rs, i) -> new Linea(rs.getObject("unidad_id", UUID.class), rs.getInt("bultos_retirados")),
                despachoId);
    }
}
