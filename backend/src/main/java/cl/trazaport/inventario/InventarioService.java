package cl.trazaport.inventario;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.codigo.CodigoService;
import cl.trazaport.common.evento.EstadoPolicy;
import cl.trazaport.common.evento.EventoService;
import cl.trazaport.common.evento.EventoService.NuevoEvento;
import cl.trazaport.documentos.Documento;
import cl.trazaport.documentos.DocumentoLiberado;
import cl.trazaport.documentos.DocumentoRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Altas de unidades logísticas y reacción a la liberación aduanera de un documento. */
@Service
public class InventarioService {

    private final UnidadRepository unidades;
    private final DocumentoRepository documentos;
    private final CodigoService codigos;
    private final EventoService eventos;
    private final EstadoPolicy policy;
    private final AuditoriaService auditoria;
    private final Clock clock;

    public InventarioService(UnidadRepository unidades, DocumentoRepository documentos, CodigoService codigos,
            EventoService eventos, EstadoPolicy policy, AuditoriaService auditoria, Clock clock) {
        this.unidades = unidades;
        this.documentos = documentos;
        this.codigos = codigos;
        this.eventos = eventos;
        this.policy = policy;
        this.auditoria = auditoria;
        this.clock = clock;
    }

    /** Guarda la unidad con un código corto único y registra su evento INGRESO. */
    @Transactional
    public UnidadLogistica crear(UnidadLogistica u, UUID usuarioId, String documentoRef, String origen,
            java.time.Instant fechaHoraEvento) {
        u.setCodigoCorto(codigos.generarUnico(unidades::existsByCodigoCorto));
        // flush: el evento se inserta por JDBC y necesita que la unidad ya exista en la base
        UnidadLogistica guardada = unidades.saveAndFlush(u);
        eventos.registrar(NuevoEvento.simple(guardada.getId(), "INGRESO", usuarioId, documentoRef,
                guardada.getEstadoAduanero().equals(UnidadLogistica.SOBRANTE) ? "Ingreso como sobrante sin documento" : null,
                origen, fechaHoraEvento));
        return guardada;
    }

    /** RN-12: al liberarse el documento (doble confirmación), sus unidades pendientes pasan a LIBERADA. */
    @EventListener
    @Transactional
    public void alLiberarse(DocumentoLiberado evento) {
        Documento doc = documentos.findById(evento.documentoId()).orElse(null);
        if (doc == null) {
            return;
        }
        UUID usuario = doc.getAutorizacionConfirmadaPor() != null
                ? doc.getAutorizacionConfirmadaPor() : doc.getAutorizacionRegistradaPor();
        List<UnidadLogistica> lista = unidades.findByDocumentoId(doc.getId());
        for (UnidadLogistica u : lista) {
            if (!UnidadLogistica.PENDIENTE.equals(u.getEstadoAduanero())) {
                continue;
            }
            policy.validar(EstadoPolicy.Dimension.ADUANERO, u.getEstadoAduanero(), UnidadLogistica.LIBERADA,
                    u.getId().toString());
            u.setEstadoAduanero(UnidadLogistica.LIBERADA);
            unidades.saveAndFlush(u);
            eventos.registrar(NuevoEvento.simple(u.getId(), "LIBERACION", usuario, doc.getNumero(),
                    "Liberación aduanera ref. " + doc.getAutorizacionRef(), "EN_LINEA", clock.instant()));
        }
        if (!lista.isEmpty()) {
            auditoria.registrar("UNIDADES_LIBERADAS", "documento", doc.getId().toString(), null,
                    java.util.Map.of("unidades", lista.size()));
        }
    }
}
