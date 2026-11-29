package cl.trazaport.contenedores;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import cl.trazaport.common.Iso6346;
import cl.trazaport.common.Pagina;
import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.documentos.Documento;
import cl.trazaport.documentos.DocumentoRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** T-031: contenedores con número ISO 6346 validado y vínculo con el MASTER. */
@Service
@Transactional(noRollbackFor = ReglaNegocioException.class)
public class ContenedorService {

    private static final UUID NINGUNO = new UUID(0L, 0L);

    private final ContenedorRepository repo;
    private final DocumentoRepository documentos;
    private final AuditoriaService auditoria;

    public ContenedorService(ContenedorRepository repo, DocumentoRepository documentos, AuditoriaService auditoria) {
        this.repo = repo;
        this.documentos = documentos;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true)
    public Pagina<ContenedorDto> listar(String q, String estado, UUID documentoId, Pageable pageable) {
        String patron = "%" + (q == null ? "" : q.trim().toUpperCase(Locale.ROOT)) + "%";
        String est = estado == null ? "" : estado.trim().toUpperCase(Locale.ROOT);
        Page<Contenedor> pagina = repo.buscar(patron, est, documentoId == null,
                documentoId == null ? NINGUNO : documentoId, pageable);
        Map<UUID, String> numeros = numerosDeDocumentos(pagina.getContent());
        return Pagina.de(pagina, c -> ContenedorDto.de(c, numeros.get(c.getDocumentoId())));
    }

    @Transactional(readOnly = true)
    public ContenedorDto obtener(UUID id) {
        Contenedor c = buscar(id);
        return ContenedorDto.de(c, numeroDe(c.getDocumentoId()));
    }

    public ContenedorDto crear(ContenedorSolicitud s) {
        String numero = Iso6346.normalizar(s.numero());
        if (repo.existsByNumero(numero)) {
            throw duplicado(numero);
        }
        Documento doc = documentoValido(s.documentoId());
        Contenedor c = Contenedor.nuevo();
        c.setNumero(numero);
        c.setTipoTamano(vacioANulo(s.tipoTamano()));
        c.setSello(vacioANulo(s.sello()));
        c.setDocumentoId(doc.getId());
        c = repo.save(c);
        auditoria.registrar("CONTENEDOR_CREADO", "contenedor", c.getId().toString(), null, snapshot(c));
        return ContenedorDto.de(c, doc.getNumero());
    }

    public ContenedorDto actualizar(UUID id, ContenedorSolicitud s) {
        Contenedor c = buscar(id);
        String numero = Iso6346.normalizar(s.numero());
        boolean cambiaIdentidad = !numero.equals(c.getNumero()) || !s.documentoId().equals(c.getDocumentoId());
        if (cambiaIdentidad && !Contenedor.ESPERADO.equals(c.getEstado())) {
            throw new ReglaNegocioException("RN_CONTENEDOR_ESTADO",
                    "Solo se puede cambiar el número o el documento de un contenedor que aún no llega (ESPERADO).");
        }
        if (repo.existsByNumeroAndIdNot(numero, id)) {
            throw duplicado(numero);
        }
        Documento doc = documentoValido(s.documentoId());
        Map<String, Object> antes = snapshot(c);
        c.setNumero(numero);
        c.setTipoTamano(vacioANulo(s.tipoTamano()));
        c.setSello(vacioANulo(s.sello()));
        c.setDocumentoId(doc.getId());
        c = repo.save(c);
        auditoria.registrar("CONTENEDOR_ACTUALIZADO", "contenedor", id.toString(), antes, snapshot(c));
        return ContenedorDto.de(c, doc.getNumero());
    }

    /** El contenedor viaja bajo el MASTER (o bajo el único BL de un contenedor completo). */
    private Documento documentoValido(UUID documentoId) {
        Documento doc = documentos.findById(documentoId).orElseThrow(() ->
                new ReglaNegocioException("DOCUMENTO_NO_ENCONTRADO", "El documento no existe.", HttpStatus.NOT_FOUND));
        if (!doc.esMaster()) {
            throw new ReglaNegocioException("RN_CONTENEDOR_DOCUMENTO_INVALIDO",
                    "El contenedor se vincula al MASTER (o al único BL), no a un HOUSE.");
        }
        return doc;
    }

    private Contenedor buscar(UUID id) {
        return repo.findById(id).orElseThrow(() ->
                new ReglaNegocioException("CONTENEDOR_NO_ENCONTRADO", "El contenedor no existe.", HttpStatus.NOT_FOUND));
    }

    private String numeroDe(UUID documentoId) {
        return documentos.findById(documentoId).map(Documento::getNumero).orElse(null);
    }

    private Map<UUID, String> numerosDeDocumentos(List<Contenedor> lista) {
        Set<UUID> ids = lista.stream().map(Contenedor::getDocumentoId).collect(Collectors.toSet());
        return documentos.findAllById(ids).stream().collect(Collectors.toMap(Documento::getId, Documento::getNumero));
    }

    private static String vacioANulo(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    private static ReglaNegocioException duplicado(String numero) {
        return new ReglaNegocioException("CONTENEDOR_NUMERO_DUPLICADO", "Ya existe el contenedor " + numero + ".",
                HttpStatus.CONFLICT);
    }

    private static Map<String, Object> snapshot(Contenedor c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("numero", c.getNumero());
        m.put("tipoTamano", c.getTipoTamano());
        m.put("sello", c.getSello());
        m.put("documentoId", c.getDocumentoId().toString());
        m.put("estado", c.getEstado());
        return m;
    }
}
