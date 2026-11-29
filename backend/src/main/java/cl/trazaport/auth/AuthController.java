package cl.trazaport.auth;

import java.time.Duration;

import jakarta.validation.Valid;

import cl.trazaport.config.TrazaPortProperties;
import cl.trazaport.usuarios.UsuarioDto;
import cl.trazaport.usuarios.UsuarioService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** El controller solo traduce HTTP; las reglas viven en AuthService. */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    static final String COOKIE = "refresh_token";
    private static final String RUTA_COOKIE = "/api/v1/auth";

    private final AuthService auth;
    private final UsuarioService usuarios;
    private final TrazaPortProperties props;

    public AuthController(AuthService auth, UsuarioService usuarios, TrazaPortProperties props) {
        this.auth = auth;
        this.usuarios = usuarios;
        this.props = props;
    }

    @PostMapping("/login")
    @PreAuthorize("permitAll()")
    public ResponseEntity<LoginRespuesta> login(@Valid @RequestBody LoginSolicitud s) {
        return responder(auth.login(s.email(), s.password()));
    }

    @PostMapping("/refresh")
    @PreAuthorize("permitAll()")
    public ResponseEntity<LoginRespuesta> refresh(
            @CookieValue(name = COOKIE, required = false) String token) {
        return responder(auth.refrescar(token));
    }

    /** Solo actúa sobre la cookie de refresh: funciona aunque el access token ya haya expirado. */
    @PostMapping("/logout")
    @PreAuthorize("permitAll()")
    public ResponseEntity<Void> logout(@CookieValue(name = COOKIE, required = false) String token) {
        auth.logout(token);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString())
                .build();
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public UsuarioDto me(@AuthenticationPrincipal UsuarioAutenticado actual) {
        return usuarios.obtener(actual.id());
    }

    private ResponseEntity<LoginRespuesta> responder(AuthService.Sesion s) {
        ResponseCookie cookie = cookie(s.refresh().tokenPlano(), Duration.ofHours(props.refreshHours()));
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(new LoginRespuesta(s.accessToken(), s.expiresIn(), s.usuario()));
    }

    private ResponseCookie cookie(String valor, Duration vida) {
        return ResponseCookie.from(COOKIE, valor)
                .httpOnly(true)
                .secure(props.cookieSecure())
                .sameSite("Strict")
                .path(RUTA_COOKIE)
                .maxAge(vida)
                .build();
    }
}
