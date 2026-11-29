package cl.trazaport.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cl.trazaport.common.error.ReglaNegocioException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class Iso6346Test {

    @ParameterizedTest
    @ValueSource(strings = {"CSQU3054383", "MSKU9070051", "TEMU6502275"})
    void aceptaNumerosValidos(String numero) {
        assertThat(Iso6346.normalizar(numero)).isEqualTo(numero);
    }

    @Test
    void normalizaMinusculasEspaciosYGuiones() {
        assertThat(Iso6346.normalizar("csqu 305438-3")).isEqualTo("CSQU3054383");
    }

    @ParameterizedTest
    @ValueSource(strings = {"CSQU3054384", "MSKU9070050", "TEMU6502276", "CSQU305438", "CSQU30543831", "1234U3054383",
            "CSQ03054383", "", "CSQU-ABCDEFG"})
    void rechazaDigitoErradoOFormatoInvalido(String numero) {
        assertThatThrownBy(() -> Iso6346.normalizar(numero))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo("RN_CONTENEDOR_NUMERO_INVALIDO"));
    }

    @Test
    void rechazaNulo() {
        assertThatThrownBy(() -> Iso6346.normalizar(null)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void valoresDeLetrasSaltanMultiplosDeOnce() {
        assertThat(Iso6346.valorLetra('A')).isEqualTo(10);
        assertThat(Iso6346.valorLetra('B')).isEqualTo(12);
        assertThat(Iso6346.valorLetra('K')).isEqualTo(21);
        assertThat(Iso6346.valorLetra('L')).isEqualTo(23);
        assertThat(Iso6346.valorLetra('V')).isEqualTo(34);
        assertThat(Iso6346.valorLetra('Z')).isEqualTo(38);
    }
}
