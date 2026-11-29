package cl.trazaport.recepciones;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import cl.trazaport.common.Pagina;
import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.common.codigo.CodigoService;
import cl.trazaport.common.evento.EstadoPolicy;
import cl.trazaport.common.evento.EventoService;
import cl.trazaport.common.numerador.NumeradorService;
import cl.trazaport.contenedores.Contenedor;
import cl.trazaport.contenedores.ContenedorRepository;
import cl.trazaport.documentos.Documento;
import cl.trazaport.documentos.DocumentoRepository;
import cl.trazaport.incidencias.Incidencia;
import cl.trazaport.incidencias.IncidenciaRepository;
import cl.trazaport.inventario.InventarioService;
import cl.trazaport.inventario.UnidadLogistica;
import cl.trazaport.inventario.UnidadRepository;
import cl.trazaport.parametros.ParametroService;
import cl.trazaport.recepciones.RecepcionDetalle.ComprobanteDto;
import cl.trazaport.recepciones.RecepcionDetalle.IncidenciaDto;
import cl.trazaport.recepciones.RecepcionDetalle.UnidadDto;
import cl.trazaport.recepciones.RecepcionSolicitud.UnidadSolicitud;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Épica 4: recepción de carga (T-044, T-045). confirmar() es atómico: si algo falla se revierte todo,
 * incluido el número de comprobante (RN-02). Por eso NO usa noRollbackFor.
 */
@Service
public class RecepcionService {

    static final ZoneId ZONA = ZoneId.of("America/Santiago");
    static final BigDecimal TOLERANCIA_SUMA = new BigDecimal("0.01");
    /** Diferencia de peso tolerada respecto de lo declarado (0,5 %). */
    static final BigDecimal TOLERANCIA_PESO = new BigDecimal("0.005");
    static final Duration UMBRAL_DIFERIDO = Duration.ofMinutes(5);
    static final Duration MARGEN_FUTURO = Duration.ofMinutes(1);

    private final RecepcionRepository recepciones;
    private final ComprobanteRepository comprobantes;
    private final DocumentoRepository documentos;
    private final ContenedorRepository contenedores;
    private final UnidadRepository unidades;
    private final IncidenciaRepository incidencias;
    private final InventarioService inventario;
    private final NumeradorService numerador;
    private final ParametroService parametros;
    private final EstadoPolicy policy;
    private final EventoService eventos;
    private final AuditoriaService auditoria;
    private final Clock clock;

    public RecepcionService(RecepcionRepository recepciones, ComprobanteRepository comprobantes,
            DocumentoRepository documentos, ContenedorRepository contenedores, UnidadRepository unidades,
            IncidenciaRepository incidencias, InventarioService inventario, NumeradorService numerador,
            ParametroService parametros, EstadoPolicy policy, EventoService eventos, AuditoriaService auditoria,
            Clock clock) {
        this.recepciones = recepciones;
        this.comprobantes = comprobantes;
        this.documentos = documentos;
        this.contenedores = contenedores;
        this.unidades = unidades;
        this.incidencias = incidencias;
        this.inventario = inventario;
        this.numerador = numerador;
        this.parametros = parametros;
        this.policy = policy;
        this.eventos = eventos;
        this.auditoria = auditoria;
        this.clock = clock;
    }

    /** Parte de una unidad solicitada ya asignada a un documento o a "sobrante". */
    record Parte(UnidadSolicitud origen, int bultos, BigDecimal pesoKg, boolean sobrante, boolean primera) {
    }

    @Transactional
    public RecepcionDetalle confirmar(RecepcionSolicitud s, UUID usuarioId, String idempotencyKey) {
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var previa = recepciones.findByIdempotencyKey(idempotencyKey);
            if (previa.isPresent()) {
                return detalle(previa.get());
            }
        }

