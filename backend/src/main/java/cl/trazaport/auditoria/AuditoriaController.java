package cl.trazaport.auditoria;

import java.time.Instant;
import java.util.UUID;

import cl.trazaport.common.Pagina;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Consulta de auditoría: solo ADMIN (matriz de permisos). Solo lectura. */
@RestController
@RequestMapping("/api/v1/auditoria")
public class AuditoriaController {

    private final AuditoriaConsultaService service;

    public AuditoriaController(AuditoriaConsultaService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Pagina<AuditoriaRegistro> listar(
            @RequestParam(required = false) String entidad,
            @RequestParam(required = false) String accion,
            @RequestParam(required = false) UUID usuarioId,
            @RequestParam(required = false) Instant desde,
            @RequestParam(required = false) Instant hasta,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int tam = Math.min(Math.max(size, 1), 100);
        return service.buscar(entidad, accion, usuarioId, desde, hasta, Math.max(page, 0), tam);
    }
}
