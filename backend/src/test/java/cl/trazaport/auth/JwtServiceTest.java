package cl.trazaport.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import cl.trazaport.config.TrazaPortProperties;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRETO = "0123456789abcdef0123456789abcdef-secreto-de-prueba";

    private static TrazaPortProperties props(String secreto, int minutos) {
        return new TrazaPortProperties(new TrazaPortProperties.Jwt(secreto, minutos), 12, false, "",
                new TrazaPortProperties.Bootstrap("", ""));
    }

    private final UsuarioAutenticado usuario =
            new UsuarioAutenticado(UUID.randomUUID(), "ana@demo.cl", "OPERADOR", null);

    @Test
    void generaYValidaUnToken() {
        var reloj = new RelojMutable(Instant.parse("2026-11-29T12:00:00Z"));
        var jwt = new JwtService(props(SECRETO, 30), reloj);

        var resultado = jwt.validar(jwt.generar(usuario));

        assertThat(resultado).contains(usuario);
    }

    @Test
    void conservaElClienteIdEnElToken() {
        var reloj = new RelojMutable(Instant.parse("2026-11-29T12:00:00Z"));
        var jwt = new JwtService(props(SECRETO, 30), reloj);
        var cliente = new UsuarioAutenticado(UUID.randomUUID(), "c@demo.cl", "CLIENTE", UUID.randomUUID());

        assertThat(jwt.validar(jwt.generar(cliente))).contains(cliente);
    }

    @Test
    void rechazaUnTokenExpirado() {
        var reloj = new RelojMutable(Instant.parse("2026-11-29T12:00:00Z"));
        var jwt = new JwtService(props(SECRETO, 30), reloj);
        String token = jwt.generar(usuario);

        reloj.avanzar(Duration.ofMinutes(31));

        assertThat(jwt.validar(token)).isEmpty();
    }

    @Test
    void rechazaUnTokenAlterado() {
        var reloj = new RelojMutable(Instant.parse("2026-11-29T12:00:00Z"));
        var jwt = new JwtService(props(SECRETO, 30), reloj);
        String token = jwt.generar(usuario);
        String alterado = token.substring(0, token.length() - 2) + (token.endsWith("AA") ? "BB" : "AA");

        assertThat(jwt.validar(alterado)).isEmpty();
    }

    @Test
    void rechazaUnTokenFirmadoConOtraClave() {
        var reloj = new RelojMutable(Instant.parse("2026-11-29T12:00:00Z"));
        var emisor = new JwtService(props("otra-clave-distinta-de-al-menos-32-caracteres!!", 30), reloj);
        var validador = new JwtService(props(SECRETO, 30), reloj);

        assertThat(validador.validar(emisor.generar(usuario))).isEmpty();
    }

    @Test
    void rechazaTextoQueNoEsUnToken() {
        var jwt = new JwtService(props(SECRETO, 30), new RelojMutable(Instant.now()));

        assertThat(jwt.validar("basura")).isEmpty();
        assertThat(jwt.validar("")).isEmpty();
    }

    @Test
    void exigeUnSecretoDeAlMenos32Caracteres() {
        var reloj = new RelojMutable(Instant.now());

        assertThatThrownBy(() -> new JwtService(props("corto", 30), reloj))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtService(props(null, 30), reloj))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void informaLaVigenciaEnSegundos() {
        var jwt = new JwtService(props(SECRETO, 30), new RelojMutable(Instant.now()));

        assertThat(jwt.expiresInSeconds()).isEqualTo(1800);
    }
}
