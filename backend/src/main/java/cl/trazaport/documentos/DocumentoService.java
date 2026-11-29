package cl.trazaport.documentos;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import cl.trazaport.auth.UsuarioAutenticado;
import cl.trazaport.clientes.Cliente;
import cl.trazaport.clientes.ClienteRepository;
import cl.trazaport.common.Pagina;
import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.contenedores.ContenedorDto;
import cl.trazaport.contenedores.ContenedorRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * T-030 y T-032: documentos MASTER/HOUSE y autorización de retiro con doble control (RN-12).
 * RN-16: un usuario CLIENTE solo ve documentos de su cliente; si no corresponde, 404.
 */
@Service
@Transactional(noRollbackFor = ReglaNegocioException.class)
public class DocumentoService {

    private static final UUID NINGUNO = new UUID(0L, 0L);
    private static final ZoneId CHILE = ZoneId.of("America/Santiago");
    private static final Set<String> OPERACIONES = Set.of("IMPORTACION", "EXPORTACION");

    private final DocumentoRepository repo;
    private final ClienteRepository clientes;
    private final ContenedorRepository contenedores;
    private final AuditoriaService auditoria;
    private final ApplicationEventPublisher eventos;
    private final Clock clock;

    public DocumentoService(DocumentoRepository repo, ClienteRepository clientes, ContenedorRepository contenedores,
            AuditoriaService auditoria, ApplicationEventPublisher eventos, Clock clock) {
        this.repo = repo;
        this.clientes = clientes;
        this.contenedores = contenedores;
        this.auditoria = auditoria;
        this.eventos = eventos;
        this.clock = clock;
    }

    // ---------- lectura ----------

    @Transactional(readOnly = true)
    public Pagina<DocumentoDto> listar(String q, String tipo, String estado, UUID clienteId,
            UsuarioAutenticado actor, Pageable pageable) {
        String patron = "%" + (q == null ? "" : q.trim().toUpperCase(Locale.ROOT)) + "%";
        UUID filtroCliente = esCliente(actor) ? actor.clienteId() : clienteId;
        Page<Documento> pagina = repo.buscar(patron, mayus(tipo), mayus(estado), filtroCliente == null,
                filtroCliente == null ? NINGUNO : filtroCliente, pageable);
        Map<UUID, String> nombres = nombresDeClientes(pagina.getContent());
        return Pagina.de(pagina, d -> DocumentoDto.de(d, nombres.get(d.getClienteId())));
    }

    @Transactional(readOnly = true)
    public DocumentoDetalle obtener(UUID id, UsuarioAutenticado actor) {
        Documento d = visible(id, actor);
        List<Documento> hijos = repo.findByDocumentoPadreIdOrderByNumero(id);
        if (esCliente(actor)) {
            hijos = hijos.stream().filter(h -> h.getClienteId().equals(actor.clienteId())).toList();
        }
        List<Documento> todos = new ArrayList<>(hijos);
        todos.add(d);
        Map<UUID, String> nombres = nombresDeClientes(todos);

        List<ContenedorDto> conts = esCliente(actor) ? List.of()
                : contenedores.findByDocumentoIdIn(List.of(id)).stream()
                        .map(c -> ContenedorDto.de(c, d.getNumero())).toList();
        String padreNumero = d.getDocumentoPadreId() == null ? null
                : repo.findById(d.getDocumentoPadreId()).map(Documento::getNumero).orElse(null);

        int bultos = hijos.stream().mapToInt(Documento::getBultosDeclarados).sum();
        BigDecimal peso = hijos.stream().map(Documento::getPesoDeclaradoKg).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new DocumentoDetalle(DocumentoDto.de(d, nombres.get(d.getClienteId())), padreNumero,
                hijos.stream().map(h -> DocumentoDto.de(h, nombres.get(h.getClienteId()))).toList(),
                conts, bultos, peso);
    }

    // ---------- altas y cambios ----------

    public DocumentoDto crear(DocumentoSolicitud s) {
        Documento d = construir(s);
        d = repo.save(d);
        auditoria.registrar("DOCUMENTO_CREADO", "documento", d.getId().toString(), null, snapshot(d));
        return DocumentoDto.de(d, nombreCliente(d.getClienteId()));
    }