        Documento doc = documentos.findById(s.documentoId()).orElseThrow(() -> new ReglaNegocioException(
                "RN_NO_ENCONTRADO", "El documento no existe.", HttpStatus.NOT_FOUND));
        if (doc.esMaster() && documentos.existsByDocumentoPadreId(doc.getId())) {
            throw new ReglaNegocioException("RN_RECEPCION_DOCUMENTO_MASTER",
                    "Un MASTER con HOUSE no se recibe directamente: recibe contra el HOUSE correspondiente.");
        }
        Contenedor contenedor = null;
        if (s.contenedorId() != null) {
            contenedor = contenedores.findById(s.contenedorId()).orElseThrow(() -> new ReglaNegocioException(
                    "RN_NO_ENCONTRADO", "El contenedor no existe.", HttpStatus.NOT_FOUND));
            boolean pertenece = contenedor.getDocumentoId().equals(doc.getId())
                    || contenedor.getDocumentoId().equals(doc.getDocumentoPadreId());
            if (!pertenece) {
                throw new ReglaNegocioException("RN_RECEPCION_CONTENEDOR",
                        "El contenedor no corresponde al documento indicado.");
            }
        }

        // ---- Fecha del evento (RN-13) ----
        Instant ahora = clock.instant();
        Instant evento = s.fechaHoraEvento() == null ? ahora : s.fechaHoraEvento();
        if (evento.isAfter(ahora.plus(MARGEN_FUTURO))) {
            throw new ReglaNegocioException("RN_RECEPCION_FECHA_FUTURA", "La fecha y hora del evento está en el futuro.");
        }
        String origen = Duration.between(evento, ahora).compareTo(UMBRAL_DIFERIDO) > 0 ? "DIFERIDO" : "EN_LINEA";

