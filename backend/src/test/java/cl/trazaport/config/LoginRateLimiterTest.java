package cl.trazaport.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import cl.trazaport.auth.RelojMutable;
import org.junit.jupiter.api.Test;

class LoginRateLimiterTest {

    @Test
    void permiteHastaElMaximoYLuegoBloquea() {
        var reloj = new RelojMutable(Instant.parse("2026-11-29T12:00:00Z"));
        var limiter = new LoginRateLimiter(3, 60_000, reloj);

        assertThat(limiter.permitir("1.1.1.1")).isTrue();
        assertThat(limiter.permitir("1.1.1.1")).isTrue();
        assertThat(limiter.permitir("1.1.1.1")).isTrue();
        assertThat(limiter.permitir("1.1.1.1")).isFalse();
    }

    @Test
    void cadaIpTieneSuPropioContador() {
        var limiter = new LoginRateLimiter(1, 60_000, new RelojMutable(Instant.now()));

        assertThat(limiter.permitir("1.1.1.1")).isTrue();
        assertThat(limiter.permitir("2.2.2.2")).isTrue();
        assertThat(limiter.permitir("1.1.1.1")).isFalse();
    }

    @Test
    void despuesDeLaVentanaVuelveAPermitir() {
        var reloj = new RelojMutable(Instant.parse("2026-11-29T12:00:00Z"));
        var limiter = new LoginRateLimiter(1, 60_000, reloj);

        assertThat(limiter.permitir("1.1.1.1")).isTrue();
        assertThat(limiter.permitir("1.1.1.1")).isFalse();
        reloj.avanzar(Duration.ofSeconds(61));
        assertThat(limiter.permitir("1.1.1.1")).isTrue();
    }
}
