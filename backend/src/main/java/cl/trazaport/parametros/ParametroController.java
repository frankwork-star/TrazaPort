package cl.trazaport.parametros;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lectura: ADMIN y JEFE_OPERACIONES. Escritura: solo ADMIN. */
@RestController
@RequestMapping("/api/v1/parametros")
public class ParametroController {

    private final ParametroService service;

    public ParametroController(ParametroService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','JEFE_OPERACIONES')")
    public List<ParametroDto> listar() {
        return service.listar();
    }

    @PutMapping("/{clave}")
    @PreAuthorize("hasRole('ADMIN')")
    public ParametroDto actualizar(@PathVariable String clave, @Valid @RequestBody ParametroSolicitud s) {
        return service.actualizar(clave, s.valor());
    }
}
