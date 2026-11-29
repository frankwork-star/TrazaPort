package cl.trazaport.common.numerador;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import cl.trazaport.common.error.ReglaNegocioException;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

/**
 * Prueba lógica con JdbcTemplate simulado: bloquea antes de avanzar y devuelve ultimo + 1.
 * La prueba de concurrencia real (varios hilos contra PostgreSQL) requiere una base real y no está aquí.
 */
class NumeradorServiceTest {

    @Test
    @SuppressWarnings("unchecked")
    void bloqueaLaFilaYLuegoAvanzaDevolviendoElSiguiente() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(eq(NumeradorService.SQL_BLOQUEAR), any(RowMapper.class), eq("comprobante_recepcion")))
                .thenReturn(List.of(41L));
        NumeradorService service = new NumeradorService(jdbc);

        assertThat(service.siguiente("comprobante_recepcion")).isEqualTo(42L);

        InOrder orden = inOrder(jdbc);
        orden.verify(jdbc).query(eq(NumeradorService.SQL_BLOQUEAR), any(RowMapper.class), eq("comprobante_recepcion"));
        orden.verify(jdbc).update(NumeradorService.SQL_AVANZAR, "comprobante_recepcion");
    }

    @Test
    @SuppressWarnings("unchecked")
    void numeradorInexistenteEsErrorDeNegocio() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(eq(NumeradorService.SQL_BLOQUEAR), any(RowMapper.class), eq("nada"))).thenReturn(List.of());
        assertThatThrownBy(() -> new NumeradorService(jdbc).siguiente("nada"))
                .isInstanceOf(ReglaNegocioException.class);
    }
}