    /** Alta atómica de un MASTER con sus HOUSE: o se crea todo o no se crea nada. */
    public DocumentoDetalle crearConsolidado(ConsolidadoSolicitud c, UsuarioAutenticado actor) {
        DocumentoSolicitud m = c.master();
        if (!Documento.MASTER.equals(mayus(m.tipo())) || m.documentoPadreId() != null) {
            throw new ReglaNegocioException("RN_DOCUMENTO_TIPO_INVALIDO", "El documento principal debe ser un MASTER sin padre.");
        }
        validarHousesContraMaster(m.bultosDeclarados(), m.pesoDeclaradoKg(), c.houses());

        Set<String> numeros = new HashSet<>();
        numeros.add(normalizarNumero(m.numero()));
        for (HouseSolicitud h : c.houses()) {
            if (!numeros.add(normalizarNumero(h.numero()))) {
                throw duplicado(normalizarNumero(h.numero()));
            }
        }

        Documento master = repo.save(construir(m));
        auditoria.registrar("DOCUMENTO_CREADO", "documento", master.getId().toString(), null, snapshot(master));
        for (HouseSolicitud h : c.houses()) {
            DocumentoSolicitud hs = new DocumentoSolicitud(h.numero(), Documento.HOUSE, master.getId(), h.clienteId(),
                    m.agenteId(), m.manifiesto(), m.naviera(), m.naveViaje(), m.tipoOperacion(),
                    h.bultosDeclarados(), h.pesoDeclaradoKg(), h.volumenDeclaradoM3(), h.valorCifUsd(),
                    m.fechaArriboEstimada());
            Documento house = repo.save(construirHouseSinSumas(hs, master));
            auditoria.registrar("DOCUMENTO_CREADO", "documento", house.getId().toString(), null, snapshot(house));
        }
        return obtener(master.getId(), actor);
    }

    public DocumentoDto actualizar(UUID id, DocumentoSolicitud s) {
        Documento d = buscar(id);
        if (Documento.LIBERADO.equals(d.getEstadoAduanero())) {
            throw new ReglaNegocioException("RN_DOCUMENTO_BLOQUEADO",
                    "Un documento LIBERADO no se puede modificar.");
        }
        if (!d.getTipo().equals(mayus(s.tipo()))) {
            throw new ReglaNegocioException("RN_DOCUMENTO_TIPO_INMUTABLE", "El tipo de documento no se puede cambiar.");
        }
        if (!java.util.Objects.equals(d.getDocumentoPadreId(), s.documentoPadreId())) {
            throw new ReglaNegocioException("RN_DOCUMENTO_PADRE_INMUTABLE", "El MASTER de un HOUSE no se puede cambiar.");
        }
        String numero = normalizarNumero(s.numero());
        if (repo.existsByNumeroAndIdNot(numero, id)) {
            throw duplicado(numero);
        }
        validarComunes(s);

        // Los totales declarados deben seguir siendo coherentes con la jerarquía.
        if (d.esMaster()) {
            List<Documento> hijos = repo.findByDocumentoPadreIdOrderByNumero(id);
            validarMasterNoMenorQueHijos(s.bultosDeclarados(), s.pesoDeclaradoKg(), hijos);
        } else {
            Documento padre = buscar(d.getDocumentoPadreId());
            validarHijoContraPadre(padre, repo.findByDocumentoPadreIdOrderByNumero(padre.getId()), id,
                    s.bultosDeclarados(), s.pesoDeclaradoKg());
        }

        Map<String, Object> antes = snapshot(d);
        aplicar(d, s, numero);
        d = repo.save(d);
        auditoria.registrar("DOCUMENTO_ACTUALIZADO", "documento", id.toString(), antes, snapshot(d));
        return DocumentoDto.de(d, nombreCliente(d.getClienteId()));
    }

    // ---------- autorización de retiro con doble control (RN-12) ----------

