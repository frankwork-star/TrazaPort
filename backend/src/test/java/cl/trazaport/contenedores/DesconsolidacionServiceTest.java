package cl.trazaport.contenedores;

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
import java.util.UUID;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.common.evento.EventoService;
import cl.trazaport.incidencias.IncidenciaDto;
import cl.trazaport.incidencias.IncidenciaService;
import cl.trazaport.incidencias.IncidenciaSolicitud;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

/** Se reemplazan las lecturas a la base (leer) y se verifican las decisiones del servicio. */
class DesconsolidacionServiceTest {

    private final IncidenciaService incidencias = mock(IncidenciaService.class);
    private final EventoService eventos = mock(EventoService.class);
    private final AuditoriaService auditoria = mock(AuditoriaService.class);
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final Clock reloj = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);
    private final UUID usuario = UUID.randomUUID();
    private final UUID contenedor = UUID.randomUUID();
    private final UUID documento = UUID.randomUUID();

    private String estado = "RECIBIDO";
    private String estadoDoc = "PENDIENTE_DESTINACION";
    private int declarados = 10;
    private DesconsolidacionService service;

    @BeforeEach
    void preparar() {
        service = new DesconsolidacionService(jdbc, incidencias, eventos, auditoria, reloj) {
            @Override
            Datos leer(UUID id) {
                return new Datos("DEMU1234560", estado, documento, "MBL-1", declarados, estadoDoc);
            }
        };
        when(jdbc.update(any(String.class), any(Object[].class))).thenReturn(1);
    }

    private void recibidos(int n) {
        when(jdbc.queryForObject(any(String.class), any(Class.class), any(Object[].class))).thenReturn(n);
    }

    private void esperaCodigo(Runnable r, String codigo) {
        assertThatThrownBy(r::run).isInstanceOf(ReglaNegocioException.class)
                .satisfies(e -> assertThat(((ReglaNegocioException) e).getCodigo()).isEqualTo(codigo));
    }

    @Test
    void soloSeDesconsolidaUnContenedorRecibido() {
        estado = "ESPERADO";
        esperaCodigo(() -> service.desconsolidar(contenedor, null, usuario), "RN_DESCONSOLIDACION_ESTADO");
        estado = "DESCONSOLIDADO";
        esperaCodigo(() -> service.desconsolidar(contenedor, null, usuario), "RN_DESCONSOLIDACION_ESTADO");
    }

    @Test
    void unDocumentoRetenidoImpideDesconsolidar() {
        estadoDoc = "RETENIDO";
        esperaCodigo(() -> service.desconsolidar(contenedor, null, usuario), "RN_DESCONSOLIDACION_DOC_RETENIDO");
        verify(eventos, never()).registrar(any());
    }

    @Test
    void sinConfirmarUnaDiferenciaSeRechazaYNoCambiaNada() {
        recibidos(8);
        esperaCodigo(() -> service.desconsolidar(contenedor, new DesconsolidarSolicitud(false, null), usuario),
                "RN_DESCONSOLIDACION_SUMA");
        verify(incidencias, never()).crear(any(), any());
        verify(jdbc, never()).update(any(String.class), any(Object[].class));
    }

    @Test
    void confirmandoUnFaltanteAbreLaIncidenciaYDesconsolida() {
        recibidos(8);
        UUID incidenciaId = UUID.randomUUID();
        when(incidencias.crear(any(), any())).thenReturn(new IncidenciaDto(incidenciaId, "FALTANTE", "ABIERTA",
                "d", 2, null, null, null, null, documento, "MBL-1", "x", reloj.instant(), null, null));

        DesconsolidacionDto r = service.desconsolidar(contenedor, new DesconsolidarSolicitud(true, "ok"), usuario);

        assertThat(r.estado()).isEqualTo("DESCONSOLIDADO");
        assertThat(r.diferencia()).isEqualTo(-2);
        assertThat(r.incidenciaId()).isEqualTo(incidenciaId);
        ArgumentCaptor<IncidenciaSolicitud> sol = ArgumentCaptor.forClass(IncidenciaSolicitud.class);
        verify(incidencias).crear(sol.capture(), any());
        assertThat(sol.getValue().tipo()).isEqualTo("FALTANTE");
        assertThat(sol.getValue().bultosDiferencia()).isEqualTo(2);
        assertThat(sol.getValue().documentoId()).isEqualTo(documento);
    }

    @Test
    void unSobranteSeRegistraComoSobrante() {
        recibidos(12);
        when(incidencias.crear(any(), any())).thenReturn(new IncidenciaDto(UUID.randomUUID(), "SOBRANTE", "ABIERTA",
                "d", 2, null, null, null, null, documento, "MBL-1", "x", reloj.instant(), null, null));
        service.desconsolidar(contenedor, new DesconsolidarSolicitud(true, null), usuario);
        ArgumentCaptor<IncidenciaSolicitud> sol = ArgumentCaptor.forClass(IncidenciaSolicitud.class);
        verify(incidencias).crear(sol.capture(), any());
        assertThat(sol.getValue().tipo()).isEqualTo("SOBRANTE");
    }

    @Test
    void siCoincidenNoSeAbreIncidenciaYNoHaceFaltaConfirmar() {
        recibidos(10);
        DesconsolidacionDto r = service.desconsolidar(contenedor, null, usuario);
        assertThat(r.diferencia()).isZero();
        assertThat(r.incidenciaId()).isNull();
        verify(incidencias, never()).crear(any(), any());
    }

    @Test
    void siOtroUsuarioLoDesconsolidoAntesHayConflicto() {
        recibidos(10);
        when(jdbc.update(any(String.class), any(Object[].class))).thenReturn(0);
        esperaCodigo(() -> service.desconsolidar(contenedor, null, usuario), "RN_DESCONSOLIDACION_CONFLICTO");
    }
}
