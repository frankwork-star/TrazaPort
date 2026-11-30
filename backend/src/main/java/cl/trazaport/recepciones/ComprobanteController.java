package cl.trazaport.recepciones;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import cl.trazaport.auth.UsuarioAutenticado;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** T-048: reemplazo de comprobantes (JEF, DOC) e historial de versiones (personal, no portería ni clientes). */
@RestController
@RequestMapping("/api/v1")
public class ComprobanteController {

    private final ComprobanteService service;

    public ComprobanteController(ComprobanteService service) {
        this.service = service;
    }

    @PostMapping("/comprobantes/{id}/reemplazo")
    @PreAuthorize("hasAnyRole('JEFE_OPERACIONES','ENCARGADO_DOCUMENTAL')")
    public ResponseEntity<ComprobanteVersionDto> reemplazar(@PathVariable UUID id,
            @Valid @RequestBody ReemplazoComprobanteSolicitud s, @AuthenticationPrincipal UsuarioAutenticado actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.reemplazar(id, s, actor.id()));
    }

    @GetMapping("/recepciones/{id}/comprobantes")
    @PreAuthorize("hasAnyRole('ADMIN','JEFE_OPERACIONES','ENCARGADO_INVENTARIO','ENCARGADO_DOCUMENTAL','OPERADOR')")
    public List<ComprobanteVersionDto> versiones(@PathVariable UUID id) {
        return service.versiones(id);
    }
}
