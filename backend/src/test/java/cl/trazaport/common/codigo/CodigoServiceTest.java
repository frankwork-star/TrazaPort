package cl.trazaport.common.codigo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.Set;

import cl.trazaport.common.error.ReglaNegocioException;
import org.junit.jupiter.api.Test;

class CodigoServiceTest {

    private final CodigoService service = new CodigoService();

    @Test
    void generaCodigosValidosDe8SimbolosDelAlfabeto() {
        for (int i = 0; i < 2000; i++) {
            String c = service.generar();
            assertThat(c).hasSize(8).matches("[2-9A-HJ-NP-Z]{8}");
            assertThat(CodigoService.esValido(c)).isTrue();
        }
    }

    @Test
    void noGeneraSecuenciasNiRepeticionesEnUnaMuestraGrande() {
        Set<String> vistos = new HashSet<>();
        for (int i = 0; i < 5000; i++) {
            vistos.add(service.generar());
        }
        assertThat(vistos).hasSize(5000);
    }

    @Test
    void detectaCualquierCambioDeUnSoloCaracter() {
        String c = service.generar();
        for (int pos = 0; pos < 8; pos++) {
            for (char otro : CodigoService.ALFABETO.toCharArray()) {
                if (otro == c.charAt(pos)) {
                    continue;
                }
                String mal = c.substring(0, pos) + otro + c.substring(pos + 1);
                assertThat(CodigoService.esValido(mal)).as("posición %d → %c", pos, otro).isFalse();
            }
        }
    }

    @Test
    void normalizaMinusculasGuionesYEspacios() {
        String c = service.generar();
        String digitado = (c.substring(0, 4) + "-" + c.substring(4)).toLowerCase().replace("-", " - ");
        assertThat(service.normalizar(digitado)).isEqualTo(c);
    }

    @Test
    void codigoMalDigitadoSeRechazaSinConsultarLaBase() {
        assertThatThrownBy(() -> service.normalizar("AAAA-AAAB"))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo("RN_CODIGO_INVALIDO"));
        assertThatThrownBy(() -> service.normalizar(null)).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> service.normalizar("0000-0000")).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void formateaConGuion() {
        assertThat(CodigoService.formatear("ABCD2345")).isEqualTo("ABCD-2345");
    }

    @Test
    void generarUnicoReintentaSiElCodigoYaExiste() {
        int[] llamadas = {0};
        String c = service.generarUnico(x -> ++llamadas[0] < 3);
        assertThat(llamadas[0]).isEqualTo(3);
        assertThat(CodigoService.esValido(c)).isTrue();
    }
}
