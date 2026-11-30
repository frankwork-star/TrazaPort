package cl.trazaport.inventario;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class PermanenciaTest {

    private final List<Integer> umbrales = Permanencia.umbrales("60,75,85");

    @Test
    void unaUnidadConSesentaYUnDiasAlcanzaElPrimerUmbral() {
        assertThat(Permanencia.nivel(61, umbrales)).isEqualTo(60);
    }

    @Test
    void elNivelEsElMayorUmbralAlcanzado() {
        assertThat(Permanencia.nivel(59, umbrales)).isZero();
        assertThat(Permanencia.nivel(60, umbrales)).isEqualTo(60);
        assertThat(Permanencia.nivel(80, umbrales)).isEqualTo(75);
        assertThat(Permanencia.nivel(120, umbrales)).isEqualTo(85);
    }

    @Test
    void parseaUmbralesIgnorandoBasuraYUsaPorDefectoSiNoHayNinguno() {
        assertThat(Permanencia.umbrales(" 85, x, 60 ,75")).containsExactly(60, 75, 85);
        assertThat(Permanencia.umbrales("abc")).containsExactly(60, 75, 85);
        assertThat(Permanencia.umbrales(null)).containsExactly(60, 75, 85);
    }

    @Test
    void diasYVencimientoSeCuentanEnDiasCorridos() {
        LocalDate recepcion = LocalDate.of(2026, 1, 1);
        assertThat(Permanencia.dias(recepcion, LocalDate.of(2026, 3, 2))).isEqualTo(60);
        LocalDate limite = recepcion.plusDays(90);
        assertThat(Permanencia.vencida(limite, limite)).isFalse();
        assertThat(Permanencia.vencida(limite, limite.plusDays(1))).isTrue();
    }
}
