package cl.trazaport.incidencias;

import java.util.UUID;

import jakarta.validation.Valid;

import cl.trazaport.auth.UsuarioAutenticado;
import cl.trazaport.common.Pagina;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Matriz 10.2: OPE, INV, DOC y JEF gestionan incidencias; ADMIN solo lee. */
@RestController
@RequestMapping("/api/v1/incidencias")
public class IncidenciaController {

    private static final String LECTURA =
            "hasAnyRole('ADMIN','JEFE_OPERACIONES','ENCARGADO_INVENTARIO','ENCARGADO_DOCUMENTAL','OPERADOR')";
    private static final String ESCRITURA =
            "hasAnyRole('JEFE_OPERACIONES','ENCARGADO_INVENTARIO','ENCARGADO_DOCUMENTAL','OPERADOR')";

    private final IncidenciaService service;

    public IncidenciaController(IncidenciaService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(LECTURA)
    public Pagina<IncidenciaDto> listar(@RequestParam(required = false) String estado,
            @RequestParam(required = false) String tipo, @RequestParam(required = false) UUID unidadId,
            @RequestParam(required = false) UUID recepcionId, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.listar(estado, tipo, unidadId, recepcionId, page, size);
    }

    @GetMapping("/{id}")
    @PreAuthorize(LECTURA)
    public IncidenciaDto obtener(@PathVariable UUID id) {
        return service.obtener(id);
    }

    @PostMapping
    @PreAuthorize(ESCRITURA)
    public ResponseEntity<IncidenciaDto> crear(@Valid @RequestBody IncidenciaSolicitud s,
            @AuthenticationPrincipal UsuarioAutenticado actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crear(s, actor.id()));
    }

    @PatchMapping("/{id}/estado")
    @PreAuthorize(ESCRITURA)
    public IncidenciaDto investigar(@PathVariable UUID id, @Valid @RequestBody IncidenciaAccion.Estado cuerpo) {
        return service.investigar(id);
    }

    @PostMapping("/{id}/cerrar")
    @PreAuthorize(ESCRITURA)
    public IncidenciaDto cerrar(@PathVariable UUID id, @Valid @RequestBody IncidenciaAccion.Cierre cuerpo) {
        return service.cerrar(id, cuerpo.resolucion());
    }
}
