package cl.trazaport.documentos;

import java.util.UUID;

import jakarta.validation.Valid;

import cl.trazaport.auth.UsuarioAutenticado;
import cl.trazaport.common.Pagina;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Permisos según la matriz (sección 10.2). CLIENTE solo ve lo suyo (RN-16, lo resuelve el servicio). */
@RestController
@RequestMapping("/api/v1/documentos")
public class DocumentoController {

    private static final String LECTURA = "hasAnyRole('ADMIN','JEFE_OPERACIONES','ENCARGADO_INVENTARIO',"
            + "'ENCARGADO_DOCUMENTAL','OPERADOR','PORTERIA','CLIENTE')";
    private static final String ESCRITURA = "hasAnyRole('ENCARGADO_DOCUMENTAL','JEFE_OPERACIONES')";

    private final DocumentoService service;

    public DocumentoController(DocumentoService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(LECTURA)
    public Pagina<DocumentoDto> listar(@RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String tipo,
            @RequestParam(defaultValue = "") String estadoAduanero,
            @RequestParam(required = false) UUID clienteId,
            @AuthenticationPrincipal UsuarioAutenticado actor,
            @PageableDefault(size = 20, sort = "numero") Pageable pageable) {
        return service.listar(q, tipo, estadoAduanero, clienteId, actor, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize(LECTURA)
    public DocumentoDetalle obtener(@PathVariable UUID id, @AuthenticationPrincipal UsuarioAutenticado actor) {
        return service.obtener(id, actor);
    }

    @PostMapping
    @PreAuthorize(ESCRITURA)
    public ResponseEntity<DocumentoDto> crear(@Valid @RequestBody DocumentoSolicitud s) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crear(s));
    }

    @PostMapping("/consolidado")
    @PreAuthorize(ESCRITURA)
    public ResponseEntity<DocumentoDetalle> crearConsolidado(@Valid @RequestBody ConsolidadoSolicitud s,
            @AuthenticationPrincipal UsuarioAutenticado actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crearConsolidado(s, actor));
    }

    @PutMapping("/{id}")
    @PreAuthorize(ESCRITURA)
    public DocumentoDto actualizar(@PathVariable UUID id, @Valid @RequestBody DocumentoSolicitud s) {
        return service.actualizar(id, s);
    }

    /** Paso 1 del doble control (RN-12): solo ENCARGADO_DOCUMENTAL. */
    @PostMapping("/{id}/autorizacion")
    @PreAuthorize("hasRole('ENCARGADO_DOCUMENTAL')")
    public DocumentoDto registrarAutorizacion(@PathVariable UUID id, @Valid @RequestBody AutorizacionSolicitud s,
            @AuthenticationPrincipal UsuarioAutenticado actor) {
        return service.registrarAutorizacion(id, s, actor.id());
    }

    /** Paso 2 del doble control (RN-12): solo JEFE_OPERACIONES, distinto de quien registró. */
    @PostMapping("/{id}/autorizacion/confirmar")
    @PreAuthorize("hasRole('JEFE_OPERACIONES')")
    public DocumentoDto confirmarAutorizacion(@PathVariable UUID id, @AuthenticationPrincipal UsuarioAutenticado actor) {
        return service.confirmarAutorizacion(id, actor.id());
    }
}