        // ---- Unidades cuadran con el total declarado en la recepción ----
        int sumaBultos = s.unidades().stream().mapToInt(UnidadSolicitud::bultos).sum();
        BigDecimal sumaPeso = s.unidades().stream().map(UnidadSolicitud::pesoKg).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sumaBultos != s.bultosRecibidos()) {
            throw new ReglaNegocioException("RN_RECEPCION_UNIDADES_BULTOS",
                    "Los bultos de las unidades (" + sumaBultos + ") no suman los bultos recibidos (" + s.bultosRecibidos() + ").");
        }
        if (sumaPeso.subtract(s.pesoRecibidoKg()).abs().compareTo(TOLERANCIA_SUMA) > 0) {
            throw new ReglaNegocioException("RN_RECEPCION_UNIDADES_PESO",
                    "El peso de las unidades (" + sumaPeso + " kg) no suma el peso recibido (" + s.pesoRecibidoKg() + " kg).");
        }

        // ---- Pendiente del documento (recepción acumulada) ----
        Long sumaYaBultos = unidades.bultosRecibidos(doc.getId());
        long yaBultos = sumaYaBultos == null ? 0 : sumaYaBultos;
        BigDecimal sumaYaPeso = unidades.pesoRecibido(doc.getId());
        BigDecimal yaPeso = sumaYaPeso == null ? BigDecimal.ZERO : sumaYaPeso;
        int pendienteBultos = (int) Math.max(0, doc.getBultosDeclarados() - yaBultos);
        BigDecimal pendientePeso = doc.getPesoDeclaradoKg().subtract(yaPeso).max(BigDecimal.ZERO);

        List<Parte> partes = repartir(s.unidades(), pendienteBultos);
        int bultosDoc = partes.stream().filter(p -> !p.sobrante()).mapToInt(Parte::bultos).sum();
        int bultosSobrante = s.bultosRecibidos() - bultosDoc;
        BigDecimal pesoDoc = partes.stream().filter(p -> !p.sobrante()).map(Parte::pesoKg).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal pesoSobrante = s.pesoRecibidoKg().subtract(pesoDoc);

        // ---- Diferencias y RN-03 ----
        boolean hayDanos = s.unidades().stream().anyMatch(u -> UnidadLogistica.DANADO.equals(u.estadoFisico()));
        BigDecimal esperado = pendienteBultos == 0 ? BigDecimal.ZERO
                : pendientePeso.multiply(BigDecimal.valueOf(bultosDoc))
                        .divide(BigDecimal.valueOf(pendienteBultos), 2, RoundingMode.HALF_UP);
        BigDecimal difPeso = pesoDoc.subtract(esperado);
        boolean hayDifPeso = bultosDoc > 0
                && difPeso.abs().compareTo(esperado.multiply(TOLERANCIA_PESO).max(TOLERANCIA_SUMA)) > 0;
        boolean faltante = s.bultosRecibidos() < pendienteBultos;
        boolean sobrante = bultosSobrante > 0;
        boolean observada = s.observaciones() != null && !s.observaciones().isBlank();

        if ((hayDanos || hayDifPeso) && !"VERIFICADO".equals(s.tipoPeso())) {
            throw new ReglaNegocioException("RN_RECEPCION_PESO_VERIFICADO",
                    "Hay daños o diferencia de peso: el peso debe ser verificado (báscula), no documental.");
        }
        if ((hayDanos || hayDifPeso || faltante || sobrante) && !observada) {
            throw new ReglaNegocioException("RN_RECEPCION_OBSERVACION",
                    "Hay daños, diferencias o sobrantes: las observaciones son obligatorias.");
        }

        // ---- Recepción ----
        Recepcion r = new Recepcion();
        r.setDocumentoId(doc.getId());
        r.setContenedorId(s.contenedorId());
        r.setUsuarioId(usuarioId);
        r.setPatenteCamion(s.patenteCamion().toUpperCase());
        r.setNombreConductor(s.nombreConductor().trim());
        r.setRutConductor(blankANull(s.rutConductor()));
        r.setSelloRecibido(blankANull(s.selloRecibido()));
        r.setPesoRecibidoKg(s.pesoRecibidoKg());
        r.setTipoPeso(s.tipoPeso());
        r.setBultosRecibidos(s.bultosRecibidos());
        r.setObservacionesEmbalaje(blankANull(s.observaciones()));
        r.setEstado(hayDanos || hayDifPeso || faltante || sobrante || observada ? "CON_OBSERVACIONES" : "CONFORME");
        r.setOrigen(origen);
        r.setFechaHoraEvento(evento);
        r.setIdempotencyKey(blankANull(idempotencyKey));
        r = recepciones.saveAndFlush(r);

        // ---- Comprobante con correlativo sin saltos (RN-02) ----
        ComprobanteRecepcion c = new ComprobanteRecepcion();
        c.setRecepcionId(r.getId());
        c.setNumero(numerador.siguiente("comprobante_recepcion"));
        c.setTipoPeso(s.tipoPeso());
        c.setPesoKg(s.pesoRecibidoKg());
        c.setBultos(s.bultosRecibidos());
        c.setRefAutorizacionAduana(doc.getAutorizacionRef());
        c = comprobantes.save(c);

        // ---- Unidades ----
        LocalDate hoy = LocalDate.ofInstant(evento, ZONA);
        LocalDate limite = hoy.plusDays(parametros.obtenerEntero("plazo_deposito_dias", 90));
        String aduaneroDoc = switch (doc.getEstadoAduanero()) {
            case Documento.LIBERADO -> UnidadLogistica.LIBERADA;
            case Documento.RETENIDO -> UnidadLogistica.RETENIDA;
            default -> UnidadLogistica.PENDIENTE;
        };
        List<UnidadLogistica> creadas = new ArrayList<>();
        for (Parte p : partes) {
            UnidadLogistica u = new UnidadLogistica();
            u.setTipo(p.origen().tipo());
            u.setDescripcion(p.origen().descripcion().trim());
            u.setBultos(p.bultos());
            u.setPesoKg(p.pesoKg());
            u.setVolumenM3(p.origen().volumenM3());
            u.setEstadoFisico(p.origen().estadoFisico() == null ? UnidadLogistica.SIN_DANOS : p.origen().estadoFisico());
            u.setCodigoExterno(p.primera() ? blankANull(p.origen().codigoExterno()) : null);
            u.setIdentificacionDebil(u.getCodigoExterno() == null);
            u.setContenedorId(s.contenedorId());
            u.setRecepcionId(r.getId());
            u.setComprobanteId(c.getId());
            u.setFechaRecepcion(hoy);
            u.setFechaLimiteDeposito(limite);
            u.setEstadoOperativo(UnidadLogistica.ALMACENADA);
            if (p.sobrante()) {
                u.setEstadoAduanero(UnidadLogistica.SOBRANTE);
            } else {
                u.setDocumentoId(doc.getId());
                u.setClienteId(doc.getClienteId());
                u.setEstadoAduanero(aduaneroDoc);
            }
            creadas.add(inventario.crear(u, usuarioId, doc.getNumero(), origen, evento));
        }

        // ---- Incidencias (RN-03 / sobrantes / faltantes) ----
        if (faltante) {
            registrarIncidencia("FALTANTE", r, doc, null, s.bultosRecibidos() - pendienteBultos,
                    s.pesoRecibidoKg().subtract(pendientePeso), "Faltante respecto de lo declarado: " + s.observaciones(), usuarioId);
        }
        if (sobrante) {
            registrarIncidencia("SOBRANTE", r, doc, null, bultosSobrante, pesoSobrante,
                    "Bultos recibidos sobre lo declarado: " + s.observaciones(), usuarioId);
        }
        for (int i = 0; i < creadas.size(); i++) {
            UnidadLogistica u = creadas.get(i);
            if (UnidadLogistica.DANADO.equals(u.getEstadoFisico())) {
                registrarIncidencia("DANO", r, doc, u.getId(), null, null,
                        "Unidad dañada " + CodigoService.formatear(u.getCodigoCorto()) + ": " + s.observaciones(), usuarioId);
            }
        }

        // ---- Contenedor ESPERADO -> RECIBIDO ----
        if (contenedor != null && Contenedor.ESPERADO.equals(contenedor.getEstado())) {
            contenedor.setEstado("RECIBIDO");
            contenedores.save(contenedor);
        }

        Map<String, Object> nuevo = new LinkedHashMap<>();
        nuevo.put("comprobante", formatearNumero(c.getNumero()));
        nuevo.put("documento", doc.getNumero());
        nuevo.put("bultos", s.bultosRecibidos());
        nuevo.put("pesoKg", s.pesoRecibidoKg());
        nuevo.put("estado", r.getEstado());
        nuevo.put("origen", origen);
        auditoria.registrar("RECEPCION_REGISTRADA", "recepcion", r.getId().toString(), null, nuevo);
        return detalle(r);
    }

    /**
     * Reparte las unidades pedidas entre "lo que falta del documento" y "sobrante". Una unidad que cruza el
     * límite se parte en dos con el peso proporcional (el sobrante se lleva el resto, sin perder centésimas).
     */
    static List<Parte> repartir(List<UnidadSolicitud> pedidas, int pendienteBultos) {
        List<Parte> salida = new ArrayList<>();
        int disponible = pendienteBultos;
        for (UnidadSolicitud u : pedidas) {
            if (disponible >= u.bultos()) {
                salida.add(new Parte(u, u.bultos(), u.pesoKg(), false, true));
                disponible -= u.bultos();
            } else if (disponible <= 0) {
                salida.add(new Parte(u, u.bultos(), u.pesoKg(), true, true));
            } else {
                BigDecimal pesoDoc = u.pesoKg().multiply(BigDecimal.valueOf(disponible))
                        .divide(BigDecimal.valueOf(u.bultos()), 2, RoundingMode.HALF_UP);
                salida.add(new Parte(u, disponible, pesoDoc, false, true));
                salida.add(new Parte(u, u.bultos() - disponible, u.pesoKg().subtract(pesoDoc), true, false));
                disponible = 0;
            }
        }
        return salida;
    }

    private void registrarIncidencia(String tipo, Recepcion r, Documento doc, UUID unidadId, Integer bultos,
            BigDecimal kilos, String descripcion, UUID usuarioId) {
        Incidencia i = new Incidencia();
        i.setTipo(tipo);
        i.setRecepcionId(r.getId());
        i.setDocumentoId(doc.getId());
        i.setUnidadId(unidadId);
        i.setBultosDiferencia(bultos);
        i.setKilosDiferencia(kilos);
        i.setDescripcion(descripcion);
        i.setDetectadaPor(usuarioId);
        incidencias.save(i);
        if (unidadId != null) {
            eventos.registrar(EventoService.NuevoEvento.simple(unidadId, "INCIDENCIA", usuarioId, doc.getNumero(),
                    descripcion, r.getOrigen(), r.getFechaHoraEvento()));
        }
    }

    /**
     * T-045: el documental asocia un sobrante al documento que le corresponde. Solo si ese documento aún está
     * PENDIENTE_DESTINACION (si ya fue liberado o retenido, la carga nueva no puede heredar ese estado).
     * Una regla rechazada queda auditada, por eso se conserva el commit (noRollbackFor).
     */
    @Transactional(noRollbackFor = ReglaNegocioException.class)
    public RecepcionDetalle aclararSobrante(UUID recepcionId, UUID unidadId, UUID documentoId, UUID usuarioId) {
        Recepcion r = recepciones.findById(recepcionId).orElseThrow(() -> new ReglaNegocioException(
                "RN_NO_ENCONTRADO", "La recepción no existe.", HttpStatus.NOT_FOUND));
        UnidadLogistica u = unidades.findById(unidadId).orElseThrow(() -> new ReglaNegocioException(
                "RN_NO_ENCONTRADO", "La unidad no existe.", HttpStatus.NOT_FOUND));
        if (!u.getRecepcionId().equals(recepcionId)) {
            throw new ReglaNegocioException("RN_NO_ENCONTRADO", "La unidad no pertenece a esa recepción.", HttpStatus.NOT_FOUND);
        }
        Documento doc = documentos.findById(documentoId).orElseThrow(() -> new ReglaNegocioException(
                "RN_NO_ENCONTRADO", "El documento no existe.", HttpStatus.NOT_FOUND));
        policy.validar(EstadoPolicy.Dimension.ADUANERO, u.getEstadoAduanero(), UnidadLogistica.PENDIENTE, unidadId.toString());
        if (!Documento.PENDIENTE.equals(doc.getEstadoAduanero())) {
            throw new ReglaNegocioException("RN_SOBRANTE_DOCUMENTO_RESUELTO",
                    "El documento ya está " + doc.getEstadoAduanero().toLowerCase()
                            + ": el sobrante no puede asociarse a un documento con destinación resuelta.");
        }
        Map<String, Object> antes = Map.of("estadoAduanero", u.getEstadoAduanero());
        u.setDocumentoId(doc.getId());
        u.setClienteId(doc.getClienteId());
        u.setEstadoAduanero(UnidadLogistica.PENDIENTE);
        unidades.saveAndFlush(u);
        eventos.registrar(EventoService.NuevoEvento.simple(unidadId, "AJUSTE", usuarioId, doc.getNumero(),
                "Sobrante asociado al documento " + doc.getNumero(), "EN_LINEA", clock.instant()));
        auditoria.registrar("SOBRANTE_ACLARADO", "unidad", unidadId.toString(), antes,
                Map.of("documento", doc.getNumero(), "estadoAduanero", u.getEstadoAduanero()));
        return detalle(r);
    }

    @Transactional(readOnly = true)
    public Pagina<RecepcionResumen> listar(LocalDate desde, LocalDate hasta, UUID documentoId, Pageable pageable) {
        Instant d = desde.atStartOfDay(ZONA).toInstant();
        Instant h = hasta.plusDays(1).atStartOfDay(ZONA).toInstant();
        boolean todos = documentoId == null;
        var pagina = recepciones.buscar(d, h, todos, todos ? new UUID(0, 0) : documentoId, pageable);
        var nums = comprobantes.findByRecepcionIdIn(pagina.getContent().stream().map(Recepcion::getId).toList());
        return Pagina.de(pagina, r -> {
            String numero = nums.stream().filter(c -> c.getRecepcionId().equals(r.getId()))
                    .findFirst().map(c -> formatearNumero(c.getNumero())).orElse("");
            String docNum = r.getDocumentoId() == null ? "" : documentos.findById(r.getDocumentoId())
                    .map(Documento::getNumero).orElse("");
            return new RecepcionResumen(r.getId(), numero, docNum, r.getPatenteCamion(), r.getBultosRecibidos(),
                    r.getPesoRecibidoKg(), r.getEstado(), r.getOrigen(), r.getFechaHoraEvento());
        });
    }

    @Transactional(readOnly = true)
    public RecepcionDetalle obtener(UUID id) {
        return detalle(recepciones.findById(id).orElseThrow(() -> new ReglaNegocioException(
                "RN_NO_ENCONTRADO", "La recepción no existe.", HttpStatus.NOT_FOUND)));
    }

    @Transactional(readOnly = true)
    public RecepcionDetalle porIdempotencia(String clave) {
        return recepciones.findByIdempotencyKey(clave).map(this::detalle).orElse(null);
    }

    RecepcionDetalle detalle(Recepcion r) {
        ComprobanteRecepcion c = comprobantes.findByRecepcionIdOrderByVersionDesc(r.getId()).stream().findFirst().orElse(null);
        ComprobanteDto cd = c == null ? null : new ComprobanteDto(c.getId(), formatearNumero(c.getNumero()),
                c.getVersion(), c.getTipoPeso(), c.getPesoKg(), c.getBultos(), c.getRefAutorizacionAduana(),
                c.isAnulado(), c.getFechaEmision());
        List<UnidadDto> us = unidades.findByRecepcionIdOrderByCodigoCorto(r.getId()).stream()
                .map(u -> new UnidadDto(u.getId(), CodigoService.formatear(u.getCodigoCorto()), u.getTipo(),
                        u.getDescripcion(), u.getBultos(), u.getPesoKg(), u.getEstadoFisico(), u.getEstadoAduanero(),
                        u.getEstadoOperativo(), u.getDocumentoId(), u.getFechaLimiteDeposito()))
                .toList();
        List<IncidenciaDto> is = incidencias.findByRecepcionIdOrderByCreadoEn(r.getId()).stream()
                .map(i -> new IncidenciaDto(i.getId(), i.getTipo(), i.getBultosDiferencia(), i.getKilosDiferencia(),
                        i.getDescripcion(), i.getEstado(), i.getUnidadId()))
                .toList();
        String docNum = r.getDocumentoId() == null ? null
                : documentos.findById(r.getDocumentoId()).map(Documento::getNumero).orElse(null);
        String contNum = r.getContenedorId() == null ? null
                : contenedores.findById(r.getContenedorId()).map(Contenedor::getNumero).orElse(null);
        return new RecepcionDetalle(r.getId(), r.getDocumentoId(), docNum, r.getContenedorId(), contNum,
                r.getPatenteCamion(), r.getNombreConductor(), r.getRutConductor(), r.getSelloRecibido(),
                r.getPesoRecibidoKg(), r.getTipoPeso(), r.getBultosRecibidos(), r.getObservacionesEmbalaje(),
                r.getEstado(), r.getOrigen(), r.getFechaHoraEvento(), r.getFechaHoraRegistro(), cd, us, is);
    }

    String formatearNumero(long numero) {
        String prefijo = parametros.valor("prefijo_comprobante").orElse("CR");
        return prefijo + "-" + String.format("%06d", numero);
    }

    private static String blankANull(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }
}
