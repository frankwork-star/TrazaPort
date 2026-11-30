package cl.trazaport.recepciones;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.parametros.ParametroService;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * T-048 / RN-19: un comprobante nunca se edita; se reemplaza. El reemplazo exige referencia de autorización de
 * Aduanas y motivo, conserva el número y la fecha de emisión, sube la versión y deja anulada la anterior. Las
 * unidades de la recepción pasan a apuntar a la versión vigente.
 */
@Service
public class ComprobanteService {

    /** Fila tal como está en la base (el número aún sin formato). */
    record Fila(UUID id, UUID recepcionId, long numero, int version, String tipoPeso, BigDecimal pesoKg, int bultos,
            String ref, String motivo, boolean anulado, UUID reemplazaA, Instant fechaEmision) {
    }

    private static final String COLUMNAS = """
            id, recepcion_id, numero, version, tipo_peso, peso_kg, bultos, ref_autorizacion_aduana, motivo, anulado,
            reemplaza_a, fecha_emision""";

    private static final RowMapper<Fila> MAPEO = (rs, n) -> new Fila(rs.getObject("id", UUID.class),
            rs.getObject("recepcion_id", UUID.class), rs.getLong("numero"), rs.getInt("version"),
            rs.getString("tipo_peso"), rs.getBigDecimal("peso_kg"), rs.getInt("bultos"),
            rs.getString("ref_autorizacion_aduana"), rs.getString("motivo"), rs.getBoolean("anulado"),
            rs.getObject("reemplaza_a", UUID.class), rs.getTimestamp("fecha_emision").toInstant());

    private final JdbcTemplate jdbc;
    private final ParametroService parametros;
    private final AuditoriaService auditoria;

    public ComprobanteService(JdbcTemplate jdbc, ParametroService parametros, AuditoriaService auditoria) {
        this.jdbc = jdbc;
        this.parametros = parametros;
        this.auditoria = auditoria;
    }

    @Transactional
    public ComprobanteVersionDto reemplazar(UUID id, ReemplazoComprobanteSolicitud s, UUID usuarioId) {
        Fila actual = leerBloqueado(id).orElseThrow(() -> new ReglaNegocioException("RN_NO_ENCONTRADO",
                "El comprobante no existe.", HttpStatus.NOT_FOUND));
        if (actual.anulado()) {
            throw new ReglaNegocioException("RN_COMPROBANTE_REEMPLAZO",
                    "Este comprobante ya fue reemplazado: reemplaza la versión vigente.");
        }
        String ref = s.refAutorizacionAduana().trim();
        String motivo = s.motivo().trim();
        if (ref.isEmpty() || motivo.isEmpty()) {
            throw new ReglaNegocioException("RN_COMPROBANTE_REEMPLAZO",
                    "El reemplazo exige referencia de autorización de Aduanas y motivo.");
        }
        if (!cambia(actual, s)) {
            throw new ReglaNegocioException("RN_COMPROBANTE_REEMPLAZO",
                    "El reemplazo no cambia el tipo de peso, el peso ni los bultos.");
        }

        UUID nuevoId = UUID.randomUUID();
        int version = actual.version() + 1;
        insertar(nuevoId, actual, version, s, ref, motivo);
        if (anular(actual.id()) == 0) {
            throw new ReglaNegocioException("RN_COMPROBANTE_REEMPLAZO",
                    "El comprobante cambió mientras lo reemplazabas: recarga e intenta de nuevo.", HttpStatus.CONFLICT);
        }
        reasignarUnidades(actual.id(), nuevoId);

        auditoria.registrar("COMPROBANTE_REEMPLAZADO", "comprobante", nuevoId.toString(),
                Map.of("version", actual.version(), "tipoPeso", actual.tipoPeso(), "pesoKg", actual.pesoKg().toPlainString(),
                        "bultos", actual.bultos()),
                Map.of("version", version, "tipoPeso", s.tipoPeso(), "pesoKg", s.pesoKg().toPlainString(),
                        "bultos", s.bultos(), "refAutorizacion", ref, "motivo", motivo, "usuario", usuarioId.toString()));
        return a(leer(nuevoId).orElseThrow());
    }

    @Transactional(readOnly = true)
    public List<ComprobanteVersionDto> versiones(UUID recepcionId) {
        return jdbc.query("SELECT " + COLUMNAS + " FROM comprobantes_recepcion WHERE recepcion_id = ? ORDER BY version DESC",
                MAPEO, recepcionId).stream().map(this::a).toList();
    }

    // ------------------------------------------------------------------ reglas puras

    static boolean cambia(Fila actual, ReemplazoComprobanteSolicitud s) {
        return !actual.tipoPeso().equals(s.tipoPeso()) || actual.pesoKg().compareTo(s.pesoKg()) != 0
                || actual.bultos() != s.bultos();
    }

    String formatear(long numero) {
        return parametros.valor("prefijo_comprobante").orElse("CR") + "-" + String.format("%06d", numero);
    }

    ComprobanteVersionDto a(Fila f) {
        return new ComprobanteVersionDto(f.id(), f.recepcionId(), formatear(f.numero()), f.version(), f.tipoPeso(),
                f.pesoKg(), f.bultos(), f.ref(), f.motivo(), f.anulado(), f.reemplazaA(), f.fechaEmision());
    }

    // ------------------------------------------------------------------ acceso a datos (se sobrescriben en los tests)

    protected Optional<Fila> leer(UUID id) {
        return jdbc.query("SELECT " + COLUMNAS + " FROM comprobantes_recepcion WHERE id = ?", MAPEO, id).stream().findFirst();
    }

    /** FOR UPDATE: dos reemplazos simultáneos del mismo comprobante se serializan y el segundo ve «anulado». */
    protected Optional<Fila> leerBloqueado(UUID id) {
        return jdbc.query("SELECT " + COLUMNAS + " FROM comprobantes_recepcion WHERE id = ? FOR UPDATE", MAPEO, id)
                .stream().findFirst();
    }

    protected void insertar(UUID nuevoId, Fila origen, int version, ReemplazoComprobanteSolicitud s, String ref,
            String motivo) {
        jdbc.update("""
                INSERT INTO comprobantes_recepcion (id, recepcion_id, numero, version, reemplaza_a, tipo_peso, peso_kg,
                                                    bultos, ref_autorizacion_aduana, motivo, anulado, fecha_emision)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, false, ?)
                """, nuevoId, origen.recepcionId(), origen.numero(), version, origen.id(), s.tipoPeso(), s.pesoKg(),
                s.bultos(), ref, motivo, Timestamp.from(origen.fechaEmision()));
    }

    protected int anular(UUID id) {
        return jdbc.update("UPDATE comprobantes_recepcion SET anulado = true WHERE id = ? AND anulado = false", id);
    }

    protected void reasignarUnidades(UUID anteriorId, UUID nuevoId) {
        jdbc.update("UPDATE unidades_logisticas SET comprobante_id = ?, version = version + 1 WHERE comprobante_id = ?",
                nuevoId, anteriorId);
    }
}
