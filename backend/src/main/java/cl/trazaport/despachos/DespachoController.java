package cl.trazaport.despachos;

import java.util.UUID;

import jakarta.validation.Valid;

import cl.trazaport.auth.UsuarioAutenticado;
import cl.trazaport.common.Pagina;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Matriz de permisos 10.2: solicitar JEF/DOC/OPE/CLI; validar y cancelar JEF/DOC; ejecutar OPE; leer staff y CLI (propios). */
@RestController
@RequestMapping("/api/v1/despachos")
public class DespachoController {

    private static final String LEER = "hasAnyRole('ADMIN','JEFE_OPERACIONES','ENCARGADO_INVENTARIO',"
            + "'ENCARGADO_DOCUMENTAL','OPERADOR','CLIENTE')";

    private final DespachoService service;

    public DespachoController(DespachoService service) {
        this.service = service;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('JEFE_OPERACIONES','ENCARGADO_DOCUMENTAL','OPERADOR','CLIENTE')")
    public ResponseEntity<DespachoDto> solicitar(@Valid @RequestBody DespachoSolicitud solicitud,
            @RequestHeader(value = "Idempotency-Key", required = false) String clave,
            @AuthenticationPrincipal UsuarioAutenticado actor) {
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(service.solicitar(solicitud, actor, clave));
        } catch (DataIntegrityViolationException e) {
            // Dos peticiones simultáneas con la misma clave: se devuelve la que ganó (RN-21).
            DespachoDto original = clave == null ? null : service.porIdempotencia(clave, actor);
            if (original != null) {
                return ResponseEntity.ok(original);
            }
            throw e;
        }
    }

    @PostMapping("/{id}/validar")
    @PreAuthorize("hasAnyRole('JEFE_OPERACIONES','ENCARGADO_DOCUMENTAL')")
    public DespachoDto validar(@PathVariable UUID id, @AuthenticationPrincipal UsuarioAutenticado actor) {
        return service.validar(id, actor);
    }

    @PostMapping("/{id}/ejecutar")
    @PreAuthorize("hasRole('OPERADOR')")
    public DespachoDto ejecutar(@PathVariable UUID id, @Valid @RequestBody EjecucionSolicitud solicitud,
            @AuthenticationPrincipal UsuarioAutenticado actor) {
        return service.ejecutar(id, solicitud, actor);
    }

    @PostMapping("/{id}/cancelar")
    @PreAuthorize("hasAnyRole('JEFE_OPERACIONES','ENCARGADO_DOCUMENTAL')")
    public DespachoDto cancelar(@PathVariable UUID id, @AuthenticationPrincipal UsuarioAutenticado actor) {
        return service.cancelar(id, actor);
    }

    @GetMapping
    @PreAuthorize(LEER)
    public Pagina<DespachoDto> listar(@RequestParam(defaultValue = "") String estado,
            @RequestParam(required = false) UUID clienteId, @AuthenticationPrincipal UsuarioAutenticado actor,
            @PageableDefault(size = 20) Pageable pageable) {
        return service.listar(estado, clienteId, actor, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize(LEER)
    public DespachoDto obtener(@PathVariable UUID id, @AuthenticationPrincipal UsuarioAutenticado actor) {
        return service.obtener(id, actor);
    }
}
