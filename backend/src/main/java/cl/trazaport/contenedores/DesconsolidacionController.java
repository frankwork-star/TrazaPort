package cl.trazaport.contenedores;

import java.util.UUID;

import jakarta.validation.Valid;

import cl.trazaport.auth.UsuarioAutenticado;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Matriz 10.2: desconsolida OPERADOR. */
@RestController
@RequestMapping("/api/v1/contenedores")
public class DesconsolidacionController {

    private final DesconsolidacionService service;

    public DesconsolidacionController(DesconsolidacionService service) {
        this.service = service;
    }

    @PostMapping("/{id}/desconsolidar")
    @PreAuthorize("hasRole('OPERADOR')")
    public DesconsolidacionDto desconsolidar(@PathVariable UUID id,
            @Valid @RequestBody(required = false) DesconsolidarSolicitud solicitud,
            @AuthenticationPrincipal UsuarioAutenticado actor) {
        return service.desconsolidar(id, solicitud, actor.id());
    }
}
