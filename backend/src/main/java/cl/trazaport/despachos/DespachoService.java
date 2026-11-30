package cl.trazaport.despachos;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import cl.trazaport.auth.UsuarioAutenticado;
import cl.trazaport.clientes.Cliente;
import cl.trazaport.clientes.ClienteRepository;
import cl.trazaport.common.Pagina;
import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.codigo.CodigoService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.common.evento.EstadoPolicy;
import cl.trazaport.common.evento.EstadoPolicy.Dimension;
import cl.trazaport.common.evento.EventoService;
import cl.trazaport.common.evento.EventoService.NuevoEvento;
import cl.trazaport.common.numerador.NumeradorService;
import cl.trazaport.despachos.DespachoDto.LineaDto;
import cl.trazaport.despachos.DespachoDto.Motivo;
import cl.trazaport.despachos.DespachoLineas.Linea;
import cl.trazaport.documentos.Documento;
import cl.trazaport.documentos.DocumentoRepository;
import cl.trazaport.inventario.UnidadLogistica;
import cl.trazaport.inventario.UnidadRepository;
import cl.trazaport.ubicaciones.Ubicacion;
import cl.trazaport.ubicaciones.UbicacionRepository;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Épica 7. Solicitar (RN-16, RN-21), validar (RN-11, acumula todos los motivos), ejecutar (RN-13) y cancelar.
 * Ninguna operación usa noRollbackFor: si algo falla, no queda nada a medias. Un bloqueo no es un error: se
 * guarda como estado BLOQUEADO y se responde con los motivos.
 */
@Service
public class DespachoService {

    static final String NUMERADOR = "despacho";

    private final DespachoRepository despachos;
    private final DespachoLineas lineas;
    private final UnidadRepository unidades;
    private final DocumentoRepository documentos;
    private final UbicacionRepository ubicaciones;
    private final ClienteRepository clientes;
    private final NumeradorService numerador;
    private final EstadoPolicy policy;
    private final EventoService eventos;
    private final AuditoriaService auditoria;
    private final Clock clock;

