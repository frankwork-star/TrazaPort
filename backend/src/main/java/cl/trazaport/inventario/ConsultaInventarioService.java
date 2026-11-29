package cl.trazaport.inventario;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import cl.trazaport.auth.UsuarioAutenticado;
import cl.trazaport.clientes.Cliente;
import cl.trazaport.clientes.ClienteRepository;
import cl.trazaport.common.Pagina;
import cl.trazaport.common.codigo.CodigoService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.documentos.Documento;
import cl.trazaport.documentos.DocumentoRepository;
import cl.trazaport.parametros.ParametroService;
import cl.trazaport.ubicaciones.Ubicacion;
import cl.trazaport.ubicaciones.UbicacionRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** T-050 / T-052: búsqueda, detalle e historial de unidades. RN-16: un CLIENTE solo ve lo suyo (404 si no). */
@Service
@Transactional(readOnly = true)
public class ConsultaInventarioService {

    static final ZoneId ZONA = ZoneId.of("America/Santiago");
    private static final UUID NADA = new UUID(0, 0);

    private final UnidadRepository unidades;
    private final DocumentoRepository documentos;
    private final ClienteRepository clientes;
    private final UbicacionRepository ubicaciones;
    private final ParametroService parametros;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public ConsultaInventarioService(UnidadRepository unidades, DocumentoRepository documentos,
            ClienteRepository clientes, UbicacionRepository ubicaciones, ParametroService parametros,
            JdbcTemplate jdbc, Clock clock) {
        this.unidades = unidades;
        this.documentos = documentos;
        this.clientes = clientes;
        this.ubicaciones = ubicaciones;
        this.parametros = parametros;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    static boolean esCliente(UsuarioAutenticado actor) {
        return "CLIENTE".equals(actor.rol());
    }

    public Pagina<UnidadDto> buscar(String q, String estadoOperativo, String estadoAduanero, UUID documentoId,
            UUID clienteId, UUID ubicacionId, UsuarioAutenticado actor, Pageable pageable) {
        // RN-16: para un CLIENTE el filtro por cliente es el suyo y no se puede cambiar.
        UUID cliente = esCliente(actor) ? actor.clienteId() : clienteId;
        if (esCliente(actor) && cliente == null) {
            return new Pagina<>(List.of(), pageable.getPageNumber(), pageable.getPageSize(), 0);
        }
        String limpio = q == null ? "" : q.trim().toUpperCase().replace("-", "").replace(" ", "");
        var pagina = unidades.buscar("%" + limpio + "%", valor(estadoOperativo), valor(estadoAduanero),
                documentoId == null, documentoId == null ? NADA : documentoId, cliente == null,
                cliente == null ? NADA : cliente, ubicacionId == null, ubicacionId == null ? NADA : ubicacionId,
                pageable);
        List<UnidadDto> dtos = aDtos(pagina.getContent());
        return new Pagina<>(dtos, pagina.getNumber(), pagina.getSize(), pagina.getTotalElements());
    }

    public UnidadDto obtener(UUID id, UsuarioAutenticado actor) {
        return aDtos(List.of(cargar(id, actor))).get(0);
    }

    /** Código corto (con verificador), código externo o SSCC. Solo personal. */
    public UnidadDto porCodigo(String entrada) {
        return aDtos(List.of(resolver(entrada))).get(0);
    }

    /** Para MovimientoService (otro paquete). */
    public UnidadLogistica resolverPublico(String entrada) {
        return resolver(entrada);
    }

    public UnidadLogistica cargarParaMover(UUID id, UsuarioAutenticado actor) {
        return cargar(id, actor);
    }

    UnidadLogistica resolver(String entrada) {
        String crudo = entrada == null ? "" : entrada.trim();
        String normal = crudo.toUpperCase().replace("-", "").replace(" ", "");
        if (CodigoService.esValido(normal)) {
            Optional<UnidadLogistica> u = unidades.findByCodigoCorto(normal);
            if (u.isPresent()) {
                return u.get();
            }
        }
        if (normal.matches("\\d{18}")) {
            Optional<UnidadLogistica> u = unidades.findBySscc(normal);
            if (u.isPresent()) {
                return u.get();
            }
        }
        Optional<UnidadLogistica> externo = unidades.findByCodigoExterno(crudo);
        if (externo.isPresent()) {
            return externo.get();
        }
        if (normal.length() == CodigoService.LARGO && !CodigoService.esValido(normal)
                && normal.chars().allMatch(c -> CodigoService.ALFABETO_PUBLICO.indexOf(c) >= 0)) {
            // Tiene forma de código corto pero el verificador no cuadra: error de digitación, no "no existe".
            throw new ReglaNegocioException("RN_CODIGO_INVALIDO",
                    "Código mal digitado: revisa los caracteres e inténtalo de nuevo.");
        }
        throw noEncontrada();
    }

    public List<EventoDto> historial(UUID id, UsuarioAutenticado actor) {
        cargar(id, actor);
        return jdbc.query("""
                SELECT e.id, e.tipo_evento, uo.codigo AS origen_ubic, ud.codigo AS destino_ubic, us.nombre_completo,
                       e.equipo, e.documento_ref, e.observaciones, e.origen, e.fecha_hora_evento, e.fecha_hora_registro
                FROM eventos_trazabilidad e
                LEFT JOIN ubicaciones uo ON uo.id = e.ubicacion_origen_id
                LEFT JOIN ubicaciones ud ON ud.id = e.ubicacion_destino_id
                LEFT JOIN usuarios us ON us.id = e.usuario_id
                WHERE e.unidad_id = ?
                ORDER BY e.fecha_hora_registro, e.id
                """, (rs, i) -> new EventoDto(rs.getLong("id"), rs.getString("tipo_evento"),
                rs.getString("origen_ubic"), rs.getString("destino_ubic"), rs.getString("nombre_completo"),
                rs.getString("equipo"), rs.getString("documento_ref"), rs.getString("observaciones"),
                rs.getString("origen"), instante(rs.getTimestamp("fecha_hora_evento")),
                instante(rs.getTimestamp("fecha_hora_registro"))), id);
    }

    private static java.time.Instant instante(Timestamp t) {
        return t == null ? null : t.toInstant();
    }

    UnidadLogistica cargar(UUID id, UsuarioAutenticado actor) {
        UnidadLogistica u = unidades.findById(id).orElseThrow(ConsultaInventarioService::noEncontrada);
        if (esCliente(actor) && (actor.clienteId() == null || !actor.clienteId().equals(u.getClienteId()))) {
            throw noEncontrada(); // 404, no 403: no se revela que existe
        }
        return u;
    }

    static ReglaNegocioException noEncontrada() {
        return new ReglaNegocioException("RN_NO_ENCONTRADO", "No se encontró la unidad.", HttpStatus.NOT_FOUND);
    }

    private static String valor(String v) {
        return v == null ? "" : v;
    }

    /** Unidades en depósito con al menos el primer umbral (o el nivel pedido), de más a menos días. */
    public List<UnidadDto> permanencia(int nivelMinimo) {
        List<Integer> umbrales = umbrales();
        int piso = Math.max(nivelMinimo, umbrales.get(0));
        LocalDate hoy = hoy();
        List<UnidadDto> todas = aDtos(unidades.enDepositoDesde(hoy.minusDays(umbrales.get(0))));
        return todas.stream()
                .filter(d -> d.nivelAlerta() >= piso || (nivelMinimo == 0 && d.nivelAlerta() > 0))
                .sorted(java.util.Comparator.comparingLong(UnidadDto::diasEnDeposito).reversed())
                .toList();
    }

    public LocalDate hoy() {
        return LocalDate.now(clock.withZone(ZONA));
    }

    public List<Integer> umbrales() {
        return Permanencia.umbrales(parametros.valor("alerta_permanencia_dias").orElse(null));
    }

    List<UnidadDto> aDtos(List<UnidadLogistica> lista) {
        Set<UUID> docIds = lista.stream().map(UnidadLogistica::getDocumentoId).filter(x -> x != null).collect(Collectors.toSet());
        Set<UUID> cliIds = lista.stream().map(UnidadLogistica::getClienteId).filter(x -> x != null).collect(Collectors.toSet());
        Set<UUID> ubiIds = lista.stream().map(UnidadLogistica::getUbicacionId).filter(x -> x != null).collect(Collectors.toSet());
        Map<UUID, String> docs = new HashMap<>();
        documentos.findAllById(docIds).forEach((Documento d) -> docs.put(d.getId(), d.getNumero()));
        Map<UUID, String> clis = new HashMap<>();
        clientes.findAllById(cliIds).forEach((Cliente c) -> clis.put(c.getId(), c.getRazonSocial()));
        Map<UUID, String> ubis = new HashMap<>();
        ubicaciones.findAllById(ubiIds).forEach((Ubicacion x) -> ubis.put(x.getId(), x.getCodigo()));
        LocalDate hoy = hoy();
        List<Integer> umbrales = umbrales();
        return lista.stream().map(u -> UnidadDto.de(u, docs.get(u.getDocumentoId()), clis.get(u.getClienteId()),
                ubis.get(u.getUbicacionId()), hoy, umbrales)).toList();
    }
}
