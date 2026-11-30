package cl.trazaport.ingresos;

import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import cl.trazaport.common.error.ReglaNegocioException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * T-035: ayuda a portería a encontrar el ingreso esperado. Sin texto de búsqueda lista lo que se espera en una
 * ventana de fechas y aún no llega; con texto busca por BL (master o house), número de contenedor o patente de un
 * camión ya recepcionado, y muestra el estado de cada resultado.
 */
@Service
@Transactional(readOnly = true)
public class IngresoEsperadoService {

    static final ZoneId ZONA = ZoneId.of("America/Santiago");
    static final int LIMITE = 50;
    /** Ventana por defecto cuando no se indican fechas: desde hace 3 días (atrasados) hasta 7 días adelante. */
    static final int DIAS_ATRAS = 3;
    static final int DIAS_ADELANTE = 7;

    private final JdbcTemplate jdbc;
    private final Clock clock;

    public IngresoEsperadoService(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** «ab-cd 12» → «ABCD12»: la patente se compara sin guiones, puntos ni espacios. */
    static String normalizarPatente(String texto) {
        return texto == null ? "" : texto.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    /** Escapa % _ \ para usar el texto dentro de un LIKE ... ESCAPE '\'. */
    static String escaparLike(String texto) {
        return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    static String estadoIngreso(LocalDate arribo, LocalDate hoy, long recepciones) {
        if (recepciones > 0) {
            return "RECIBIDO";
        }
        return arribo != null && arribo.isBefore(hoy) ? "ATRASADO" : "ESPERADO";
    }

    public List<IngresoEsperadoDto> buscar(String q, LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new ReglaNegocioException("RN_REPORTE_RANGO", "La fecha «desde» no puede ser posterior a «hasta».");
        }
        LocalDate hoy = LocalDate.now(clock.withZone(ZONA));
        String texto = q == null ? "" : q.trim();
        if (texto.length() > 40) {
            throw new ReglaNegocioException("RN_BUSQUEDA_LARGA", "El texto de búsqueda es demasiado largo.");
        }

        StringBuilder sql = new StringBuilder("""
                SELECT d.id, d.numero, d.tipo_operacion, c.razon_social AS cliente, d.fecha_arribo_estimada,
                       d.estado_aduanero, d.naviera, d.nave_viaje,
                       (SELECT string_agg(k.numero, ', ' ORDER BY k.numero) FROM contenedores k WHERE k.documento_id = d.id) AS contenedores,
                       (SELECT count(*) FROM recepciones r WHERE %1$s) AS recepciones,
                       (SELECT r.patente_camion FROM recepciones r WHERE %1$s
                         ORDER BY r.fecha_hora_registro DESC LIMIT 1) AS ultima_patente
                  FROM documentos_transporte d
                  JOIN clientes c ON c.id = d.cliente_id
                 WHERE d.tipo = 'MASTER'
                """.formatted(RECEPCION_DEL_DOCUMENTO));
        List<Object> args = new ArrayList<>();

        if (texto.isEmpty()) {
            LocalDate ini = desde != null ? desde : hoy.minusDays(DIAS_ATRAS);
            LocalDate fin = hasta != null ? hasta : hoy.plusDays(DIAS_ADELANTE);
            sql.append(" AND d.fecha_arribo_estimada BETWEEN ? AND ?");
            args.add(Date.valueOf(ini));
            args.add(Date.valueOf(fin));
            // Solo lo que aún no llega.
            sql.append(" AND NOT EXISTS (SELECT 1 FROM recepciones r WHERE ").append(RECEPCION_DEL_DOCUMENTO).append(")");
        } else {
            String like = "%" + escaparLike(texto.toUpperCase(Locale.ROOT)) + "%";
            String patente = normalizarPatente(texto);
            sql.append("""
                     AND (UPPER(d.numero) LIKE ? ESCAPE '\\'
                          OR EXISTS (SELECT 1 FROM contenedores k WHERE k.documento_id = d.id AND k.numero LIKE ? ESCAPE '\\')
                          OR EXISTS (SELECT 1 FROM documentos_transporte h WHERE h.documento_padre_id = d.id
                                      AND UPPER(h.numero) LIKE ? ESCAPE '\\')
                    """);
            args.add(like);
            args.add(like);
            args.add(like);
            if (patente.length() >= 4) {
                sql.append(" OR EXISTS (SELECT 1 FROM recepciones r WHERE (").append(RECEPCION_DEL_DOCUMENTO)
                        .append(") AND regexp_replace(upper(r.patente_camion), '[^A-Z0-9]', '', 'g') = ?)");
                args.add(patente);
            }
            sql.append(")");
            if (desde != null) {
                sql.append(" AND d.fecha_arribo_estimada >= ?");
                args.add(Date.valueOf(desde));
            }
            if (hasta != null) {
                sql.append(" AND d.fecha_arribo_estimada <= ?");
                args.add(Date.valueOf(hasta));
            }
        }
        sql.append(" ORDER BY d.fecha_arribo_estimada NULLS LAST, d.numero LIMIT ").append(LIMITE);

        return jdbc.query(sql.toString(), (rs, n) -> {
            LocalDate arribo = rs.getDate("fecha_arribo_estimada") == null ? null
                    : rs.getDate("fecha_arribo_estimada").toLocalDate();
            long recepciones = rs.getLong("recepciones");
            return new IngresoEsperadoDto(rs.getObject("id", UUID.class), rs.getString("numero"),
                    rs.getString("tipo_operacion"), rs.getString("cliente"), arribo, rs.getString("estado_aduanero"),
                    rs.getString("naviera"), rs.getString("nave_viaje"), rs.getString("contenedores"), recepciones,
                    rs.getString("ultima_patente"), estadoIngreso(arribo, hoy, recepciones));
        }, args.toArray());
    }

    /** Recepciones que corresponden al documento d: contra él, contra uno de sus House o de sus contenedores. */
    private static final String RECEPCION_DEL_DOCUMENTO = """
            r.documento_id = d.id
                 OR r.documento_id IN (SELECT h.id FROM documentos_transporte h WHERE h.documento_padre_id = d.id)
                 OR r.contenedor_id IN (SELECT k.id FROM contenedores k WHERE k.documento_id = d.id)""";
}
