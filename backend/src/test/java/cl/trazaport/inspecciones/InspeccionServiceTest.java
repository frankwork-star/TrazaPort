package cl.trazaport.inspecciones;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
import cl.trazaport.common.evento.EstadoPolicy;
import cl.trazaport.common.evento.EventoService;
import cl.trazaport.common.evento.EventoService.NuevoEvento;
import cl.trazaport.inventario.UnidadLogistica;
import cl.trazaport.inventario.UnidadRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

class InspeccionServiceTest {

    private final UnidadRepository unidades = mock(UnidadRepository.class);
    private final EventoService eventos = mock(EventoService.class);
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final Clock reloj = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);
    private final UUID usuario = UUID.randomUUID();
    private UnidadLogistica u;
    private InspeccionService service;

    @BeforeEach
    void preparar() {
        u = new UnidadLogistica();
        u.setId(UUID.randomUUID());
        u.setEstadoOperativo("ALMACENADA");
        u.setEstadoAduanero("PENDIENTE_DESTINACION");
        when(unidades.findById(u.getId())).thenReturn(Optional.of(u));
        var policy = new EstadoPolicy(mock(AuditoriaService.class));
        // obtener() consulta la base: aquí se reemplaza por un resultado fijo.
        service = new InspeccionService(jdbc, unidades, policy, eventos, mock(AuditoriaService.class), reloj) {
            @Override
            public InspeccionDto obtener(UUID id) {
                return new InspeccionDto(id, u.getId(), "X", "ADUANAS", "AFORO", "CONFORME", null, null,
                        reloj.instant(), "doc@demo.cl");
            }
        };
    }

    private static InspeccionSolicitud sol(String tipo, String resultado) {
        return new InspeccionSolicitud("ADUANAS", tipo, resultado, "REF-1", "obs");
    }

    private void esperaCodigo(Runnable r, String codigo) {
        assertThatThrownBy(r::run).isInstanceOf(ReglaNegocioException.class)
                .satisfies(e -> assertThat(((ReglaNegocioException) e).getCodigo()).isEqualTo(codigo));
    }

    @Test
    void retencionPasaLaUnidadARetenidaYGeneraEvento() {
        service.registrar(u.getId(), sol("RETENCION", "RETENIDO"), usuario);

        assertThat(u.getEstadoAduanero()).isEqualTo("RETENIDA");
        verify(unidades).saveAndFlush(u);
        ArgumentCaptor<NuevoEvento> ev = ArgumentCaptor.forClass(NuevoEvento.class);
        verify(eventos).registrar(ev.capture());
        assertThat(ev.getValue().tipo()).isEqualTo("RETENCION");
        assertThat(ev.getValue().unidadId()).isEqualTo(u.getId());
    }

    @Test
    void liberacionPasaLaUnidadALiberadaYGeneraEvento() {
        service.registrar(u.getId(), sol("LIBERACION", "LIBERADO"), usuario);

        assertThat(u.getEstadoAduanero()).isEqualTo("LIBERADA");
        ArgumentCaptor<NuevoEvento> ev = ArgumentCaptor.forClass(NuevoEvento.class);
        verify(eventos).registrar(ev.capture());
        assertThat(ev.getValue().tipo()).isEqualTo("LIBERACION");
    }

    @Test
    void unaInspeccionConformeSoloDejaConstancia() {
        service.registrar(u.getId(), sol("AFORO", "CONFORME"), usuario);

        assertThat(u.getEstadoAduanero()).isEqualTo("PENDIENTE_DESTINACION");
        verify(unidades, never()).saveAndFlush(any());
        ArgumentCaptor<NuevoEvento> ev = ArgumentCaptor.forClass(NuevoEvento.class);
        verify(eventos).registrar(ev.capture());
        assertThat(ev.getValue().tipo()).isEqualTo("INSPECCION");
    }

    @Test
    void noSeInspeccionaUnaUnidadDespachada() {
        u.setEstadoOperativo("DESPACHADA");
        esperaCodigo(() -> service.registrar(u.getId(), sol("AFORO", "CONFORME"), usuario), "RN_INSPECCION_ESTADO");
        verify(eventos, never()).registrar(any());
    }

    @Test
    void noSeRetieneUnaUnidadPreparadaParaDespacho() {
        u.setEstadoOperativo("PREPARADA");
        esperaCodigo(() -> service.registrar(u.getId(), sol("RETENCION", "RETENIDO"), usuario), "RN_INSPECCION_ESTADO");
        assertThat(u.getEstadoAduanero()).isEqualTo("PENDIENTE_DESTINACION");
    }

    @Test
    void tipoYResultadoIncoherentesSeRechazan() {
        esperaCodigo(() -> service.registrar(u.getId(), sol("RETENCION", "CONFORME"), usuario), "RN_INSPECCION_RESULTADO");
        esperaCodigo(() -> service.registrar(u.getId(), sol("LIBERACION", "RETENIDO"), usuario), "RN_INSPECCION_RESULTADO");
    }

    @Test
    void liberarUnaUnidadYaLiberadaEsUnaTransicionInvalida() {
        u.setEstadoAduanero("LIBERADA");
        esperaCodigo(() -> service.registrar(u.getId(), sol("LIBERACION", "LIBERADO"), usuario), "RN_TRANSICION_INVALIDA");
    }

    @Test
    void unaUnidadInexistenteDa404() {
        esperaCodigo(() -> service.registrar(UUID.randomUUID(), sol("AFORO", "CONFORME"), usuario), "RN_NO_ENCONTRADO");
    }
}
