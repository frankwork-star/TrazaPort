package cl.trazaport.incidencias;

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

class IncidenciaServiceTest {

    private final UnidadRepository unidades = mock(UnidadRepository.class);
    private final EventoService eventos = mock(EventoService.class);
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final Clock reloj = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);
    private final UUID usuario = UUID.randomUUID();
    private UnidadLogistica u;
    private String estadoDeLaIncidencia = "ABIERTA";
    private IncidenciaService service;

    @BeforeEach
    void preparar() {
        u = new UnidadLogistica();
        u.setId(UUID.randomUUID());
        when(unidades.findById(u.getId())).thenReturn(Optional.of(u));
        var policy = new EstadoPolicy(mock(AuditoriaService.class));
        service = new IncidenciaService(jdbc, unidades, policy, eventos, mock(AuditoriaService.class), reloj) {
            @Override
            public IncidenciaDto obtener(UUID id) {
                return new IncidenciaDto(id, "DANO", estadoDeLaIncidencia, "desc", null, null, u.getId(), "X", null,
                        null, null, "u@demo.cl", reloj.instant(), null, null);
            }
        };
    }

    private void esperaCodigo(Runnable r, String codigo) {
        assertThatThrownBy(r::run).isInstanceOf(ReglaNegocioException.class)
                .satisfies(e -> assertThat(((ReglaNegocioException) e).getCodigo()).isEqualTo(codigo));
    }

    private IncidenciaSolicitud sol(String tipo, UUID unidad, Integer bultos) {
        return new IncidenciaSolicitud(tipo, "Descripción de prueba", unidad, null, null, bultos, null);
    }

    @Test
    void exigeAlMenosUnaReferencia() {
        esperaCodigo(() -> service.crear(sol("OTRA", null, null), usuario), "RN_INCIDENCIA_REFERENCIA");
    }

    @Test
    void faltanteOSobranteExigeLaDiferencia() {
        esperaCodigo(() -> service.crear(sol("FALTANTE", u.getId(), null), usuario), "RN_INCIDENCIA_DIFERENCIA");
        esperaCodigo(() -> service.crear(sol("SOBRANTE", u.getId(), null), usuario), "RN_INCIDENCIA_DIFERENCIA");
    }

    @Test
    void unDanoMarcaLaUnidadComoDanadaYGeneraEvento() {
        service.crear(sol("DANO", u.getId(), null), usuario);

        assertThat(u.getEstadoFisico()).isEqualTo(UnidadLogistica.DANADO);
        verify(unidades).saveAndFlush(u);
        ArgumentCaptor<NuevoEvento> ev = ArgumentCaptor.forClass(NuevoEvento.class);
        verify(eventos).registrar(ev.capture());
        assertThat(ev.getValue().tipo()).isEqualTo("INCIDENCIA");
    }

    @Test
    void unDanoSobreUnaUnidadYaDanadaNoRepiteElCambio() {
        u.setEstadoFisico(UnidadLogistica.DANADO);
        service.crear(sol("DANO", u.getId(), null), usuario);
        verify(unidades, never()).saveAndFlush(any());
    }

    @Test
    void unaIncidenciaDeOtroTipoNoCambiaElEstadoFisico() {
        service.crear(sol("SELLO", u.getId(), null), usuario);
        assertThat(u.getEstadoFisico()).isEqualTo(UnidadLogistica.SIN_DANOS);
    }

    @Test
    void sinResolucionNoSeCierra() {
        esperaCodigo(() -> service.cerrar(UUID.randomUUID(), "  "), "RN_INCIDENCIA_RESOLUCION");
        esperaCodigo(() -> service.cerrar(UUID.randomUUID(), null), "RN_INCIDENCIA_RESOLUCION");
    }

    @Test
    void unaIncidenciaResueltaNoSeVuelveACerrar() {
        estadoDeLaIncidencia = "RESUELTA";
        esperaCodigo(() -> service.cerrar(UUID.randomUUID(), "Se repuso el sello y se documentó"), "RN_INCIDENCIA_ESTADO");
    }

    @Test
    void soloUnaAbiertaPasaAInvestigacion() {
        estadoDeLaIncidencia = "EN_INVESTIGACION";
        esperaCodigo(() -> service.investigar(UUID.randomUUID()), "RN_INCIDENCIA_ESTADO");
    }

    @Test
    void siOtroUsuarioLaCambioAntesHayConflicto() {
        // El UPDATE condicionado al estado leído no afecta filas (el mock devuelve 0): conflicto 409.
        esperaCodigo(() -> service.cerrar(UUID.randomUUID(), "Se repuso el sello y se documentó"), "RN_INCIDENCIA_CONFLICTO");
    }
}
