package cl.trazaport.inventario;

import java.util.List;
import java.util.UUID;

import cl.trazaport.auth.UsuarioAutenticado;
import cl.trazaport.common.Pagina;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/unidades")
public class UnidadController {

    private static final String STAFF = "hasAnyRole('ADMIN','JEFE_OPERACIONES','ENCARGADO_INVENTARIO',"
            + "'ENCARGADO_DOCUMENTAL','OPERADOR')";
    private static final String STAFF_Y_CLIENTE = "hasAnyRole('ADMIN','JEFE_OPERACIONES','ENCARGADO_INVENTARIO',"
            + "'ENCARGADO_DOCUMENTAL','OPERADOR','CLIENTE')";

    private final ConsultaInventarioService service;

    public UnidadController(ConsultaInventarioService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(STAFF_Y_CLIENTE)
    public Pagina<UnidadDto> buscar(@RequestParam(defaultValue = "") String codigo,
            @RequestParam(defaultValue = "") String estadoOperativo,
            @RequestParam(defaultValue = "") String estadoAduanero,
            @RequestParam(required = false) UUID documentoId, @RequestParam(required = false) UUID clienteId,
            @RequestParam(required = false) UUID ubicacionId, @AuthenticationPrincipal UsuarioAutenticado actor,
            @PageableDefault(size = 20) Pageable pageable) {
        return service.buscar(codigo, estadoOperativo, estadoAduanero, documentoId, clienteId, ubicacionId, actor,
                pageable);
    }

    @GetMapping("/por-codigo/{codigo}")
    @PreAuthorize(STAFF)
    public UnidadDto porCodigo(@PathVariable String codigo) {
        return service.porCodigo(codigo);
    }

    @GetMapping("/{id}")
    @PreAuthorize(STAFF_Y_CLIENTE)
    public UnidadDto obtener(@PathVariable UUID id, @AuthenticationPrincipal UsuarioAutenticado actor) {
        return service.obtener(id, actor);
    }

    @GetMapping("/{id}/historial")
    @PreAuthorize(STAFF_Y_CLIENTE)
    public List<EventoDto> historial(@PathVariable UUID id, @AuthenticationPrincipal UsuarioAutenticado actor) {
        return service.historial(id, actor);
    }
}