    /** Paso 1: la registra el ENCARGADO_DOCUMENTAL. Mientras no se confirme, sigue PENDIENTE_DESTINACION. */
    public DocumentoDto registrarAutorizacion(UUID id, AutorizacionSolicitud s, UUID actorId) {
        Documento d = buscar(id);
        verificarRetirable(d);
        if (!Documento.PENDIENTE.equals(d.getEstadoAduanero())) {
            throw new ReglaNegocioException("RN_AUTORIZACION_ESTADO",
                    "Solo se registra autorización en documentos PENDIENTE_DESTINACION (estado actual: "
                            + d.getEstadoAduanero() + ").");
        }
        if (s.fecha().isAfter(LocalDate.now(clock.withZone(CHILE)))) {
            throw new ReglaNegocioException("RN_AUTORIZACION_FECHA_FUTURA",
                    "La fecha del documento aduanero no puede ser futura.");
        }
        Map<String, Object> antes = snapshotAutorizacion(d);
        d.setAutorizacionRef(s.ref().trim());
        d.setAutorizacionFecha(s.fecha());
        d.setAutorizacionRegistradaPor(actorId);
        d.setAutorizacionConfirmadaPor(null);
        d = repo.save(d);
        auditoria.registrar("AUTORIZACION_REGISTRADA", "documento", id.toString(), antes, snapshotAutorizacion(d));
        return DocumentoDto.de(d, nombreCliente(d.getClienteId()));
    }

    /** Paso 2: la confirma un JEFE_OPERACIONES distinto de quien registró; el documento queda LIBERADO. */
    public DocumentoDto confirmarAutorizacion(UUID id, UUID actorId) {
        Documento d = buscar(id);
        verificarRetirable(d);
        if (!Documento.PENDIENTE.equals(d.getEstadoAduanero())) {
            throw new ReglaNegocioException("RN_AUTORIZACION_ESTADO",
                    "Solo se confirma autorización en documentos PENDIENTE_DESTINACION (estado actual: "
                            + d.getEstadoAduanero() + ").");
        }
        if (d.getAutorizacionRegistradaPor() == null) {
            throw new ReglaNegocioException("RN_AUTORIZACION_SIN_REGISTRO",
                    "Primero debe registrarse la autorización (referencia y fecha).");
        }
        if (d.getAutorizacionRegistradaPor().equals(actorId)) {
            throw new ReglaNegocioException("RN_AUTORIZACION_MISMO_USUARIO",
                    "La autorización debe confirmarla un usuario distinto de quien la registró.");
        }
        Map<String, Object> antes = snapshotAutorizacion(d);
        d.setAutorizacionConfirmadaPor(actorId);
        d.setEstadoAduanero(Documento.LIBERADO);
        d = repo.save(d);
        auditoria.registrar("AUTORIZACION_CONFIRMADA", "documento", id.toString(), antes, snapshotAutorizacion(d));
        // El inventario (épica 5) escucha este evento para pasar las unidades a LIBERADA.
        eventos.publishEvent(new DocumentoLiberado(id));
        return DocumentoDto.de(d, nombreCliente(d.getClienteId()));
    }

    /** Se autoriza el documento del que cuelgan las unidades: un HOUSE, o el MASTER sin HOUSE (BL único). */
    private void verificarRetirable(Documento d) {
        if (d.esMaster() && repo.existsByDocumentoPadreId(d.getId())) {
            throw new ReglaNegocioException("RN_AUTORIZACION_DOC_NO_RETIRABLE",
                    "El MASTER consolidado no se autoriza: autoriza cada HOUSE.");
        }
    }

    // ---------- construcción y validaciones ----------

    private Documento construir(DocumentoSolicitud s) {
        String tipo = mayus(s.tipo());
        if (!Documento.MASTER.equals(tipo) && !Documento.HOUSE.equals(tipo)) {
            throw new ReglaNegocioException("RN_DOCUMENTO_TIPO_INVALIDO", "El tipo debe ser MASTER o HOUSE.");
        }
        String numero = normalizarNumero(s.numero());
        if (repo.existsByNumero(numero)) {
            throw duplicado(numero);
        }
        validarComunes(s);

        Documento d;
        if (Documento.MASTER.equals(tipo)) {
            if (s.documentoPadreId() != null) {
                throw new ReglaNegocioException("RN_DOCUMENTO_MASTER_CON_PADRE", "Un MASTER no puede tener documento padre.");
            }
            d = Documento.nuevo(tipo, null);
        } else {
            if (s.documentoPadreId() == null) {
                throw new ReglaNegocioException("RN_DOCUMENTO_HOUSE_SIN_PADRE",
                        "Un HOUSE debe indicar el MASTER al que pertenece.");
            }
            Documento padre = repo.findById(s.documentoPadreId()).orElseThrow(() -> new ReglaNegocioException(
                    "RN_DOCUMENTO_PADRE_INVALIDO", "El MASTER indicado no existe."));
            if (!padre.esMaster()) {
                throw new ReglaNegocioException("RN_DOCUMENTO_PADRE_INVALIDO", "El padre de un HOUSE debe ser un MASTER.");
            }
            validarHijoContraPadre(padre, repo.findByDocumentoPadreIdOrderByNumero(padre.getId()), NINGUNO,
                    s.bultosDeclarados(), s.pesoDeclaradoKg());
            d = Documento.nuevo(tipo, padre.getId());
        }
        aplicar(d, s, numero);
        return d;
    }

