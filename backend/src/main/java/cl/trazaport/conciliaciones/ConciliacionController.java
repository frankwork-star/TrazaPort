package cl.trazaport.conciliaciones;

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

/** Matriz 10.2: INV cuenta, JEF aprueba, ADMIN solo lee. */
@RestController
@RequestMapping("/api/v1/conciliaciones")
public class ConciliacionController {

    private final ConciliacionService service;

    public ConciliacionController(ConciliacionService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','JEFE_OPERACIONES','ENCARGADO_INVENTARIO')")
    public Pagina<ConciliacionDto> listar(@RequestParam(required = false) String estado,
            @RequestParam(required = false) UUID unidadId, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.listar(estado, unidadId, page, size);
    }

    @PostMapping
    @PreAuthorize("hasRole('ENCARGADO_INVENTARIO')")
    public ResponseEntity<ConciliacionDto> contar(@Valid @RequestBody ConciliacionSolicitud s,
            @AuthenticationPrincipal UsuarioAutenticado actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.contar(s, actor.id()));
    }

    @PostMapping("/{id}/investigar")
    @PreAuthorize("hasAnyRole('JEFE_OPERACIONES','ENCARGADO_INVENTARIO')")
    public ConciliacionDto investigar(@PathVariable UUID id) {
        return service.investigar(id);
    }

    @PostMapping("/{id}/ajustar")
    @PreAuthorize("hasRole('JEFE_OPERACIONES')")
    public ConciliacionDto ajustar(@PathVariable UUID id, @AuthenticationPrincipal UsuarioAutenticado actor) {
        return service.ajustar(id, actor.id());
    }
}
