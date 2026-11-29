package cl.trazaport.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cl.trazaport.common.error.ReglaNegocioException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RutTest {

    @Test
    void normalizaPuntosGuionYMinusculas() {
        assertThat(Rut.normalizar("12.345.678-5")).isEqualTo("12345678-5");
        assertThat(Rut.normalizar("123456785")).isEqualTo("12345678-5");
        assertThat(Rut.normalizar(" 76.086.428-5 ")).isEqualTo("76086428-5");
    }

    @Test
    void digitoVerificadorKyCero() {
        assertThat(Rut.normalizar("10.000.013-k")).isEqualTo("10000013-K");
        assertThat(Rut.normalizar("10000004-0")).isEqualTo("10000004-0");
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345678-4", "12345678-K", "1234-5", "abc", "", "123456789012", "12.345.678-"})
    void rechazaRutInvalido(String rut) {
        assertThatThrownBy(() -> Rut.normalizar(rut))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo("RN_RUT_INVALIDO"));
    }

    @Test
    void rechazaNulo() {
        assertThatThrownBy(() -> Rut.normalizar(null)).isInstanceOf(ReglaNegocioException.class);
    }
}
