package cl.trazaport.ubicaciones;

import java.util.List;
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

/** Escritura: ADMIN y JEFE_OPERACIONES. Lectura: personal. */
@RestController
@RequestMapping("/api/v1/ubicaciones")
public class UbicacionController {

    private static final String LECTURA =
            "hasAnyRole('ADMIN','JEFE_OPERACIONES','ENCARGADO_INVENTARIO','ENCARGADO_DOCUMENTAL','OPERADOR')";
    private static final String ESCRITURA = "hasAnyRole('ADMIN','JEFE_OPERACIONES')";

    private final UbicacionService service;

    public UbicacionController(UbicacionService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(LECTURA)
    public Pagina<UbicacionDto> listar(@RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String tipoZona,
            @RequestParam(defaultValue = "false") boolean soloActivas,
            @PageableDefault(size = 20, sort = "codigo") Pageable pageable) {
        return service.listar(q, tipoZona, soloActivas, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize(LECTURA)
    public UbicacionDto obtener(@PathVariable UUID id) {
        return service.obtener(id);
    }

    @PostMapping
    @PreAuthorize(ESCRITURA)
    public ResponseEntity<UbicacionDto> crear(@Valid @RequestBody UbicacionSolicitud s) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crear(s));
    }

    @PutMapping("/{id}")
    @PreAuthorize(ESCRITURA)
    public UbicacionDto actualizar(@PathVariable UUID id, @Valid @RequestBody UbicacionSolicitud s) {
        return service.actualizar(id, s);
    }

    @PatchMapping("/{id}/activa")
    @PreAuthorize(ESCRITURA)
    public UbicacionDto cambiarActiva(@PathVariable UUID id, @Valid @RequestBody ActivaSolicitud s) {
        return service.cambiarActiva(id, s.activa());
    }

    @PostMapping("/generar")
    @PreAuthorize(ESCRITURA)
    public ResponseEntity<List<UbicacionDto>> generar(@Valid @RequestBody GenerarSolicitud s) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.generar(s));
    }
}
