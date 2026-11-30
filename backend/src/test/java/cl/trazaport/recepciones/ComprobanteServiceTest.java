package cl.trazaport.recepciones;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.parametros.ParametroService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class ComprobanteServiceTest {

    private final UUID usuario = UUID.randomUUID();
    private final Instant emision = Instant.parse("2026-06-01T10:00:00Z");
    private ComprobanteService.Fila origen;
    private final List<String> llamadas = new ArrayList<>();
    private int anulaciones = 1;
    private ComprobanteService service;

    @BeforeEach
    void preparar() {
        origen = new ComprobanteService.Fila(UUID.randomUUID(), UUID.randomUUID(), 7, 1, "DOCUMENTAL",
                new BigDecimal("400.00"), 4, null, null, false, null, emision);
        service = new ComprobanteService(mock(JdbcTemplate.class), mock(ParametroService.class),
                mock(AuditoriaService.class)) {
            @Override
            protected Optional<Fila> leerBloqueado(UUID id) {
                return id.equals(origen.id()) ? Optional.of(origen) : Optional.empty();
            }

            @Override
            protected Optional<Fila> leer(UUID id) {
                return Optional.of(new Fila(id, origen.recepcionId(), origen.numero(), origen.version() + 1, "VERIFICADO",
                        new BigDecimal("395.50"), 4, "ADU-1", "Pesaje en báscula", false, origen.id(), emision));
            }

            @Override
            protected void insertar(UUID nuevoId, Fila o, int version, ReemplazoComprobanteSolicitud s, String ref,
                    String motivo) {
                llamadas.add("insertar v" + version + " numero " + o.numero() + " emision " + o.fechaEmision());
            }

            @Override
            protected int anular(UUID id) {
                llamadas.add("anular");
                return anulaciones;
            }

            @Override
            protected void reasignarUnidades(UUID anteriorId, UUID nuevoId) {
                llamadas.add("reasignar");
            }
        };
    }

    private static ReemplazoComprobanteSolicitud sol(String tipo, String peso, int bultos) {
        return new ReemplazoComprobanteSolicitud("ADU-1", "Pesaje en báscula", tipo, new BigDecimal(peso), bultos);
    }

    private void esperaCodigo(Runnable r, String codigo) {
        assertThatThrownBy(r::run).isInstanceOf(ReglaNegocioException.class)
                .satisfies(e -> assertThat(((ReglaNegocioException) e).getCodigo()).isEqualTo(codigo));
    }

    @Test
    void elReemplazoConservaNumeroYFechaSubeLaVersionYAnulaLaAnterior() {
        var dto = service.reemplazar(origen.id(), sol("VERIFICADO", "395.50", 4), usuario);

        assertThat(llamadas).containsExactly("insertar v2 numero 7 emision " + emision, "anular", "reasignar");
        assertThat(dto.version()).isEqualTo(2);
        assertThat(dto.numero()).isEqualTo("CR-000007");
        assertThat(dto.reemplazaA()).isEqualTo(origen.id());
    }

    @Test
    void unComprobanteInexistenteDa404() {
        assertThatThrownBy(() -> service.reemplazar(UUID.randomUUID(), sol("VERIFICADO", "1", 1), usuario))
                .isInstanceOf(ReglaNegocioException.class);
        assertThat(llamadas).isEmpty();
    }

    @Test
    void noSeReemplazaUnComprobanteYaAnulado() {
        origen = new ComprobanteService.Fila(origen.id(), origen.recepcionId(), 7, 1, "DOCUMENTAL",
                new BigDecimal("400.00"), 4, null, null, true, null, emision);
        esperaCodigo(() -> service.reemplazar(origen.id(), sol("VERIFICADO", "395.50", 4), usuario),
                "RN_COMPROBANTE_REEMPLAZO");
        assertThat(llamadas).isEmpty();
    }

    @Test
    void unReemplazoSinCambiosSeRechaza() {
        esperaCodigo(() -> service.reemplazar(origen.id(), sol("DOCUMENTAL", "400", 4), usuario),
                "RN_COMPROBANTE_REEMPLAZO");
        assertThat(llamadas).isEmpty();
    }

    @Test
    void referenciaOMotivoEnBlancoSeRechazan() {
        var sinRef = new ReemplazoComprobanteSolicitud("   ", "motivo", "VERIFICADO", new BigDecimal("1"), 1);
        esperaCodigo(() -> service.reemplazar(origen.id(), sinRef, usuario), "RN_COMPROBANTE_REEMPLAZO");
        var sinMotivo = new ReemplazoComprobanteSolicitud("ADU-1", " ", "VERIFICADO", new BigDecimal("1"), 1);
        esperaCodigo(() -> service.reemplazar(origen.id(), sinMotivo, usuario), "RN_COMPROBANTE_REEMPLAZO");
    }

    @Test
    void siOtroUsuarioLoReemplazoAntesHayConflicto() {
        anulaciones = 0;
        assertThatThrownBy(() -> service.reemplazar(origen.id(), sol("VERIFICADO", "395.50", 4), usuario))
                .isInstanceOf(ReglaNegocioException.class)
                .satisfies(e -> assertThat(((ReglaNegocioException) e).getCodigo()).isEqualTo("RN_COMPROBANTE_REEMPLAZO"));
        assertThat(llamadas).doesNotContain("reasignar");
    }

    @Test
    void detectaCuandoElReemplazoCambiaAlgo() {
        assertThat(ComprobanteService.cambia(origen, sol("DOCUMENTAL", "400.00", 4))).isFalse();
        assertThat(ComprobanteService.cambia(origen, sol("DOCUMENTAL", "400", 4))).isFalse();
        assertThat(ComprobanteService.cambia(origen, sol("DOCUMENTAL", "400.01", 4))).isTrue();
        assertThat(ComprobanteService.cambia(origen, sol("DOCUMENTAL", "400", 3))).isTrue();
        assertThat(ComprobanteService.cambia(origen, sol("VERIFICADO", "400", 4))).isTrue();
    }
}
