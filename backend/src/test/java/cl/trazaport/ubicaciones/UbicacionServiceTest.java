package cl.trazaport.ubicaciones;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UbicacionServiceTest {

    @Mock UbicacionRepository repo;
    @Mock AuditoriaService auditoria;
    private UbicacionService service;

    @BeforeEach
    void preparar() {
        when(repo.codigosExistentes(anyCollection())).thenReturn(List.of());
        when(repo.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(repo.save(any(Ubicacion.class))).thenAnswer(inv -> inv.getArgument(0));
        service = new UbicacionService(repo, auditoria);
    }

    private static String codigoDe(Throwable t) {
        return ((ReglaNegocioException) t).getCodigo();
    }

    private static GenerarSolicitud rango(int f1, int f2, int p1, int p2, int n1, int n2) {
        return new GenerarSolicitud("normal", "b", f1, f2, p1, p2, n1, n2, 4);
    }

    @Test
    void elCodigoTieneFormatoZonaFilaPosicionNivel() {
        assertThat(Ubicacion.construirCodigo("B", 4, 12, 2)).isEqualTo("B-04-12-02");
    }

    @Test
    void generaTodasLasCombinacionesDelRango() {
        List<UbicacionDto> creadas = service.generar(rango(1, 2, 1, 3, 1, 2));

        assertThat(creadas).hasSize(12);
        assertThat(creadas).extracting(UbicacionDto::codigo).contains("B-01-01-01", "B-02-03-02");
        assertThat(creadas).allSatisfy(u -> {
            assertThat(u.tipoZona()).isEqualTo("NORMAL");
            assertThat(u.capacidad()).isEqualTo(4);
        });
        verify(auditoria).registrar(any(String.class), any(String.class), any(), any(), any());
    }

    @Test
    void rechazaTodoSiAlgunCodigoYaExiste() {
        when(repo.codigosExistentes(anyCollection())).thenReturn(List.of("B-01-02-01"));

        assertThatThrownBy(() -> service.generar(rango(1, 1, 1, 3, 1, 1)))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_UBICACION_DUPLICADA"));
        verify(repo, never()).saveAll(any());
    }

    @Test
    void rechazaRangoInvertido() {
        assertThatThrownBy(() -> service.generar(rango(5, 2, 1, 1, 1, 1)))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_UBICACION_RANGO_INVALIDO"));
    }

    @Test
    void rechazaRangoExcesivo() {
        // 99 x 99 x 1 = 9801 > 2000
        assertThatThrownBy(() -> service.generar(rango(1, 99, 1, 99, 1, 1)))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_UBICACION_RANGO_EXCESIVO"));
    }

    @Test
    void rechazaTipoDeZonaInvalido() {
        var s = new UbicacionSolicitud("BODEGA", "A", 1, 1, 1, 2);
        assertThatThrownBy(() -> service.crear(s))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_UBICACION_TIPO_INVALIDO"));
    }

    @Test
    void crearConCodigoExistenteDa409() {
        when(repo.existsByCodigo("A-01-01-01")).thenReturn(true);
        var s = new UbicacionSolicitud("NORMAL", "a", 1, 1, 1, 2);
        assertThatThrownBy(() -> service.crear(s))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_UBICACION_DUPLICADA"));
    }
}
