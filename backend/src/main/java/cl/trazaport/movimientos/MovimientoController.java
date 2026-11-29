package cl.trazaport.movimientos;

import jakarta.validation.Valid;

import cl.trazaport.auth.UsuarioAutenticado;
import cl.trazaport.inventario.UnidadDto;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/movimientos")
public class MovimientoController {

    private final MovimientoService service;

    public MovimientoController(MovimientoService service) {
        this.service = service;
    }

    @PostMapping
    @PreAuthorize("hasRole('OPERADOR')")
    public UnidadDto mover(@Valid @RequestBody MovimientoSolicitud solicitud,
            @AuthenticationPrincipal UsuarioAutenticado actor) {
        return service.mover(solicitud, actor);
    }
}
