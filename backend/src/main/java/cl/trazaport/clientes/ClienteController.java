package cl.trazaport.clientes;

import java.util.UUID;

import jakarta.validation.Valid;

import cl.trazaport.common.Pagina;
import cl.trazaport.usuarios.ActivoSolicitud;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Escritura: ADMIN y JEFE_OPERACIONES. Lectura: personal (matriz de permisos, sección 10.2). */
@RestController
@RequestMapping("/api/v1/clientes")
public class ClienteController {

    private static final String LECTURA =
            "hasAnyRole('ADMIN','JEFE_OPERACIONES','ENCARGADO_INVENTARIO','ENCARGADO_DOCUMENTAL','OPERADOR')";
    private static final String ESCRITURA = "hasAnyRole('ADMIN','JEFE_OPERACIONES')";

    private final ClienteService service;

    public ClienteController(ClienteService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(LECTURA)
    public Pagina<ClienteDto> listar(@RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "false") boolean soloActivos,
            @PageableDefault(size = 20, sort = "razonSocial") Pageable pageable) {
        return service.listar(q, soloActivos, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize(LECTURA)
    public ClienteDto obtener(@PathVariable UUID id) {
        return service.obtener(id);
    }

    @PostMapping
    @PreAuthorize(ESCRITURA)
    public ResponseEntity<ClienteDto> crear(@Valid @RequestBody ClienteSolicitud s) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crear(s));
    }

    @PutMapping("/{id}")
    @PreAuthorize(ESCRITURA)
    public ClienteDto actualizar(@PathVariable UUID id, @Valid @RequestBody ClienteSolicitud s) {
        return service.actualizar(id, s);
    }

    @PatchMapping("/{id}/activo")
    @PreAuthorize(ESCRITURA)
    public ClienteDto cambiarActivo(@PathVariable UUID id, @Valid @RequestBody ActivoSolicitud s) {
        return service.cambiarActivo(id, s.activo());
    }
}
