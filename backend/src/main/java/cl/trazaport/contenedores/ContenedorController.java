package cl.trazaport.contenedores;

import java.util.UUID;

import jakarta.validation.Valid;

import cl.trazaport.common.Pagina;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Lectura: personal (sin CLIENTE). Escritura: ENCARGADO_DOCUMENTAL (matriz de permisos). */
@RestController
@RequestMapping("/api/v1/contenedores")
public class ContenedorController {

    private static final String LECTURA = "hasAnyRole('ADMIN','JEFE_OPERACIONES','ENCARGADO_INVENTARIO',"
            + "'ENCARGADO_DOCUMENTAL','OPERADOR','PORTERIA')";
    private static final String ESCRITURA = "hasRole('ENCARGADO_DOCUMENTAL')";

    private final ContenedorService service;

    public ContenedorController(ContenedorService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(LECTURA)
    public Pagina<ContenedorDto> listar(@RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String estado,
            @RequestParam(required = false) UUID documentoId,
            @PageableDefault(size = 20, sort = "numero") Pageable pageable) {
        return service.listar(q, estado, documentoId, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize(LECTURA)
    public ContenedorDto obtener(@PathVariable UUID id) {
        return service.obtener(id);
    }

    @PostMapping
    @PreAuthorize(ESCRITURA)
    public ResponseEntity<ContenedorDto> crear(@Valid @RequestBody ContenedorSolicitud s) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crear(s));
    }

    @PutMapping("/{id}")
    @PreAuthorize(ESCRITURA)
    public ContenedorDto actualizar(@PathVariable UUID id, @Valid @RequestBody ContenedorSolicitud s) {
        return service.actualizar(id, s);
    }
}
