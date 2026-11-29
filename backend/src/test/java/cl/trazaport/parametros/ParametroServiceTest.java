package cl.trazaport.parametros;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Constructor;
import java.util.Optional;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ParametroServiceTest {

    @Mock ParametroRepository repo;
    @Mock AuditoriaService auditoria;
    private ParametroService service;

    private static Parametro parametro(String clave, String valor) throws Exception {
        Constructor<Parametro> c = Parametro.class.getDeclaredConstructor();
        c.setAccessible(true);
        Parametro p = c.newInstance();
        ReflectionTestUtils.setField(p, "clave", clave);
        ReflectionTestUtils.setField(p, "valor", valor);
        return p;
    }

    @BeforeEach
    void preparar() throws Exception {
        when(repo.findById("plazo_deposito_dias")).thenReturn(Optional.of(parametro("plazo_deposito_dias", "90")));
        when(repo.findById("prefijo_comprobante")).thenReturn(Optional.of(parametro("prefijo_comprobante", "CR")));
        when(repo.findById("alerta_permanencia_dias")).thenReturn(Optional.of(parametro("alerta_permanencia_dias", "60,75,85")));
        when(repo.findById("no_existe")).thenReturn(Optional.empty());
        service = new ParametroService(repo, auditoria);
    }

    @Test
    void leeDeLaBaseUnaVezYLuegoDeLaCache() {
        assertThat(service.obtenerEntero("plazo_deposito_dias", 1)).isEqualTo(90);
        assertThat(service.obtenerEntero("plazo_deposito_dias", 1)).isEqualTo(90);
        verify(repo, times(1)).findById("plazo_deposito_dias");
    }

    @Test
    void cambiarElValorSeReflejaSinReiniciar() {
        assertThat(service.obtenerEntero("plazo_deposito_dias", 1)).isEqualTo(90);

        service.actualizar("plazo_deposito_dias", " 120 ");

        // La edición dejó el valor nuevo en la entidad; la caché se descartó (sin transacción activa: de inmediato).
        assertThat(service.obtenerEntero("plazo_deposito_dias", 1)).isEqualTo(120);
        verify(auditoria).registrar(
                org.mockito.ArgumentMatchers.eq("PARAMETRO_ACTUALIZADO"), org.mockito.ArgumentMatchers.eq("parametro"),
                org.mockito.ArgumentMatchers.eq("plazo_deposito_dias"), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void valorPorDefectoSiNoExiste() {
        assertThat(service.obtenerEntero("no_existe", 7)).isEqualTo(7);
    }

    @Test
    void validaCadaClave() {
        assertThatThrownBy(() -> service.actualizar("plazo_deposito_dias", "0")).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> service.actualizar("plazo_deposito_dias", "abc")).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> service.actualizar("prefijo_comprobante", "cr1")).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> service.actualizar("alerta_permanencia_dias", "85,60")).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> service.actualizar("alerta_permanencia_dias", "60,x")).isInstanceOf(ReglaNegocioException.class);
        service.actualizar("alerta_permanencia_dias", "30, 60, 90");
        service.actualizar("prefijo_comprobante", "REC");
    }

    @Test
    void parametroInexistenteDa404() {
        assertThatThrownBy(() -> service.actualizar("no_existe", "1"))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo("PARAMETRO_NO_ENCONTRADO"));
    }
}