    /** Para el alta consolidada: las sumas ya se validaron en conjunto contra el MASTER. */
    private Documento construirHouseSinSumas(DocumentoSolicitud s, Documento master) {
        String numero = normalizarNumero(s.numero());
        if (repo.existsByNumero(numero)) {
            throw duplicado(numero);
        }
        validarComunes(s);
        Documento d = Documento.nuevo(Documento.HOUSE, master.getId());
        aplicar(d, s, numero);
        return d;
    }

    private void aplicar(Documento d, DocumentoSolicitud s, String numero) {
        d.setNumero(numero);
        d.setClienteId(s.clienteId());
        d.setAgenteId(s.agenteId());
        d.setManifiesto(vacioANulo(s.manifiesto()));
        d.setNaviera(vacioANulo(s.naviera()));
        d.setNaveViaje(vacioANulo(s.naveViaje()));
        d.setTipoOperacion(mayus(s.tipoOperacion()));
        d.setBultosDeclarados(s.bultosDeclarados());
        d.setPesoDeclaradoKg(s.pesoDeclaradoKg());
        d.setVolumenDeclaradoM3(s.volumenDeclaradoM3());
        d.setValorCifUsd(s.valorCifUsd());
        d.setFechaArriboEstimada(s.fechaArriboEstimada());
    }

    private void validarComunes(DocumentoSolicitud s) {
        if (!OPERACIONES.contains(mayus(s.tipoOperacion()))) {
            throw new ReglaNegocioException("RN_DOCUMENTO_OPERACION_INVALIDA",
                    "El tipo de operación debe ser IMPORTACION o EXPORTACION.");
        }
        clienteActivo(s.clienteId());
        if (s.agenteId() != null) {
            clientes.findById(s.agenteId()).orElseThrow(() -> new ReglaNegocioException(
                    "RN_DOCUMENTO_CLIENTE_INVALIDO", "El agente indicado no existe."));
        }
    }

    private void clienteActivo(UUID id) {
        Cliente c = clientes.findById(id).orElseThrow(() -> new ReglaNegocioException(
                "RN_DOCUMENTO_CLIENTE_INVALIDO", "El cliente indicado no existe."));
        if (!c.isActivo()) {
            throw new ReglaNegocioException("RN_DOCUMENTO_CLIENTE_INVALIDO", "El cliente indicado está inactivo.");
        }
    }

    static void validarHousesContraMaster(int bultosMaster, BigDecimal pesoMaster, List<HouseSolicitud> houses) {
        int bultos = houses.stream().mapToInt(HouseSolicitud::bultosDeclarados).sum();
        BigDecimal peso = houses.stream().map(HouseSolicitud::pesoDeclaradoKg).reduce(BigDecimal.ZERO, BigDecimal::add);
        excede(bultos, bultosMaster, peso, pesoMaster);
    }

    static void validarHijoContraPadre(Documento padre, List<Documento> hermanos, UUID excluirId,
            int bultosNuevo, BigDecimal pesoNuevo) {
        int bultos = bultosNuevo;
        BigDecimal peso = pesoNuevo;
        for (Documento h : hermanos) {
            if (!h.getId().equals(excluirId)) {
                bultos += h.getBultosDeclarados();
                peso = peso.add(h.getPesoDeclaradoKg());
            }
        }
        excede(bultos, padre.getBultosDeclarados(), peso, padre.getPesoDeclaradoKg());
    }

