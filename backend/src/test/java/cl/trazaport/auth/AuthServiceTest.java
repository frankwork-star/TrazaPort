package cl.trazaport.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.parametros.ParametroService;
import cl.trazaport.usuarios.Rol;
import cl.trazaport.usuarios.Usuario;
import cl.trazaport.usuarios.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** RN-17: cinco fallos bloquean la cuenta; pasado el plazo vuelve a permitir. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthServiceTest {

    private static final String CORREO = "ana@demo.cl";
    private static final String CLAVE = "ClaveSegura123";

    @Mock UsuarioRepository usuarios;
    @Mock ParametroService parametros;
    @Mock JwtService jwt;
    @Mock RefreshTokenService refreshTokens;
    @Mock AuditoriaService auditoria;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final RelojMutable reloj = new RelojMutable(Instant.parse("2026-11-29T12:00:00Z"));
    private Usuario usuario;
    private AuthService service;

    @BeforeEach
    void preparar() {
        usuario = new Usuario();
        usuario.setId(UUID.randomUUID());
        usuario.setEmail(CORREO);
        usuario.setNombreCompleto("Ana");
        usuario.setRol(new Rol((short) 5, "OPERADOR"));
        usuario.setPasswordHash(encoder.encode(CLAVE));
        usuario.setActivo(true);

        when(usuarios.findByEmail(CORREO)).thenReturn(Optional.of(usuario));
        when(usuarios.findByEmail("nadie@demo.cl")).thenReturn(Optional.empty());
        when(parametros.obtenerEntero(eq("max_intentos_login"), anyInt())).thenReturn(5);
        when(parametros.obtenerEntero(eq("bloqueo_login_minutos"), anyInt())).thenReturn(15);
        when(jwt.generar(org.mockito.ArgumentMatchers.any())).thenReturn("jwt-de-prueba");
        when(jwt.expiresInSeconds()).thenReturn(1800L);
        when(refreshTokens.emitir(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new RefreshTokenService.Emitido("refresh-plano", reloj.instant().plusSeconds(3600)));

        service = new AuthService(usuarios, encoder, parametros, jwt, refreshTokens, auditoria, reloj);
    }

    private ReglaNegocioException falla(String correo, String clave) {
        var ex = new ReglaNegocioException[1];
        assertThatThrownBy(() -> service.login(correo, clave)).isInstanceOfSatisfying(
                ReglaNegocioException.class, e -> ex[0] = e);
        return ex[0];
    }

    @Test
    void loginCorrectoEntregaTokensYReiniciaContadores() {
        usuario.setIntentosFallidos((short) 3);

        var sesion = service.login("  ANA@demo.cl ", CLAVE);

        assertThat(sesion.accessToken()).isEqualTo("jwt-de-prueba");
        assertThat(sesion.refresh().tokenPlano()).isEqualTo("refresh-plano");
        assertThat(sesion.usuario().email()).isEqualTo(CORREO);
        assertThat(usuario.getIntentosFallidos()).isZero();
        assertThat(usuario.getUltimoLogin()).isEqualTo(reloj.instant());
    }

    @Test
    void claveIncorrectaDevuelve401YCuentaElIntento() {
        var e = falla(CORREO, "incorrecta");

        assertThat(e.getCodigo()).isEqualTo("CREDENCIALES_INVALIDAS");
        assertThat(e.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(usuario.getIntentosFallidos()).isEqualTo((short) 1);
    }

    @Test
    void usuarioInexistenteDevuelveElMismoError() {
        var e = falla("nadie@demo.cl", "lo-que-sea");

        assertThat(e.getCodigo()).isEqualTo("CREDENCIALES_INVALIDAS");
        assertThat(e.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void cincoFallosBloqueanLaCuentaPor15Minutos() {
        for (int i = 0; i < 5; i++) {
            falla(CORREO, "incorrecta");
        }

        assertThat(usuario.getBloqueadoHasta()).isEqualTo(reloj.instant().plus(Duration.ofMinutes(15)));

        // incluso con la clave correcta, mientras dure el bloqueo
        var e = falla(CORREO, CLAVE);
        assertThat(e.getCodigo()).isEqualTo("RN_CUENTA_BLOQUEADA");
        assertThat(e.getStatus()).isEqualTo(HttpStatus.LOCKED);
    }

    @Test
    void despuesDelPlazoElLoginVuelveAFuncionar() {
        for (int i = 0; i < 5; i++) {
            falla(CORREO, "incorrecta");
        }
        reloj.avanzar(Duration.ofMinutes(16));

        var sesion = service.login(CORREO, CLAVE);

        assertThat(sesion.accessToken()).isEqualTo("jwt-de-prueba");
        assertThat(usuario.getBloqueadoHasta()).isNull();
        assertThat(usuario.getIntentosFallidos()).isZero();
    }

    @Test
    void usuarioInactivoNoPuedeEntrarNiSeBloquea() {
        usuario.setActivo(false);

        var e = falla(CORREO, CLAVE);

        assertThat(e.getCodigo()).isEqualTo("CREDENCIALES_INVALIDAS");
        assertThat(usuario.getIntentosFallidos()).isZero();
    }

    @Test
    void elLimiteDeIntentosSaleDeLosParametros() {
        when(parametros.obtenerEntero(eq("max_intentos_login"), anyInt())).thenReturn(2);

        falla(CORREO, "incorrecta");
        falla(CORREO, "incorrecta");

        assertThat(usuario.getBloqueadoHasta()).isNotNull();
    }
}
