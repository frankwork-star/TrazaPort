package cl.trazaport.conciliaciones;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.common.evento.EventoService;
import cl.trazaport.common.evento.EventoService.NuevoEvento;
import cl.trazaport.inventario.UnidadLogistica;
import cl.trazaport.inventario.UnidadRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

class ConciliacionServiceTest {

    private final UnidadRepository unidades = mock(UnidadRepository.class);
    private final EventoService eventos = mock(EventoService.class);
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final Clock reloj = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);
    private final UUID contador = UUID.randomUUID();
    private final UUID jefe = UUID.randomUUID();
    private UnidadLogistica u;
    private int abiertas = 0;
    private String estadoConciliacion = "PENDIENTE";
    private int bultosContados = 8;
    private int bultosSistemaEnConteo = 10;
    private ConciliacionService service;

    @BeforeEach
    void preparar() {
        u = new UnidadLogistica();
        u.setId(UUID.randomUUID());
        u.setBultos(10);
        u.setEstadoOperativo("ALMACENADA");
        when(unidades.findById(u.getId())).thenReturn(Optional.of(u));
        service = new ConciliacionService(jdbc, unidades, eventos, mock(AuditoriaService.class), reloj) {
            @Override
            public ConciliacionDto obtener(UUID id) {
                return new ConciliacionDto(id, u.getId(), "X", "desc", bultosSistemaEnConteo, bultosContados,
                        bultosContados - bultosSistemaEnConteo, estadoConciliacion, "Dañados en patio",
                        "inv@demo.cl", null, reloj.instant(), null);
            }

            @Override
            protected int abiertas(UUID unidadId) {
                return abiertas;
            }

            @Override
            protected int marcarAjustada(UUID id, UUID aprobadorId, Instant ahora) {
                return 1;
            }

            @Override
            protected int marcarInvestigando(UUID id) {
                return 1;
            }

            @Override
            protected UUID contador(UUID id) {
                return contador;
            }
        };
    }

    private void esperaCodigo(Runnable r, String codigo) {
        assertThatThrownBy(r::run).isInstanceOf(ReglaNegocioException.class)
                .satisfies(e -> assertThat(((ReglaNegocioException) e).getCodigo()).isEqualTo(codigo));
    }

    @Test
    void conteoConDiferenciaSinMotivoSeRechaza() {
        esperaCodigo(() -> service.contar(new ConciliacionSolicitud(u.getId(), 8, " "), contador),
                "RN_AJUSTE_SIN_MOTIVO");
    }

    @Test
    void conteoConDiferenciaYMotivoSeRegistra() {
        assertThat(service.contar(new ConciliacionSolicitud(u.getId(), 8, "Dañados"), contador)).isNotNull();
        verify(eventos, never()).registrar(org.mockito.ArgumentMatchers.any());
        assertThat(u.getBultos()).isEqualTo(10); // contar no modifica la unidad
    }

    @Test
    void conteoIgualAlSistemaNoRequiereMotivo() {
        assertThat(service.contar(new ConciliacionSolicitud(u.getId(), 10, null), contador)).isNotNull();
    }

    @Test
    void unaSolaConciliacionAbiertaPorUnidad() {
        abiertas = 1;
        esperaCodigo(() -> service.contar(new ConciliacionSolicitud(u.getId(), 8, "x"), contador),
                "RN_CONCILIACION_ABIERTA");
    }

    @Test
    void unidadDespachadaNoSeConcilia() {
        u.setEstadoOperativo("DESPACHADA");
        esperaCodigo(() -> service.contar(new ConciliacionSolicitud(u.getId(), 8, "x"), contador),
                "RN_CONCILIACION_ESTADO");
    }

    @Test
    void elQueContoNoPuedeAprobarSuPropioAjuste() {
        esperaCodigo(() -> service.ajustar(UUID.randomUUID(), contador), "RN_AJUSTE_SIN_APROBACION");
        verify(unidades, never()).saveAndFlush(u);
    }

    @Test
    void otroJefeAjustaLosBultosYGeneraEventoAjuste() {
        service.ajustar(UUID.randomUUID(), jefe);

        assertThat(u.getBultos()).isEqualTo(8);
        verify(unidades).saveAndFlush(u);
        ArgumentCaptor<NuevoEvento> ev = ArgumentCaptor.forClass(NuevoEvento.class);
        verify(eventos).registrar(ev.capture());
        assertThat(ev.getValue().tipo()).isEqualTo("AJUSTE");
        assertThat(ev.getValue().unidadId()).isEqualTo(u.getId());
    }

    @Test
    void ajusteDesactualizadoSeRechazaConConflicto() {
        u.setBultos(9); // alguien movió bultos después del conteo
        esperaCodigo(() -> service.ajustar(UUID.randomUUID(), jefe), "RN_CONCILIACION_DESACTUALIZADA");
        verify(unidades, never()).saveAndFlush(u);
    }

    @Test
    void unidadPreparadaNoSeAjusta() {
        u.setEstadoOperativo("PREPARADA");
        esperaCodigo(() -> service.ajustar(UUID.randomUUID(), jefe), "RN_CONCILIACION_ESTADO");
    }

    @Test
    void conciliacionYaAjustadaNoSeAjustaDeNuevo() {
        estadoConciliacion = "AJUSTADA";
        esperaCodigo(() -> service.ajustar(UUID.randomUUID(), jefe), "RN_CONCILIACION_ESTADO");
    }

    @Test
    void soloPendienteSePuedeInvestigar() {
        estadoConciliacion = "AJUSTADA";
        esperaCodigo(() -> service.investigar(UUID.randomUUID()), "RN_CONCILIACION_ESTADO");
    }
}
