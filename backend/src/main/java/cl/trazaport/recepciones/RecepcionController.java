package cl.trazaport.recepciones;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.Valid;

import cl.trazaport.auth.UsuarioAutenticado;
import cl.trazaport.common.Pagina;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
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

@RestController
@RequestMapping("/api/v1/recepciones")
public class RecepcionController {

    private static final String LECTURA = "hasAnyRole('ADMIN','JEFE_OPERACIONES','ENCARGADO_INVENTARIO',"
            + "'ENCARGADO_DOCUMENTAL','OPERADOR')";

    private final RecepcionService service;
    private final Clock clock;

    public RecepcionController(RecepcionService service, Clock clock) {
        this.service = service;
        this.clock = clock;
    }

    @PostMapping
    @PreAuthorize("hasRole('OPERADOR')")
    public ResponseEntity<RecepcionDetalle> crear(@Valid @RequestBody RecepcionSolicitud solicitud,
            @RequestHeader(value = "Idempotency-Key", required = false) String clave,
            @AuthenticationPrincipal UsuarioAutenticado actor) {
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(service.confirmar(solicitud, actor.id(), clave));
        } catch (DataIntegrityViolationException e) {
            // Dos peticiones con la misma clave llegaron a la vez: devuelve la que ganó.
            RecepcionDetalle original = clave == null ? null : service.porIdempotencia(clave);
            if (original != null) {
                return ResponseEntity.ok(original);
            }
            throw e;
        }
    }

    @GetMapping
    @PreAuthorize(LECTURA)
    public Pagina<RecepcionResumen> listar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) UUID documentoId,
            @PageableDefault(size = 20) Pageable pageable) {
        LocalDate fin = hasta != null ? hasta : LocalDate.now(clock.withZone(RecepcionService.ZONA));
        LocalDate ini = desde != null ? desde : fin.minusDays(30);
        return service.listar(ini, fin, documentoId, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize(LECTURA)
    public RecepcionDetalle obtener(@PathVariable UUID id) {
        return service.obtener(id);
    }

    @PostMapping("/{id}/sobrantes/{unidadId}/aclarar")
    @PreAuthorize("hasRole('ENCARGADO_DOCUMENTAL')")
    public RecepcionDetalle aclarar(@PathVariable UUID id, @PathVariable UUID unidadId,
            @Valid @RequestBody AclararSobranteSolicitud solicitud, @AuthenticationPrincipal UsuarioAutenticado actor) {
        return service.aclararSobrante(id, unidadId, solicitud.documentoId(), actor.id());
    }
}
