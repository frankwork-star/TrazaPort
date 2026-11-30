package cl.trazaport.reportes;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.codigo.CodigoService;
import cl.trazaport.common.error.ReglaNegocioException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Épica 8 (T-080, T-081, T-082): informes de solo lectura para Aduanas y la operación. Cada informe se puede
 * pedir como JSON o como CSV; cada exportación CSV queda en la auditoría.
 */
@Service
public class InformeService {

    static final ZoneId ZONA = ZoneId.of("America/Santiago");
    /** Tope de filas por informe, para no ahogar la base ni el navegador. */
    static final int LIMITE = 5000;

    private final JdbcTemplate jdbc;
    private final AuditoriaService auditoria;
    private final Clock clock;

    public InformeService(JdbcTemplate jdbc, AuditoriaService auditoria, Clock clock) {
        this.jdbc = jdbc;
        this.auditoria = auditoria;
        this.clock = clock;
    }

    LocalDate hoy() {
        return LocalDate.now(clock.withZone(ZONA));
    }

    static void validarRango(LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new ReglaNegocioException("RN_REPORTE_RANGO", "La fecha «desde» no puede ser posterior a «hasta».");
        }
    }

    private static Timestamp inicio(LocalDate d) {
        return Timestamp.from(d.atStartOfDay(ZONA).toInstant());
    }

    /** Fin exclusivo: el día «hasta» se incluye completo. */
    private static Timestamp finExclusivo(LocalDate d) {
        return Timestamp.from(d.plusDays(1).atStartOfDay(ZONA).toInstant());
    }

    // ------------------------------------------------------------------ T-080

    @Transactional(readOnly = true)
    public List<FaltanteSobranteFila> faltantesSobrantes(LocalDate desde, LocalDate hasta) {
        validarRango(desde, hasta);
        StringBuilder sql = new StringBuilder("""
                SELECT COALESCE(d.manifiesto, dp.manifiesto) AS manifiesto, d.numero AS documento,
                       c.razon_social AS cliente,
                       COALESCE(SUM(CASE WHEN i.tipo = 'FALTANTE' THEN ABS(COALESCE(i.bultos_diferencia, 0)) END), 0) AS b_falt,
                       COALESCE(SUM(CASE WHEN i.tipo = 'SOBRANTE' THEN ABS(COALESCE(i.bultos_diferencia, 0)) END), 0) AS b_sob,
                       COALESCE(SUM(CASE WHEN i.tipo = 'FALTANTE' THEN ABS(COALESCE(i.kilos_diferencia, 0)) END), 0) AS k_falt,
                       COALESCE(SUM(CASE WHEN i.tipo = 'SOBRANTE' THEN ABS(COALESCE(i.kilos_diferencia, 0)) END), 0) AS k_sob,
                       count(*) AS incidencias
                  FROM incidencias i
                  LEFT JOIN recepciones r ON r.id = i.recepcion_id
                  LEFT JOIN unidades_logisticas u ON u.id = i.unidad_id
                  LEFT JOIN documentos_transporte d ON d.id = COALESCE(i.documento_id, r.documento_id, u.documento_id)
                  LEFT JOIN documentos_transporte dp ON dp.id = d.documento_padre_id
                  LEFT JOIN clientes c ON c.id = d.cliente_id
                 WHERE i.tipo IN ('FALTANTE', 'SOBRANTE')
                """);
        List<Object> args = new ArrayList<>();
        if (desde != null) {
            sql.append(" AND i.creado_en >= ?");
            args.add(inicio(desde));
        }
        if (hasta != null) {
            sql.append(" AND i.creado_en < ?");
            args.add(finExclusivo(hasta));
        }
        sql.append(" GROUP BY d.id, COALESCE(d.manifiesto, dp.manifiesto), d.numero, c.razon_social")
                .append(" ORDER BY COALESCE(d.manifiesto, dp.manifiesto) NULLS LAST, d.numero NULLS LAST")
                .append(" LIMIT ").append(LIMITE);
        return jdbc.query(sql.toString(), (rs, n) -> new FaltanteSobranteFila(rs.getString("manifiesto"),
                rs.getString("documento"), rs.getString("cliente"), rs.getLong("b_falt"), rs.getLong("b_sob"),
                rs.getBigDecimal("k_falt"), rs.getBigDecimal("k_sob"), rs.getLong("incidencias")), args.toArray());
    }

    @Transactional
    public String faltantesSobrantesCsv(LocalDate desde, LocalDate hasta) {
        List<FaltanteSobranteFila> filas = faltantesSobrantes(desde, hasta);
        registrarExportacion("faltantes-sobrantes", desde, hasta, filas.size());
        return Csv.generar(
                List.of("Manifiesto", "Documento", "Cliente", "Bultos faltantes", "Bultos sobrantes", "Kilos faltantes",
                        "Kilos sobrantes", "Incidencias"),
                filas.stream().map(f -> List.<Object>of(nvl(f.manifiesto()), nvl(f.documento(), "Sin documento"),
                        nvl(f.cliente()), f.bultosFaltantes(), f.bultosSobrantes(), f.kilosFaltantes(),
                        f.kilosSobrantes(), f.incidencias())).toList());
    }

    // ------------------------------------------------------------------ T-081

    /** Unidades aún en depósito cuya fecha límite (o la prórroga, RN-06) ya pasó. «desde/hasta» filtran esa fecha. */
    @Transactional(readOnly = true)
    public List<SubastableFila> subastables(LocalDate desde, LocalDate hasta) {
        validarRango(desde, hasta);
        LocalDate hoy = hoy();
        StringBuilder sql = new StringBuilder("""
                SELECT u.id, u.codigo_corto, u.descripcion, c.razon_social AS cliente, d.numero AS documento,
                       u.bultos, u.peso_kg, u.fecha_recepcion, COALESCE(u.prorroga_hasta, u.fecha_limite_deposito) AS limite,
                       ub.codigo AS ubicacion
                  FROM unidades_logisticas u
                  LEFT JOIN clientes c ON c.id = u.cliente_id
                  LEFT JOIN documentos_transporte d ON d.id = u.documento_id
                  LEFT JOIN ubicaciones ub ON ub.id = u.ubicacion_id
                 WHERE u.estado_operativo <> 'DESPACHADA'
                   AND ? > COALESCE(u.prorroga_hasta, u.fecha_limite_deposito)
                """);
        List<Object> args = new ArrayList<>();
        args.add(Date.valueOf(hoy));
        if (desde != null) {
            sql.append(" AND COALESCE(u.prorroga_hasta, u.fecha_limite_deposito) >= ?");
            args.add(Date.valueOf(desde));
        }
        if (hasta != null) {
            sql.append(" AND COALESCE(u.prorroga_hasta, u.fecha_limite_deposito) <= ?");
            args.add(Date.valueOf(hasta));
        }
        sql.append(" ORDER BY limite, u.codigo_corto LIMIT ").append(LIMITE);
        return jdbc.query(sql.toString(), (rs, n) -> {
            LocalDate limite = rs.getDate("limite").toLocalDate();
            return new SubastableFila(rs.getObject("id", UUID.class), CodigoService.formatear(rs.getString("codigo_corto")),
                    rs.getString("descripcion"), rs.getString("cliente"), rs.getString("documento"), rs.getInt("bultos"),
                    rs.getBigDecimal("peso_kg"), rs.getDate("fecha_recepcion").toLocalDate(), limite,
                    ChronoUnit.DAYS.between(limite, hoy), rs.getString("ubicacion"));
        }, args.toArray());
    }

    @Transactional
    public String subastablesCsv(LocalDate desde, LocalDate hasta) {
        List<SubastableFila> filas = subastables(desde, hasta);
        registrarExportacion("subastables", desde, hasta, filas.size());
        return Csv.generar(
                List.of("Código", "Descripción", "Cliente", "Documento", "Bultos", "Peso kg", "Fecha recepción",
                        "Fecha límite", "Días vencida", "Ubicación"),
                filas.stream().map(f -> List.<Object>of(f.codigo(), nvl(f.descripcion()), nvl(f.cliente()),
                        nvl(f.documento(), "Sin documento"), f.bultos(), f.pesoKg(), f.fechaRecepcion(), f.fechaLimite(),
                        f.diasVencida(), nvl(f.ubicacion()))).toList());
    }

    // ------------------------------------------------------------------ T-082

    /** Mercancías recepcionadas en el rango; con {@code soloNoEntregadas} deja solo las que siguen en el recinto. */
    @Transactional(readOnly = true)
    public List<RecepcionadaFila> recepcionadas(LocalDate desde, LocalDate hasta, boolean soloNoEntregadas) {
        validarRango(desde, hasta);
        StringBuilder sql = new StringBuilder("""
                SELECT u.id, u.codigo_corto, u.descripcion, c.razon_social AS cliente, d.numero AS documento,
                       u.bultos, u.peso_kg, u.fecha_recepcion, u.estado_operativo
                  FROM unidades_logisticas u
                  LEFT JOIN clientes c ON c.id = u.cliente_id
                  LEFT JOIN documentos_transporte d ON d.id = u.documento_id
                 WHERE 1 = 1
                """);
        List<Object> args = new ArrayList<>();
        if (desde != null) {
            sql.append(" AND u.fecha_recepcion >= ?");
            args.add(Date.valueOf(desde));
        }
        if (hasta != null) {
            sql.append(" AND u.fecha_recepcion <= ?");
            args.add(Date.valueOf(hasta));
        }
        if (soloNoEntregadas) {
            sql.append(" AND u.estado_operativo <> 'DESPACHADA'");
        }
        sql.append(" ORDER BY u.fecha_recepcion, u.codigo_corto LIMIT ").append(LIMITE);
        return jdbc.query(sql.toString(), (rs, n) -> new RecepcionadaFila(rs.getObject("id", UUID.class),
                CodigoService.formatear(rs.getString("codigo_corto")), rs.getString("descripcion"),
                rs.getString("cliente"), rs.getString("documento"), rs.getInt("bultos"), rs.getBigDecimal("peso_kg"),
                rs.getDate("fecha_recepcion").toLocalDate(), rs.getString("estado_operativo"),
                "DESPACHADA".equals(rs.getString("estado_operativo"))), args.toArray());
    }

    @Transactional
    public String recepcionadasCsv(LocalDate desde, LocalDate hasta, boolean soloNoEntregadas) {
        List<RecepcionadaFila> filas = recepcionadas(desde, hasta, soloNoEntregadas);
        registrarExportacion(soloNoEntregadas ? "no-entregadas" : "recepcionadas", desde, hasta, filas.size());
        return Csv.generar(
                List.of("Código", "Descripción", "Cliente", "Documento", "Bultos", "Peso kg", "Fecha recepción",
                        "Estado operativo", "Entregada"),
                filas.stream().map(f -> List.<Object>of(f.codigo(), nvl(f.descripcion()), nvl(f.cliente()),
                        nvl(f.documento(), "Sin documento"), f.bultos(), f.pesoKg(), f.fechaRecepcion(),
                        f.estadoOperativo(), f.entregada() ? "Sí" : "No")).toList());
    }

    // ------------------------------------------------------------------ utilidades

    /** La exportación de datos sale del sistema: queda registrada (quién, qué informe, filtros, cuántas filas). */
    private void registrarExportacion(String informe, LocalDate desde, LocalDate hasta, int filas) {
        auditoria.registrar("REPORTE_EXPORTADO", "reporte", informe, null,
                Map.of("desde", String.valueOf(desde), "hasta", String.valueOf(hasta), "filas", filas));
    }

    private static String nvl(String s) {
        return s == null ? "" : s;
    }

    private static String nvl(String s, String porDefecto) {
        return s == null ? porDefecto : s;
    }

}
