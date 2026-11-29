package cl.trazaport.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.config.TrazaPortProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RefreshTokenServiceTest {

    @Mock RefreshTokenRepository repo;
    @Mock AuditoriaService auditoria;

    private final RelojMutable reloj = new RelojMutable(Instant.parse("2026-11-29T12:00:00Z"));
    private final UUID usuarioId = UUID.randomUUID();
    private RefreshTokenService service;

    @BeforeEach
    void preparar() {
        var props = new TrazaPortProperties(new TrazaPortProperties.Jwt("x".repeat(32), 30), 12, false, "",
                new TrazaPortProperties.Bootstrap("", ""));
        service = new RefreshTokenService(repo, props, reloj, auditoria);
        when(repo.save(any(RefreshToken.class))).thenAnswer(inv -> {
            RefreshToken t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(UUID.randomUUID());
            }
            return t;
        });
    }

    private RefreshToken guardado(String plano, boolean revocado, Instant expira) {
        RefreshToken t = new RefreshToken();
        t.setId(UUID.randomUUID());
        t.setUsuarioId(usuarioId);
        t.setTokenHash(RefreshTokenService.hash(plano));
        t.setRevocado(revocado);
        t.setExpiraEn(expira);
        when(repo.findByTokenHash(RefreshTokenService.hash(plano))).thenReturn(Optional.of(t));
        return t;
    }

    @Test
    void elHashEsSha256EnHexadecimalDe64Caracteres() {
        assertThat(RefreshTokenService.hash("abc")).hasSize(64)
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void emitirGuardaSoloElHashNuncaElTokenPlano() {
        var emitido = service.emitir(usuarioId);

        var captor = org.mockito.ArgumentCaptor.forClass(RefreshToken.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().getTokenHash()).isEqualTo(RefreshTokenService.hash(emitido.tokenPlano()));
        assertThat(captor.getValue().getTokenHash()).isNotEqualTo(emitido.tokenPlano());
        assertThat(emitido.expira()).isEqualTo(reloj.instant().plus(Duration.ofHours(12)));
    }

    @Test
    void rotarRevocaElViejoYLoEnlazaAlNuevo() {
        RefreshToken viejo = guardado("viejo", false, reloj.instant().plusSeconds(600));

        var nuevo = service.rotar(viejo);

        assertThat(viejo.isRevocado()).isTrue();
        assertThat(viejo.getReemplazadoPor()).isNotNull();
        assertThat(nuevo.tokenPlano()).isNotBlank();
    }

    @Test
    void unTokenUsadoDosVecesQuedaInvalidoYRevocaTodosLosDelUsuario() {
        guardado("usado", true, reloj.instant().plusSeconds(600));

        assertThatThrownBy(() -> service.buscarValido("usado"))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo("TOKEN_INVALIDO"));

        verify(repo).revocarTodos(usuarioId);
    }

    @Test
    void rechazaUnTokenExpirado() {
        guardado("caducado", false, reloj.instant().minusSeconds(1));

        assertThatThrownBy(() -> service.buscarValido("caducado")).isInstanceOf(ReglaNegocioException.class);
        verify(repo, never()).revocarTodos(any());
    }

    @Test
    void rechazaUnTokenDesconocidoOVacio() {
        when(repo.findByTokenHash(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscarValido("no-existe")).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> service.buscarValido(null)).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> service.buscarValido(" ")).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void aceptaUnTokenVigente() {
        RefreshToken vigente = guardado("bueno", false, reloj.instant().plusSeconds(600));

        assertThat(service.buscarValido("bueno")).isSameAs(vigente);
    }

    @Test
    void logoutRevocaElToken() {
        RefreshToken t = guardado("sesion", false, reloj.instant().plusSeconds(600));

        assertThat(service.revocar("sesion")).contains(usuarioId);
        assertThat(t.isRevocado()).isTrue();
    }
}