    static void validarMasterNoMenorQueHijos(int bultosMaster, BigDecimal pesoMaster, List<Documento> hijos) {
        int bultos = hijos.stream().mapToInt(Documento::getBultosDeclarados).sum();
        BigDecimal peso = hijos.stream().map(Documento::getPesoDeclaradoKg).reduce(BigDecimal.ZERO, BigDecimal::add);
        excede(bultos, bultosMaster, peso, pesoMaster);
    }

    private static void excede(int bultosHijos, int bultosMaster, BigDecimal pesoHijos, BigDecimal pesoMaster) {
        if (bultosHijos > bultosMaster) {
            throw new ReglaNegocioException("RN_DOCUMENTO_EXCEDE_MASTER",
                    "Los HOUSE suman " + bultosHijos + " bultos y el MASTER declara " + bultosMaster + ".");
        }
        if (pesoHijos.compareTo(pesoMaster) > 0) {
            throw new ReglaNegocioException("RN_DOCUMENTO_EXCEDE_MASTER",
                    "Los HOUSE suman " + pesoHijos.toPlainString() + " kg y el MASTER declara "
                            + pesoMaster.toPlainString() + " kg.");
        }
    }

    // ---------- auxiliares ----------

    static String normalizarNumero(String entrada) {
        String n = entrada == null ? "" : entrada.trim().toUpperCase(Locale.ROOT);
        if (!n.matches("[A-Z0-9./-]{3,30}")) {
            throw new ReglaNegocioException("RN_DOCUMENTO_NUMERO_INVALIDO",
                    "El número de BL usa de 3 a 30 letras, números, punto, guion o barra, sin espacios.");
        }
        return n;
    }

    private Documento buscar(UUID id) {
        return repo.findById(id).orElseThrow(DocumentoService::noEncontrado);
    }

    /** RN-16: para un CLIENTE ajeno, el documento "no existe". */
    private Documento visible(UUID id, UsuarioAutenticado actor) {
        Documento d = buscar(id);
        if (esCliente(actor) && !d.getClienteId().equals(actor.clienteId())) {
            throw noEncontrado();
        }
        return d;
    }

    private static boolean esCliente(UsuarioAutenticado actor) {
        return actor != null && "CLIENTE".equals(actor.rol());
    }

    private static ReglaNegocioException noEncontrado() {
        return new ReglaNegocioException("DOCUMENTO_NO_ENCONTRADO", "El documento no existe.", HttpStatus.NOT_FOUND);
    }

    private static ReglaNegocioException duplicado(String numero) {
        return new ReglaNegocioException("DOCUMENTO_NUMERO_DUPLICADO", "Ya existe el documento " + numero + ".",
                HttpStatus.CONFLICT);
    }

    private static String mayus(String v) {
        return v == null ? "" : v.trim().toUpperCase(Locale.ROOT);
    }

    private static String vacioANulo(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    private String nombreCliente(UUID id) {
        return clientes.findById(id).map(Cliente::getRazonSocial).orElse(null);
    }

    private Map<UUID, String> nombresDeClientes(List<Documento> docs) {
        Set<UUID> ids = docs.stream().map(Documento::getClienteId).collect(Collectors.toSet());
        return clientes.findAllById(ids).stream().collect(Collectors.toMap(Cliente::getId, Cliente::getRazonSocial));
    }

    private static Map<String, Object> snapshot(Documento d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("numero", d.getNumero());
        m.put("tipo", d.getTipo());
        m.put("clienteId", d.getClienteId().toString());
        m.put("tipoOperacion", d.getTipoOperacion());
        m.put("bultosDeclarados", d.getBultosDeclarados());
        m.put("pesoDeclaradoKg", d.getPesoDeclaradoKg().toPlainString());
        m.put("estadoAduanero", d.getEstadoAduanero());
        return m;
    }

    private static Map<String, Object> snapshotAutorizacion(Documento d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ref", d.getAutorizacionRef());
        m.put("fecha", d.getAutorizacionFecha() == null ? null : d.getAutorizacionFecha().toString());
        m.put("registradaPor", d.getAutorizacionRegistradaPor() == null ? null : d.getAutorizacionRegistradaPor().toString());
        m.put("confirmadaPor", d.getAutorizacionConfirmadaPor() == null ? null : d.getAutorizacionConfirmadaPor().toString());
        m.put("estadoAduanero", d.getEstadoAduanero());
        return m;
    }
}
