package cl.trazaport.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.parametros.ParametroService;
import cl.trazaport.usuarios.Usuario;
import cl.trazaport.usuarios.UsuarioDto;
import cl.trazaport.usuarios.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * T-011 y T-012. Las ReglaNegocioException NO revierten la transacción (noRollbackFor): así el
 * contador de intentos fallidos y los registros de auditoría se guardan aunque el login falle.
 */
@Service
@Transactional(noRollbackFor = ReglaNegocioException.class)
public class AuthService {

    static final String PARAM_MAX_INTENTOS = "max_intentos_login";
    static final String PARAM_BLOQUEO_MINUTOS = "bloqueo_login_minutos";

    public record Sesion(String accessToken, long expiresIn, UsuarioDto usuario,
            RefreshTokenService.Emitido refresh) {}

    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final ParametroService parametros;
    private final JwtService jwt;
    private final RefreshTokenService refreshTokens;
    private final AuditoriaService auditoria;
    private final Clock clock;
    private final String hashFalso;

    public AuthService(UsuarioRepository usuarios, PasswordEncoder passwordEncoder, ParametroService parametros,
            JwtService jwt, RefreshTokenService refreshTokens, AuditoriaService auditoria, Clock clock) {
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
        this.parametros = parametros;
        this.jwt = jwt;
        this.refreshTokens = refreshTokens;
        this.auditoria = auditoria;
        this.clock = clock;
        // Hash de relleno: igualar el tiempo de respuesta cuando el correo no existe.
        this.hashFalso = passwordEncoder.encode("relleno-para-igualar-tiempos");
    }

    public Sesion login(String email, String password) {
        String correo = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        Optional<Usuario> encontrado = usuarios.findByEmail(correo);

        if (encontrado.isEmpty()) {
            passwordEncoder.matches(password, hashFalso);
            auditoria.registrar(null, "LOGIN_FALLIDO", "usuario", null, null,
                    Map.of("motivo", "usuario_inexistente"));
            throw credencialesInvalidas();
        }

        Usuario u = encontrado.get();
        Instant ahora = clock.instant();

        if (u.getBloqueadoHasta() != null) {
            if (ahora.isBefore(u.getBloqueadoHasta())) {
                auditoria.registrar(u.getId(), "LOGIN_BLOQUEADO", "usuario", idTexto(u), null, null);
                throw new ReglaNegocioException("RN_CUENTA_BLOQUEADA",
                        "Cuenta bloqueada temporalmente por intentos fallidos. Intenta más tarde.",
                        HttpStatus.LOCKED);
            }
            u.setBloqueadoHasta(null); // el bloqueo venció
            u.setIntentosFallidos((short) 0);
        }

        boolean claveCorrecta = passwordEncoder.matches(password, u.getPasswordHash());
        if (!claveCorrecta || !u.isActivo()) {
            if (u.isActivo()) {
                registrarFallo(u, ahora);
            } else {
                auditoria.registrar(u.getId(), "LOGIN_FALLIDO", "usuario", idTexto(u), null,
                        Map.of("motivo", "usuario_inactivo"));
            }
            throw credencialesInvalidas();
        }

        u.setIntentosFallidos((short) 0);
        u.setBloqueadoHasta(null);
        u.setUltimoLogin(ahora);
        auditoria.registrar(u.getId(), "LOGIN", "usuario", idTexto(u), null, null);
        return sesion(u, refreshTokens.emitir(u.getId()));
    }

    public Sesion refrescar(String tokenPlano) {
        RefreshToken viejo = refreshTokens.buscarValido(tokenPlano);
        Usuario u = usuarios.findById(viejo.getUsuarioId()).filter(Usuario::isActivo).orElse(null);
        if (u == null) {
            refreshTokens.revocarTodos(viejo.getUsuarioId());
            throw new ReglaNegocioException("TOKEN_INVALIDO", "Sesión inválida o expirada.",
                    HttpStatus.UNAUTHORIZED);
        }
        RefreshTokenService.Emitido nuevo = refreshTokens.rotar(viejo);
        auditoria.registrar(u.getId(), "REFRESH", "usuario", idTexto(u), null, null);
        return sesion(u, nuevo);
    }

    public void logout(String tokenPlano) {
        refreshTokens.revocar(tokenPlano).ifPresent(usuarioId ->
                auditoria.registrar(usuarioId, "LOGOUT", "usuario", usuarioId.toString(), null, null));
    }

    private void registrarFallo(Usuario u, Instant ahora) {
        int maximo = parametros.obtenerEntero(PARAM_MAX_INTENTOS, 5);
        int minutos = parametros.obtenerEntero(PARAM_BLOQUEO_MINUTOS, 15);
        int intentos = u.getIntentosFallidos() + 1;
        if (intentos >= maximo) {
            u.setBloqueadoHasta(ahora.plus(Duration.ofMinutes(minutos)));
            u.setIntentosFallidos((short) 0);
            auditoria.registrar(u.getId(), "CUENTA_BLOQUEADA", "usuario", idTexto(u), null,
                    Map.of("minutos", minutos));
        } else {
            u.setIntentosFallidos((short) intentos);
        }
        auditoria.registrar(u.getId(), "LOGIN_FALLIDO", "usuario", idTexto(u), null,
                Map.of("motivo", "credenciales"));
    }

    private Sesion sesion(Usuario u, RefreshTokenService.Emitido refresh) {
        var principal = new UsuarioAutenticado(u.getId(), u.getEmail(), u.getRol().getCodigo(), u.getClienteId());
        return new Sesion(jwt.generar(principal), jwt.expiresInSeconds(), UsuarioDto.de(u), refresh);
    }

    private static String idTexto(Usuario u) {
        UUID id = u.getId();
        return Objects.toString(id, null);
    }

    private static ReglaNegocioException credencialesInvalidas() {
        return new ReglaNegocioException("CREDENCIALES_INVALIDAS", "Correo o contraseña incorrectos.",
                HttpStatus.UNAUTHORIZED);
    }
}
