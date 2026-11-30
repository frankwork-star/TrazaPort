package cl.trazaport.ingresos;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** T-035: consulta de ingresos esperados para portería y la operación. Los clientes no la usan. */
@RestController
@RequestMapping("/api/v1/ingresos-esperados")
public class IngresoEsperadoController {

    private final IngresoEsperadoService service;

    public IngresoEsperadoController(IngresoEsperadoService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','JEFE_OPERACIONES','ENCARGADO_INVENTARIO','ENCARGADO_DOCUMENTAL','OPERADOR','PORTERIA')")
    public List<IngresoEsperadoDto> buscar(@RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return service.buscar(q, desde, hasta);
    }
}
