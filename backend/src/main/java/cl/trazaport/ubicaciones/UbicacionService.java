package cl.trazaport.ubicaciones;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import cl.trazaport.common.Pagina;
import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** T-021: ubicaciones, tipos de zona, capacidad y generación masiva por rango. */
@Service
@Transactional(noRollbackFor = ReglaNegocioException.class)
public class UbicacionService {

    static final Set<String> TIPOS_ZONA = Set.of("NORMAL", "INSPECCION", "RETENIDA", "SUBASTA", "DESPACHO");
    static final int MAXIMO_POR_GENERACION = 2000;

    private final UbicacionRepository repo;
    private final AuditoriaService auditoria;

    public UbicacionService(UbicacionRepository repo, AuditoriaService auditoria) {
        this.repo = repo;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true)
    public Pagina<UbicacionDto> listar(String q, String tipoZona, boolean soloActivas, Pageable pageable) {
        String patron = "%" + (q == null ? "" : q.trim().toUpperCase(Locale.ROOT)) + "%";
        String tipo = tipoZona == null ? "" : tipoZona.trim().toUpperCase(Locale.ROOT);
        return Pagina.de(repo.buscar(patron, tipo, soloActivas, pageable), UbicacionDto::de);
    }

    @Transactional(readOnly = true)
    public UbicacionDto obtener(UUID id) {
        return UbicacionDto.de(buscar(id));
    }

    public UbicacionDto crear(UbicacionSolicitud s) {
        String tipo = tipoValido(s.tipoZona());
        String zona = s.zona().trim().toUpperCase(Locale.ROOT);
        String codigo = Ubicacion.construirCodigo(zona, s.fila(), s.posicion(), s.nivel());
        if (repo.existsByCodigo(codigo)) {
            throw duplicada(codigo);
        }
        Ubicacion u = repo.save(Ubicacion.nueva(tipo, zona, s.fila(), s.posicion(), s.nivel(), s.capacidad()));
        auditoria.registrar("UBICACION_CREADA", "ubicacion", u.getId().toString(), null, snapshot(u));
        return UbicacionDto.de(u);
    }

    public UbicacionDto actualizar(UUID id, UbicacionSolicitud s) {
        Ubicacion u = buscar(id);
        String tipo = tipoValido(s.tipoZona());
        String zona = s.zona().trim().toUpperCase(Locale.ROOT);
        String codigo = Ubicacion.construirCodigo(zona, s.fila(), s.posicion(), s.nivel());
        if (repo.existsByCodigoAndIdNot(codigo, id)) {
            throw duplicada(codigo);
        }
        Map<String, Object> antes = snapshot(u);
        u.definir(tipo, zona, s.fila(), s.posicion(), s.nivel(), s.capacidad());
        u = repo.save(u);
        auditoria.registrar("UBICACION_ACTUALIZADA", "ubicacion", id.toString(), antes, snapshot(u));
        return UbicacionDto.de(u);
    }

    public UbicacionDto cambiarActiva(UUID id, boolean activa) {
        Ubicacion u = buscar(id);
        Map<String, Object> antes = snapshot(u);
        u.setActiva(activa);
        u = repo.save(u);
        auditoria.registrar(activa ? "UBICACION_ACTIVADA" : "UBICACION_DESACTIVADA", "ubicacion", id.toString(),
                antes, snapshot(u));
        return UbicacionDto.de(u);
    }

    /** Todo o nada: si algún código ya existe no se crea ninguno y se informa cuáles chocan. */
    public List<UbicacionDto> generar(GenerarSolicitud s) {
        String tipo = tipoValido(s.tipoZona());
        String zona = s.zona().trim().toUpperCase(Locale.ROOT);
        if (s.filaDesde() > s.filaHasta() || s.posicionDesde() > s.posicionHasta() || s.nivelDesde() > s.nivelHasta()) {
            throw new ReglaNegocioException("RN_UBICACION_RANGO_INVALIDO",
                    "En cada rango, el valor inicial no puede ser mayor que el final.");
        }
        long total = (long) (s.filaHasta() - s.filaDesde() + 1) * (s.posicionHasta() - s.posicionDesde() + 1)
                * (s.nivelHasta() - s.nivelDesde() + 1);
        if (total > MAXIMO_POR_GENERACION) {
            throw new ReglaNegocioException("RN_UBICACION_RANGO_EXCESIVO",
                    "El rango genera " + total + " ubicaciones; el máximo por operación es " + MAXIMO_POR_GENERACION + ".");
        }

        List<Ubicacion> nuevas = new ArrayList<>((int) total);
        for (int f = s.filaDesde(); f <= s.filaHasta(); f++) {
            for (int p = s.posicionDesde(); p <= s.posicionHasta(); p++) {
                for (int n = s.nivelDesde(); n <= s.nivelHasta(); n++) {
                    nuevas.add(Ubicacion.nueva(tipo, zona, f, p, n, s.capacidad()));
                }
            }
        }

        List<String> codigos = nuevas.stream().map(Ubicacion::getCodigo).toList();
        List<String> repetidos = repo.codigosExistentes(codigos);
        if (!repetidos.isEmpty()) {
            String muestra = String.join(", ", repetidos.stream().sorted().limit(10).toList());
            throw new ReglaNegocioException("RN_UBICACION_DUPLICADA",
                    "Ya existen " + repetidos.size() + " de esos códigos (por ejemplo: " + muestra
                            + "). No se creó ninguna ubicación.", HttpStatus.CONFLICT);
        }

        List<Ubicacion> guardadas = repo.saveAll(nuevas);
        Map<String, Object> resumen = new LinkedHashMap<>();
        resumen.put("zona", zona);
        resumen.put("tipoZona", tipo);
        resumen.put("cantidad", guardadas.size());
        resumen.put("primera", guardadas.get(0).getCodigo());
        resumen.put("ultima", guardadas.get(guardadas.size() - 1).getCodigo());
        resumen.put("capacidad", s.capacidad());
        auditoria.registrar("UBICACIONES_GENERADAS", "ubicacion", null, null, resumen);
        return guardadas.stream().map(UbicacionDto::de).toList();
    }

    private Ubicacion buscar(UUID id) {
        return repo.findById(id).orElseThrow(() ->
                new ReglaNegocioException("UBICACION_NO_ENCONTRADA", "La ubicación no existe.", HttpStatus.NOT_FOUND));
    }

    private static String tipoValido(String entrada) {
        String tipo = entrada.trim().toUpperCase(Locale.ROOT);
        if (!TIPOS_ZONA.contains(tipo)) {
            throw new ReglaNegocioException("RN_UBICACION_TIPO_INVALIDO",
                    "El tipo de zona no es válido. Usa: NORMAL, INSPECCION, RETENIDA, SUBASTA o DESPACHO.");
        }
        return tipo;
    }

    private static ReglaNegocioException duplicada(String codigo) {
        return new ReglaNegocioException("RN_UBICACION_DUPLICADA", "Ya existe la ubicación " + codigo + ".",
                HttpStatus.CONFLICT);
    }

    private static Map<String, Object> snapshot(Ubicacion u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("codigo", u.getCodigo());
        m.put("tipoZona", u.getTipoZona());
        m.put("capacidad", u.getCapacidad());
        m.put("activa", u.isActiva());
        return m;
    }
}
