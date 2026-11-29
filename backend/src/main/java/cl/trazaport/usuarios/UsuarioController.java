package cl.trazaport.usuarios;

import java.util.UUID;

import jakarta.validation.Valid;

import cl.trazaport.auth.UsuarioAutenticado;
import cl.trazaport.common.Pagina;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Gestión de usuarios: solo ADMIN (matriz de permisos, sección 10.2). */
@RestController
@RequestMapping("/api/v1/usuarios")
public class UsuarioController {

    private final UsuarioService service;

    public UsuarioController(UsuarioService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Pagina<UsuarioDto> listar(@PageableDefault(size = 20, sort = "email") Pageable pageable) {
        return service.listar(pageable);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UsuarioDto> crear(@Valid @RequestBody UsuarioCrear s) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crear(s));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UsuarioDto actualizar(@PathVariable UUID id, @Valid @RequestBody UsuarioActualizar s,
            @AuthenticationPrincipal UsuarioAutenticado actor) {
        return service.actualizar(id, s, actor.id());
    }

    @PatchMapping("/{id}/activo")
    @PreAuthorize("hasRole('ADMIN')")
    public UsuarioDto cambiarActivo(@PathVariable UUID id, @Valid @RequestBody ActivoSolicitud s,
            @AuthenticationPrincipal UsuarioAutenticado actor) {
        return service.cambiarActivo(id, s.activo(), actor.id());
    }

    @PostMapping("/{id}/password")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> restablecerPassword(@PathVariable UUID id, @Valid @RequestBody PasswordSolicitud s) {
        service.restablecerPassword(id, s.password());
        return ResponseEntity.noContent().build();
    }
}
