package cl.trazaport.ingresos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import java.time.LocalDate;

import cl.trazaport.common.error.ReglaNegocioException;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class IngresoEsperadoServiceTest {

    @Test
    void normalizaLaPatenteSinGuionesNiEspacios() {
        assertThat(IngresoEsperadoService.normalizarPatente("ab-cd 12")).isEqualTo("ABCD12");
        assertThat(IngresoEsperadoService.normalizarPatente("BC.DF.12")).isEqualTo("BCDF12");
        assertThat(IngresoEsperadoService.normalizarPatente(null)).isEmpty();
    }

    @Test
    void escapaLosComodinesDelLike() {
        assertThat(IngresoEsperadoService.escaparLike("100%_\\")).isEqualTo("100\\%\\_\\\\");
    }

    @Test
    void determinaElEstadoDelIngreso() {
        LocalDate hoy = LocalDate.of(2026, 6, 15);
        assertThat(IngresoEsperadoService.estadoIngreso(hoy, hoy, 0)).isEqualTo("ESPERADO");
        assertThat(IngresoEsperadoService.estadoIngreso(hoy.plusDays(2), hoy, 0)).isEqualTo("ESPERADO");
        assertThat(IngresoEsperadoService.estadoIngreso(hoy.minusDays(1), hoy, 0)).isEqualTo("ATRASADO");
        assertThat(IngresoEsperadoService.estadoIngreso(hoy.minusDays(1), hoy, 1)).isEqualTo("RECIBIDO");
        assertThat(IngresoEsperadoService.estadoIngreso(null, hoy, 0)).isEqualTo("ESPERADO");
    }

    @Test
    void rechazaRangoInvertidoYTextosExcesivos() {
        var service = new IngresoEsperadoService(mock(JdbcTemplate.class), Clock.systemUTC());
        assertThatThrownBy(() -> service.buscar("", LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 1)))
                .isInstanceOf(ReglaNegocioException.class)
                .satisfies(e -> assertThat(((ReglaNegocioException) e).getCodigo()).isEqualTo("RN_REPORTE_RANGO"));
        assertThatThrownBy(() -> service.buscar("x".repeat(41), null, null))
                .isInstanceOf(ReglaNegocioException.class)
                .satisfies(e -> assertThat(((ReglaNegocioException) e).getCodigo()).isEqualTo("RN_BUSQUEDA_LARGA"));
    }
}