    public DespachoService(DespachoRepository despachos, DespachoLineas lineas, UnidadRepository unidades,
            DocumentoRepository documentos, UbicacionRepository ubicaciones, ClienteRepository clientes,
            NumeradorService numerador, EstadoPolicy policy, EventoService eventos, AuditoriaService auditoria,
            Clock clock) {
        this.despachos = despachos;
        this.lineas = lineas;
        this.unidades = unidades;
        this.documentos = documentos;
        this.ubicaciones = ubicaciones;
        this.clientes = clientes;
        this.numerador = numerador;
        this.policy = policy;
        this.eventos = eventos;
        this.auditoria = auditoria;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- solicitar

    @Transactional
    public DespachoDto solicitar(DespachoSolicitud s, UsuarioAutenticado actor, String clave) {
        if (clave != null && !clave.isBlank()) {
            var previo = despachos.findByIdempotencyKey(clave);
            if (previo.isPresent()) {
                return dto(acceso(previo.get(), actor)); // RN-21: el resultado original, sin duplicar
            }
        }
        UUID clienteId = esCliente(actor) ? actor.clienteId() : s.clienteId();
        if (clienteId == null) {
            throw new ReglaNegocioException("RN_DESPACHO_CLIENTE", "Indica el cliente del despacho.");
        }
        if (!clientes.existsById(clienteId)) {
            throw noEncontrado("El cliente no existe.");
        }
        Set<UUID> vistos = new HashSet<>();
        for (DespachoSolicitud.Linea l : s.unidades()) {
            if (!vistos.add(l.unidadId())) {
                throw new ReglaNegocioException("RN_DESPACHO_DUPLICADO", "Una unidad aparece más de una vez.");
            }
        }
        Map<UUID, UnidadLogistica> unis = cargarUnidades(vistos);
        for (UUID id : vistos) {
            UnidadLogistica u = unis.get(id);
            // RN-16: para un CLIENTE, lo ajeno "no existe" (404, no 403).
            if (u == null || (esCliente(actor) && !clienteId.equals(u.getClienteId()))) {
                throw noEncontrado("No se encontró una de las unidades indicadas.");
            }
        }

        Despacho d = new Despacho();
        d.setNumero(numerador.siguiente(NUMERADOR));
        d.setClienteId(clienteId);
        d.setDocumentoRef(blankANull(s.documentoRef()));
        d.setSolicitadoPor(actor.id());
        d.setIdempotencyKey(blankANull(clave));
        d = despachos.saveAndFlush(d);
        lineas.guardar(d.getId(), s.unidades().stream().map(l -> new Linea(l.unidadId(), l.bultos())).toList());

        auditoria.registrar("DESPACHO_SOLICITADO", "despacho", d.getId().toString(), null,
                Map.of("numero", formato(d.getNumero()), "unidades", s.unidades().size()));
        return dto(d);
    }

    // ------------------------------------------------------------------ validar

    @Transactional
    public DespachoDto validar(UUID id, UsuarioAutenticado actor) {
        Despacho d = cargar(id);
        if (!Despacho.SOLICITADO.equals(d.getEstado()) && !Despacho.BLOQUEADO.equals(d.getEstado())) {
            throw new ReglaNegocioException("RN_DESPACHO_ESTADO",
                    "Solo se valida un despacho solicitado o bloqueado (este está " + d.getEstado() + ").");
        }
        List<Linea> ls = lineas.de(id);
        Map<UUID, UnidadLogistica> unis = cargarUnidades(ls.stream().map(Linea::unidadId).toList());

        List<Motivo> motivos = evaluar(d, ls, unis);
        if (!motivos.isEmpty()) {
            d.setEstado(Despacho.BLOQUEADO);
            d.setMotivosBloqueo(codificar(motivos));
            despachos.save(d);
            auditoria.registrar("DESPACHO_BLOQUEADO", "despacho", id.toString(), null,
                    Map.of("numero", formato(d.getNumero()), "motivos", motivos.size()));
            return dto(d);
        }

        for (Linea l : ls) {
            UnidadLogistica u = unis.get(l.unidadId());
            policy.validar(Dimension.OPERATIVO, u.getEstadoOperativo(), "PREPARADA", u.getId().toString());
            u.setEstadoOperativo("PREPARADA");
        }
        guardarUnidades(unis.values());
        for (Linea l : ls) {
            eventos.registrar(NuevoEvento.simple(l.unidadId(), "PREPARACION", actor.id(), formato(d.getNumero()),
                    "Despacho validado: unidad preparada", "EN_LINEA", clock.instant()));
        }
        d.setEstado(Despacho.VALIDADO);
        d.setMotivosBloqueo(null);
        d.setValidadoPor(actor.id());
        d.setValidadoEn(clock.instant());
        despachos.save(d);
        auditoria.registrar("DESPACHO_VALIDADO", "despacho", id.toString(), null, Map.of("numero", formato(d.getNumero())));
        return dto(d);
    }

    /** RN-11 / algoritmo F: se evalúa todo y se acumulan todos los motivos. */
    List<Motivo> evaluar(Despacho d, List<Linea> ls, Map<UUID, UnidadLogistica> unis) {
        Map<UUID, Ubicacion> ubis = new HashMap<>();
        ubicaciones.findAllById(unis.values().stream().map(UnidadLogistica::getUbicacionId)
                .filter(Objects::nonNull).collect(Collectors.toSet())).forEach(x -> ubis.put(x.getId(), x));
        List<Motivo> motivos = new ArrayList<>();
        for (Linea l : ls) {
            UnidadLogistica u = unis.get(l.unidadId());
            String cod = CodigoService.formatear(u.getCodigoCorto());
            // 1) cliente
            if (!Objects.equals(u.getClienteId(), d.getClienteId())) {
                motivos.add(new Motivo("RN_DESPACHO_CLIENTE", cod, "La unidad no pertenece al cliente del despacho."));
            }
            // 2) estado operativo
            if (!"ALMACENADA".equals(u.getEstadoOperativo())) {
                motivos.add(new Motivo("RN_DESPACHO_ESTADO", cod,
                        "La unidad está " + u.getEstadoOperativo() + " y debe estar ALMACENADA."));
            }
            // 3) estado aduanero
            boolean sinAutorizacion = false;
            if (UnidadLogistica.RETENIDA.equals(u.getEstadoAduanero())) {
                motivos.add(new Motivo("RN_DESPACHO_RETENIDA", cod, "La unidad está retenida por la autoridad."));
            } else if (!UnidadLogistica.LIBERADA.equals(u.getEstadoAduanero())) {
                sinAutorizacion = true;
                motivos.add(new Motivo("RN_DESPACHO_SIN_AUTORIZACION", cod, u.getDocumentoId() == null
                        ? "La unidad no tiene documento asociado (sobrante sin aclarar)."
                        : "El documento aún no tiene la retirada autorizada y confirmada."));
            }
            // 4) zona de la ubicación
            Ubicacion ub = u.getUbicacionId() == null ? null : ubis.get(u.getUbicacionId());
            if (ub != null && ("RETENIDA".equals(ub.getTipoZona()) || "SUBASTA".equals(ub.getTipoZona()))) {
                motivos.add(new Motivo("RN_DESPACHO_RETENIDA", cod,
                        "La unidad está en la zona " + ub.getTipoZona() + " (" + ub.getCodigo() + ")."));
            }
            // 5) autorización confirmada por dos usuarios distintos en el documento de la unidad
            if (!sinAutorizacion && !autorizacionValida(u)) {
                motivos.add(new Motivo("RN_DESPACHO_SIN_AUTORIZACION", cod,
                        "El documento no tiene la autorización confirmada por dos usuarios distintos."));
            }
            // 6) cantidades
            if (l.bultos() > u.getBultos()) {
                motivos.add(new Motivo("RN_DESPACHO_CANTIDAD", cod,
                        "Se piden " + l.bultos() + " bultos y solo hay " + u.getBultos() + "."));
            }
        }
        return motivos;
    }

    private boolean autorizacionValida(UnidadLogistica u) {
        if (u.getDocumentoId() == null) {
            return false;
        }
        Documento doc = documentos.findById(u.getDocumentoId()).orElse(null);
        return doc != null && doc.getAutorizacionRegistradaPor() != null && doc.getAutorizacionConfirmadaPor() != null
                && !doc.getAutorizacionRegistradaPor().equals(doc.getAutorizacionConfirmadaPor());
    }

    // ----------------------------------------------------------------- ejecutar

    @Transactional
    public DespachoDto ejecutar(UUID id, EjecucionSolicitud s, UsuarioAutenticado actor) {
        Despacho d = cargar(id);
        if (!Despacho.VALIDADO.equals(d.getEstado())) {
            throw new ReglaNegocioException("RN_DESPACHO_ESTADO",
                    "Solo se ejecuta un despacho VALIDADO (este está " + d.getEstado() + ").");
        }
        List<Linea> ls = lineas.de(id);
        Map<UUID, UnidadLogistica> unis = cargarUnidades(ls.stream().map(Linea::unidadId).toList());
        verificarCodigos(s.codigos(), unis);

        String ref = formato(d.getNumero());
        for (Linea l : ls) {
            UnidadLogistica u = unis.get(l.unidadId());
            if (l.bultos() > u.getBultos()) {
                throw new ReglaNegocioException("RN_DESPACHO_CANTIDAD",
                        "La unidad " + CodigoService.formatear(u.getCodigoCorto()) + " ya no tiene los bultos pedidos.");
            }
            UUID origen = u.getUbicacionId();
            String observacion;
            if (l.bultos() == u.getBultos()) {
                policy.validar(Dimension.OPERATIVO, u.getEstadoOperativo(), "DESPACHADA", u.getId().toString());
                u.setEstadoOperativo("DESPACHADA");
                observacion = "Despacho " + ref + ": retiro total (" + l.bultos() + " bultos)";
            } else {
                BigDecimal retirado = u.getPesoKg().multiply(BigDecimal.valueOf(l.bultos()))
                        .divide(BigDecimal.valueOf(u.getBultos()), 2, RoundingMode.HALF_UP);
                int saldo = u.getBultos() - l.bultos();
                policy.validar(Dimension.OPERATIVO, u.getEstadoOperativo(), "ALMACENADA", u.getId().toString());
                u.setEstadoOperativo("ALMACENADA");
                u.setBultos(saldo);
                u.setPesoKg(u.getPesoKg().subtract(retirado));
                observacion = "Despacho " + ref + ": retiro parcial de " + l.bultos() + " bultos; saldo " + saldo;
            }
            eventos.registrar(new NuevoEvento(u.getId(), "DESPACHO", origen, null, actor.id(), null, ref, observacion,
                    "EN_LINEA", clock.instant()));
        }
        guardarUnidades(unis.values());

        d.setEstado(Despacho.EJECUTADO);
        d.setEjecutadoPor(actor.id());
        d.setEjecutadoEn(clock.instant());
        d.setPatenteCamion(s.patente().toUpperCase());
        d.setNombreConductor(s.conductor().trim());
        d.setRutConductor(blankANull(s.rutConductor()));
        despachos.save(d);
        auditoria.registrar("DESPACHO_EJECUTADO", "despacho", id.toString(), null,
                Map.of("numero", ref, "patente", d.getPatenteCamion()));
        return dto(d);
    }

    /** RN-13: los códigos ingresados deben coincidir exactamente con las unidades del despacho. */
    void verificarCodigos(List<String> ingresados, Map<UUID, UnidadLogistica> unis) {
        Set<UUID> encontradas = new LinkedHashSet<>();
        List<String> ajenos = new ArrayList<>();
        List<String> repetidos = new ArrayList<>();
        for (String crudo : ingresados) {
            String limpio = crudo == null ? "" : crudo.trim();
            String normal = limpio.toUpperCase().replace("-", "").replace(" ", "");
            UnidadLogistica coincide = unis.values().stream()
                    .filter(u -> normal.equals(u.getCodigoCorto()) || limpio.equals(u.getCodigoExterno())
                            || normal.equals(u.getSscc()))
                    .findFirst().orElse(null);
            if (coincide == null) {
                ajenos.add(limpio);
            } else if (!encontradas.add(coincide.getId())) {
                repetidos.add(limpio);
            }
        }
        List<String> faltan = unis.values().stream().filter(u -> !encontradas.contains(u.getId()))
                .map(u -> CodigoService.formatear(u.getCodigoCorto())).toList();
        if (!faltan.isEmpty() || !ajenos.isEmpty() || !repetidos.isEmpty()) {
            List<String> partes = new ArrayList<>();
            if (!faltan.isEmpty()) {
                partes.add("faltan: " + String.join(", ", faltan));
            }
            if (!ajenos.isEmpty()) {
                partes.add("no pertenecen al despacho: " + String.join(", ", ajenos));
            }
            if (!repetidos.isEmpty()) {
                partes.add("repetidos: " + String.join(", ", repetidos));
            }
            throw new ReglaNegocioException("RN_EJECUCION_CODIGOS",
                    "Los códigos no coinciden con las unidades del despacho (" + String.join("; ", partes) + ").");
        }
    }

    // ----------------------------------------------------------------- cancelar

    @Transactional
    public DespachoDto cancelar(UUID id, UsuarioAutenticado actor) {
        Despacho d = cargar(id);
        if (Despacho.EJECUTADO.equals(d.getEstado()) || Despacho.CANCELADO.equals(d.getEstado())) {
            throw new ReglaNegocioException("RN_DESPACHO_ESTADO",
                    "No se puede cancelar un despacho " + d.getEstado() + ".");
        }
        if (Despacho.VALIDADO.equals(d.getEstado())) {
            List<Linea> ls = lineas.de(id);
            Map<UUID, UnidadLogistica> unis = cargarUnidades(ls.stream().map(Linea::unidadId).toList());
            for (UnidadLogistica u : unis.values()) {
                if ("PREPARADA".equals(u.getEstadoOperativo())) {
                    policy.validar(Dimension.OPERATIVO, "PREPARADA", "ALMACENADA", u.getId().toString());
                    u.setEstadoOperativo("ALMACENADA");
                    eventos.registrar(NuevoEvento.simple(u.getId(), "PREPARACION", actor.id(), formato(d.getNumero()),
                            "Despacho cancelado: la unidad vuelve a almacenada", "EN_LINEA", clock.instant()));
                }
            }
            guardarUnidades(unis.values());
        }
        d.setEstado(Despacho.CANCELADO);
        despachos.save(d);
        auditoria.registrar("DESPACHO_CANCELADO", "despacho", id.toString(), null, Map.of("numero", formato(d.getNumero())));
        return dto(d);
    }

    // ----------------------------------------------------------------- consultas

    @Transactional(readOnly = true)
    public Pagina<DespachoDto> listar(String estado, UUID clienteId, UsuarioAutenticado actor, Pageable pageable) {
        UUID cliente = esCliente(actor) ? actor.clienteId() : clienteId;
        if (esCliente(actor) && cliente == null) {
            return new Pagina<>(List.of(), pageable.getPageNumber(), pageable.getPageSize(), 0);
        }
        var p = despachos.buscar(estado == null ? "" : estado, cliente == null,
                cliente == null ? new UUID(0, 0) : cliente, pageable);
        return new Pagina<>(p.getContent().stream().map(this::dtoResumen).toList(), p.getNumber(), p.getSize(),
                p.getTotalElements());
    }

    @Transactional(readOnly = true)
    public DespachoDto porIdempotencia(String clave, UsuarioAutenticado actor) {
        return despachos.findByIdempotencyKey(clave).map(d -> dto(acceso(d, actor))).orElse(null);
    }

    @Transactional(readOnly = true)
    public DespachoDto obtener(UUID id, UsuarioAutenticado actor) {
        return dto(acceso(cargar(id), actor));
    }

    // ------------------------------------------------------------------ helpers

    private Despacho cargar(UUID id) {
        return despachos.findById(id).orElseThrow(() -> noEncontrado("No se encontró el despacho."));
    }

    /** RN-16: un CLIENTE solo ve sus despachos; el ajeno responde 404. */
    private Despacho acceso(Despacho d, UsuarioAutenticado actor) {
        if (esCliente(actor) && (actor.clienteId() == null || !actor.clienteId().equals(d.getClienteId()))) {
            throw noEncontrado("No se encontró el despacho.");
        }
        return d;
    }

    private Map<UUID, UnidadLogistica> cargarUnidades(java.util.Collection<UUID> ids) {
        Map<UUID, UnidadLogistica> m = new LinkedHashMap<>();
        unidades.findAllById(ids).forEach(u -> m.put(u.getId(), u));
        return m;
    }

    private void guardarUnidades(java.util.Collection<UnidadLogistica> us) {
        try {
            unidades.saveAllAndFlush(us);
        } catch (OptimisticLockingFailureException e) {
            throw new ReglaNegocioException("RN_VERSION_CONFLICTO",
                    "Una unidad cambió mientras se procesaba el despacho. Vuelve a intentarlo.", HttpStatus.CONFLICT);
        }
    }

    private static boolean esCliente(UsuarioAutenticado actor) {
        return "CLIENTE".equals(actor.rol());
    }

    private static ReglaNegocioException noEncontrado(String detalle) {
        return new ReglaNegocioException("RN_NO_ENCONTRADO", detalle, HttpStatus.NOT_FOUND);
    }

    private static String blankANull(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    static String formato(long numero) {
        return "DE-" + String.format("%06d", numero);
    }

    static String codificar(List<Motivo> motivos) {
        return motivos.stream().map(m -> m.codigo() + "\t" + m.unidad() + "\t" + m.detalle().replace('\t', ' ').replace('\n', ' '))
                .collect(Collectors.joining("\n"));
    }

    static List<Motivo> decodificar(String texto) {
        if (texto == null || texto.isBlank()) {
            return List.of();
        }
        List<Motivo> r = new ArrayList<>();
        for (String linea : texto.split("\n")) {
            String[] p = linea.split("\t", 3);
            if (p.length == 3) {
                r.add(new Motivo(p[0], p[1], p[2]));
            }
        }
        return r;
    }

    private String nombreCliente(UUID id) {
        return clientes.findById(id).map(Cliente::getRazonSocial).orElse(null);
    }

    private DespachoDto dtoResumen(Despacho d) {
        return armar(d, List.of());
    }

    private DespachoDto dto(Despacho d) {
        List<Linea> ls = lineas.de(d.getId());
        Map<UUID, UnidadLogistica> unis = cargarUnidades(ls.stream().map(Linea::unidadId).toList());
        Map<UUID, String> ubis = new HashMap<>();
        ubicaciones.findAllById(unis.values().stream().map(UnidadLogistica::getUbicacionId).filter(Objects::nonNull)
                .collect(Collectors.toSet())).forEach(x -> ubis.put(x.getId(), x.getCodigo()));
        List<LineaDto> out = new ArrayList<>();
        for (Linea l : ls) {
            UnidadLogistica u = unis.get(l.unidadId());
            if (u != null) {
                out.add(new LineaDto(u.getId(), CodigoService.formatear(u.getCodigoCorto()), u.getDescripcion(),
                        l.bultos(), u.getBultos(), u.getEstadoOperativo(), u.getEstadoAduanero(),
                        ubis.get(u.getUbicacionId())));
            }
        }
        return armar(d, out);
    }

    private DespachoDto armar(Despacho d, List<LineaDto> out) {
        return new DespachoDto(d.getId(), formato(d.getNumero()), d.getClienteId(), nombreCliente(d.getClienteId()),
                d.getEstado(), d.getDocumentoRef(), decodificar(d.getMotivosBloqueo()), out, d.getPatenteCamion(),
                d.getNombreConductor(), d.getCreadoEn(), d.getValidadoEn(), d.getEjecutadoEn());
    }
}
