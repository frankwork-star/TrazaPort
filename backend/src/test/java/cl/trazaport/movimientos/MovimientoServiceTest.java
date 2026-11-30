package cl.trazaport.movimientos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import cl.trazaport.auth.UsuarioAutenticado;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.common.evento.EventoService;
import cl.trazaport.inventario.ConsultaInventarioService;
import cl.trazaport.inventario.UnidadLogistica;
import cl.trazaport.inventario.UnidadRepository;
import cl.trazaport.ubicaciones.Ubicacion;
import cl.trazaport.ubicaciones.UbicacionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MovimientoServiceTest {

    @Mock UnidadRepository unidades;
    @Mock UbicacionRepository ubicaciones;
    @Mock ConsultaInventarioService consulta;
    @Mock EventoService eventos;
    @Mock JdbcTemplate jdbc;

    private final Clock reloj = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);
    private final UsuarioAutenticado operador = new UsuarioAutenticado(UUID.randomUUID(), "o@demo.cl", "OPERADOR", null);
    private UnidadLogistica u;
    private Ubicacion destino;
    private MovimientoService service;

    @BeforeEach
    void preparar() {
        u = new UnidadLogistica();
        u.setId(UUID.randomUUID());
        u.setEstadoOperativo("ALMACENADA");
        u.setEstadoAduanero("LIBERADA");
        u.setPesoKg(BigDecimal.ONE);
        u.setFechaLimiteDeposito(LocalDate.of(2026, 9, 1));
        destino = Ubicacion.nueva("NORMAL", "A", 1, 1, 1, 2);
        destino.setId(UUID.randomUUID());
        when(consulta.cargarParaMover(eq(u.getId()), any())).thenReturn(u);
        when(consulta.hoy()).thenReturn(LocalDate.of(2026, 6, 15));
        when(ubicaciones.findById(destino.getId())).thenReturn(Optional.of(destino));
        when(unidades.ocupacion(eq(destino.getId()), any())).thenReturn(0L);
        service = new MovimientoService(unidades, ubicaciones, consulta, eventos, jdbc, reloj);
    }

    private MovimientoSolicitud pedido(int version) {
        return new MovimientoSolicitud(null, u.getId(), destino.getId(), version, "RF-01", null);
    }

    private void esperaCodigo(Runnable r, String codigo) {
        assertThatThrownBy(r::run).isInstanceOfSatisfying(ReglaNegocioException.class,
                e -> assertThat(e.getCodigo()).isEqualTo(codigo));
    }

    @Test
    void laPrimeraUbicacionGeneraEventoUbicacionYLaSiguienteReubicacion() {
        service.mover(pedido(0), operador);
        ArgumentCaptor<EventoService.NuevoEvento> ev = ArgumentCaptor.forClass(EventoService.NuevoEvento.class);
        verify(eventos).registrar(ev.capture());
        assertThat(ev.getValue().tipo()).isEqualTo("UBICACION");
        assertThat(ev.getValue().ubicacionDestinoId()).isEqualTo(destino.getId());
        assertThat(u.getUbicacionId()).isEqualTo(destino.getId());

        Ubicacion otra = Ubicacion.nueva("NORMAL", "A", 1, 2, 1, 2);
        otra.setId(UUID.randomUUID());
        when(ubicaciones.findById(otra.getId())).thenReturn(Optional.of(otra));
        when(unidades.ocupacion(eq(otra.getId()), any())).thenReturn(0L);
        service.mover(new MovimientoSolicitud(null, u.getId(), otra.getId(), 0, null, null), operador);
        verify(eventos, org.mockito.Mockito.times(2)).registrar(ev.capture());
        assertThat(ev.getValue().tipo()).isEqualTo("REUBICACION");
        assertThat(ev.getValue().ubicacionOrigenId()).isEqualTo(destino.getId());
    }

    @Test
    void noSeMueveLoPreparadoNiLoDespachado() {
        u.setEstadoOperativo("PREPARADA");
        esperaCodigo(() -> service.mover(pedido(0), operador), "RN_MOVIMIENTO_ESTADO");
        u.setEstadoOperativo("DESPACHADA");
        esperaCodigo(() -> service.mover(pedido(0), operador), "RN_MOVIMIENTO_ESTADO");
        verify(eventos, never()).registrar(any());
    }

    @Test
    void versionDistintaEs409() {
        assertThatThrownBy(() -> service.mover(pedido(5), operador)).isInstanceOfSatisfying(
                ReglaNegocioException.class, e -> {
                    assertThat(e.getCodigo()).isEqualTo("RN_VERSION_CONFLICTO");
                    assertThat(e.getStatus().value()).isEqualTo(409);
                });
    }

    @Test
    void elBloqueoOptimistaDeLaBaseTambienDa409() {
        when(unidades.saveAndFlush(any())).thenThrow(new OptimisticLockingFailureException("x"));
        esperaCodigo(() -> service.mover(pedido(0), operador), "RN_VERSION_CONFLICTO");
        verify(eventos, never()).registrar(any());
    }

    @Test
    void ubicacionInactivaLlenaOZonaIncompatibleSeRechazan() {
        destino.setActiva(false);
        esperaCodigo(() -> service.mover(pedido(0), operador), "RN_UBICACION_INACTIVA");
        destino.setActiva(true);

        when(unidades.ocupacion(eq(destino.getId()), any())).thenReturn(2L);
        esperaCodigo(() -> service.mover(pedido(0), operador), "RN_UBICACION_CAPACIDAD");
        when(unidades.ocupacion(eq(destino.getId()), any())).thenReturn(1L);
        service.mover(pedido(0), operador); // queda 1 lugar libre

        u.setEstadoAduanero("RETENIDA");
        u.setUbicacionId(null);
        esperaCodigo(() -> service.mover(pedido(0), operador), "RN_UBICACION_ZONA");
    }

    @Test
    void zonaSubastaSoloParaUnidadesVencidas() {
        Ubicacion subasta = Ubicacion.nueva("SUBASTA", "S", 1, 1, 1, 5);
        subasta.setId(UUID.randomUUID());
        when(ubicaciones.findById(subasta.getId())).thenReturn(Optional.of(subasta));
        var p = new MovimientoSolicitud(null, u.getId(), subasta.getId(), 0, null, null);
        esperaCodigo(() -> service.mover(p, operador), "RN_UBICACION_ZONA");
        u.setFechaLimiteDeposito(LocalDate.of(2026, 6, 1));
        service.mover(p, operador);
        assertThat(u.getUbicacionId()).isEqualTo(subasta.getId());
    }

    @Test
    void moverALaMismaUbicacionSeRechaza() {
        u.setUbicacionId(destino.getId());
        esperaCodigo(() -> service.mover(pedido(0), operador), "RN_MOVIMIENTO_MISMA_UBICACION");
    }

    @Test
    void sinCodigoNiIdEsError() {
        esperaCodigo(() -> service.mover(new MovimientoSolicitud(" ", null, destino.getId(), 0, null, null), operador),
                "RN_MOVIMIENTO_UNIDAD");
    }
}
