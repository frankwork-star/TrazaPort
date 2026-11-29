package cl.trazaport.reportes;

import java.util.List;

import cl.trazaport.inventario.ConsultaInventarioService;
import cl.trazaport.inventario.UnidadDto;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reportes")
public class ReporteController {

    private final ConsultaInventarioService service;

    public ReporteController(ConsultaInventarioService service) {
        this.service = service;
    }

    /** T-054: unidades en depósito que alcanzaron algún umbral de permanencia (nivel 0 = sin filtrar por nivel). */
    @GetMapping("/permanencia")
    @PreAuthorize("hasAnyRole('ADMIN','JEFE_OPERACIONES','ENCARGADO_INVENTARIO','ENCARGADO_DOCUMENTAL')")
    public List<UnidadDto> permanencia(@RequestParam(defaultValue = "0") int nivel) {
        return service.permanencia(nivel);
    }
}
