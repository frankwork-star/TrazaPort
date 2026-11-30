package cl.trazaport.inspecciones;

import java.util.UUID;

import jakarta.validation.Valid;

import cl.trazaport.auth.UsuarioAutenticado;
import cl.trazaport.common.Pagina;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Matriz 10.2: registra ENCARGADO_DOCUMENTAL; leen JEF, INV, OPE (y ADMIN). */
@RestController
@RequestMapping("/api/v1")
public class InspeccionController {

    private final InspeccionService service;

    public InspeccionController(InspeccionService service) {
        this.service = service;
    }

    @PostMapping("/unidades/{id}/inspecciones")
    @PreAuthorize("hasRole('ENCARGADO_DOCUMENTAL')")
    public ResponseEntity<InspeccionDto> registrar(@PathVariable UUID id, @Valid @RequestBody InspeccionSolicitud s,
            @AuthenticationPrincipal UsuarioAutenticado actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.registrar(id, s, actor.id()));
    }

    @GetMapping("/inspecciones")
    @PreAuthorize("hasAnyRole('ADMIN','JEFE_OPERACIONES','ENCARGADO_INVENTARIO','ENCARGADO_DOCUMENTAL','OPERADOR')")
    public Pagina<InspeccionDto> listar(@RequestParam(required = false) UUID unidadId,
            @RequestParam(required = false) String resultado, @RequestParam(required = false) String organismo,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return service.listar(unidadId, resultado, organismo, page, size);
    }
}
