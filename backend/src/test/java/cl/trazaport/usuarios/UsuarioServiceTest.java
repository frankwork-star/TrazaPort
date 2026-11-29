package cl.trazaport.usuarios;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import cl.trazaport.auth.RefreshTokenService;
import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** RN-23 y reglas de administración de usuarios. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UsuarioServiceTest {

    @Mock UsuarioRepository usuarios;
    @Mock RolRepository roles;
    @Mock RefreshTokenService refreshTokens;
    @Mock AuditoriaService auditoria;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private UsuarioService service;

    @BeforeEach
    void preparar() {
        when(roles.findByCodigo("ADMIN")).thenReturn(Optional.of(new Rol((short) 1, "ADMIN")));
        when(roles.findByCodigo("OPERADOR")).thenReturn(Optional.of(new Rol((short) 5, "OPERADOR")));
        when(roles.findByCodigo("CLIENTE")).thenReturn(Optional.of(new Rol((short) 7, "CLIENTE")));
        when(roles.findByCodigo("INVENTADO")).thenReturn(Optional.empty());
        when(usuarios.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            if (u.getId() == null) {
                u.setId(UUID.randomUUID());
            }
            return u;
        });
        service = new UsuarioService(usuarios, roles, encoder, refreshTokens, auditoria);
    }

    private static UsuarioCrear solicitud(String rol, UUID clienteId, String password) {
        return new UsuarioCrear("Nuevo@Demo.cl", "Nuevo Usuario", rol, clienteId, password);
    }

    private static String codigoDe(Throwable t) {
        return ((ReglaNegocioException) t).getCodigo();
    }

    private Usuario existente(UUID id, String rol, short rolId) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setEmail("x@demo.cl");
        u.setNombreCompleto("X");
        u.setRol(new Rol(rolId, rol));
        u.setPasswordHash("hash");
        u.setActivo(true);
        when(usuarios.findById(id)).thenReturn(Optional.of(u));
        return u;
    }

    @Test
    void creaUnUsuarioConCorreoNormalizadoYContrasenaConHash() {
        var dto = service.crear(solicitud("OPERADOR", null, "ClaveSegura123"));

        assertThat(dto.email()).isEqualTo("nuevo@demo.cl");
        assertThat(dto.rol()).isEqualTo("OPERADOR");
        var captor = org.mockito.ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(captor.capture());
        assertThat(captor.getValue().getPasswordHash()).startsWith("$2").isNotEqualTo("ClaveSegura123");
        verify(auditoria).registrar(anyString(), anyString(), anyString(), any(), any());
    }

    @Test
    void unUsuarioClienteExigeClienteId() {
        assertThatThrownBy(() -> service.crear(solicitud("CLIENTE", null, "ClaveSegura123")))
                .isInstanceOf(ReglaNegocioException.class)
                .satisfies(e -> assertThat(codigoDe(e)).isEqualTo("RN_USUARIO_INVALIDO"));
        verify(usuarios, never()).save(any());
    }

    @Test
    void unUsuarioClienteConClienteIdSeAcepta() {
        var dto = service.crear(solicitud("CLIENTE", UUID.randomUUID(), "ClaveSegura123"));

        assertThat(dto.rol()).isEqualTo("CLIENTE");
        assertThat(dto.clienteId()).isNotNull();
    }

    @Test
    void unRolDePersonalNoPuedeTenerClienteId() {
        assertThatThrownBy(() -> service.crear(solicitud("OPERADOR", UUID.randomUUID(), "ClaveSegura123")))
                .satisfies(e -> assertThat(codigoDe(e)).isEqualTo("RN_USUARIO_INVALIDO"));
    }

    @Test
    void rechazaUnRolInexistente() {
        assertThatThrownBy(() -> service.crear(solicitud("INVENTADO", null, "ClaveSegura123")))
                .satisfies(e -> assertThat(codigoDe(e)).isEqualTo("RN_USUARIO_INVALIDO"));
    }

    @Test
    void rechazaUnCorreoDuplicado() {
        when(usuarios.existsByEmail("nuevo@demo.cl")).thenReturn(true);

        assertThatThrownBy(() -> service.crear(solicitud("OPERADOR", null, "ClaveSegura123")))
                .satisfies(e -> assertThat(codigoDe(e)).isEqualTo("USUARIO_EMAIL_DUPLICADO"));
    }

    @Test
    void rechazaContrasenasDebiles() {
        for (String debil : new String[] {"corta1", "soloLetrasLargas", "123456789012"}) {
            assertThatThrownBy(() -> service.crear(solicitud("OPERADOR", null, debil)))
                    .satisfies(e -> assertThat(codigoDe(e)).isEqualTo("PASSWORD_DEBIL"));
        }
    }

    @Test
    void elAdministradorNoPuedeDesactivarseASiMismo() {
        UUID yo = UUID.randomUUID();
        existente(yo, "ADMIN", (short) 1);

        assertThatThrownBy(() -> service.cambiarActivo(yo, false, yo))
                .satisfies(e -> assertThat(codigoDe(e)).isEqualTo("RN_USUARIO_INVALIDO"));
    }

    @Test
    void desactivarAOtroUsuarioRevocaSusSesiones() {
        UUID admin = UUID.randomUUID();
        UUID otro = UUID.randomUUID();
        Usuario u = existente(otro, "OPERADOR", (short) 5);

        var dto = service.cambiarActivo(otro, false, admin);

        assertThat(dto.activo()).isFalse();
        assertThat(u.isActivo()).isFalse();
        verify(refreshTokens).revocarTodos(otro);
    }

    @Test
    void elAdministradorNoPuedeQuitarseSuPropioRol() {
        UUID yo = UUID.randomUUID();
        existente(yo, "ADMIN", (short) 1);

        assertThatThrownBy(() -> service.actualizar(yo, new UsuarioActualizar("Yo", "OPERADOR", null), yo))
                .satisfies(e -> assertThat(codigoDe(e)).isEqualTo("RN_USUARIO_INVALIDO"));
    }

    @Test
    void restablecerContrasenaDesbloqueaYCierraSesiones() {
        UUID id = UUID.randomUUID();
        Usuario u = existente(id, "OPERADOR", (short) 5);
        u.setIntentosFallidos((short) 4);
        u.setBloqueadoHasta(java.time.Instant.now().plusSeconds(600));

        service.restablecerPassword(id, "OtraClaveSegura456");

        assertThat(u.getBloqueadoHasta()).isNull();
        assertThat(u.getIntentosFallidos()).isZero();
        assertThat(encoder.matches("OtraClaveSegura456", u.getPasswordHash())).isTrue();
        verify(refreshTokens).revocarTodos(id);
    }

    @Test
    void usuarioInexistenteDevuelve404() {
        UUID id = UUID.randomUUID();
        when(usuarios.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.obtener(id)).isInstanceOfSatisfying(ReglaNegocioException.class,
                e -> assertThat(e.getStatus().value()).isEqualTo(404));
    }

    @Test
    void elAdministradorInicialSoloSeCreaSiNoHayNinguno() {
        when(usuarios.existsByRol_Codigo("ADMIN")).thenReturn(true);

        assertThat(service.crearAdministradorInicial("a@demo.cl", "ClaveSegura123")).isFalse();
        verify(usuarios, never()).save(any());

        when(usuarios.existsByRol_Codigo("ADMIN")).thenReturn(false);

        assertThat(service.crearAdministradorInicial("a@demo.cl", "ClaveSegura123")).isTrue();
    }
}
