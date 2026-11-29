package cl.trazaport.inventario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import cl.trazaport.auth.UsuarioAutenticado;
import cl.trazaport.clientes.ClienteRepository;
import cl.trazaport.common.codigo.CodigoService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.documentos.DocumentoRepository;
import cl.trazaport.parametros.ParametroService;
import cl.trazaport.ubicaciones.UbicacionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.jdbc.core.JdbcTemplate;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ConsultaInventarioServiceTest {

    @Mock UnidadRepository unidades;
    @Mock DocumentoRepository documentos;
    @Mock ClienteRepository clientes;
    @Mock UbicacionRepository ubicaciones;
    @Mock ParametroService parametros;
    @Mock JdbcTemplate jdbc;

    private final Clock reloj = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);
    private final UUID clienteA = UUID.randomUUID();
    private final UUID clienteB = UUID.randomUUID();
    private final UsuarioAutenticado cliente = new UsuarioAutenticado(UUID.randomUUID(), "c@demo.cl", "CLIENTE", clienteA);
    private final UsuarioAutenticado staff = new UsuarioAutenticado(UUID.randomUUID(), "o@demo.cl", "OPERADOR", null);
    private ConsultaInventarioService service;
    private UnidadLogistica unidadDeB;

    @BeforeEach
    void preparar() {
        unidadDeB = unidad(clienteB);
        when(unidades.findById(unidadDeB.getId())).thenReturn(Optional.of(unidadDeB));
        when(parametros.valor("alerta_permanencia_dias")).thenReturn(Optional.of("60,75,85"));
        service = new ConsultaInventarioService(unidades, documentos, clientes, ubicaciones, parametros, jdbc, reloj);
    }

    private UnidadLogistica unidad(UUID cliente) {
        UnidadLogistica u = new UnidadLogistica();
        u.setId(UUID.randomUUID());
        u.setCodigoCorto(new CodigoService().generar());
        u.setClienteId(cliente);
        u.setTipo("PALLET");
        u.setDescripcion("Repuestos");
        u.setBultos(1);
        u.setPesoKg(java.math.BigDecimal.TEN);
        u.setFechaRecepcion(java.time.LocalDate.of(2026, 4, 1));
        u.setFechaLimiteDeposito(java.time.LocalDate.of(2026, 6, 30));
        return u;
    }

    @Test
    void unClienteQueBuscaLaUnidadDeOtroRecibe404() {
        assertThatThrownBy(() -> service.obtener(unidadDeB.getId(), cliente))
                .isInstanceOfSatisfying(ReglaNegocioException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(404);
                    assertThat(e.getCodigo()).isEqualTo("RN_NO_ENCONTRADO");
                });
        assertThatThrownBy(() -> service.historial(unidadDeB.getId(), cliente))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void elPersonalSiVeLaUnidadYSeCalculanLosDiasDeDeposito() {
        UnidadDto d = service.obtener(unidadDeB.getId(), staff);
        assertThat(d.diasEnDeposito()).isEqualTo(75);
        assertThat(d.nivelAlerta()).isEqualTo(75);
        assertThat(d.vencida()).isFalse();
    }

    @Test
    void porCodigoEncuentraPorCodigoCortoConGuionesYMinusculas() {
        String c = unidadDeB.getCodigoCorto();
        when(unidades.findByCodigoCorto(c)).thenReturn(Optional.of(unidadDeB));
        String digitado = (c.substring(0, 4) + "-" + c.substring(4)).toLowerCase();
        assertThat(service.resolver(digitado)).isSameAs(unidadDeB);
    }

    @Test
    void porCodigoEncuentraPorSsccYPorCodigoExterno() {
        when(unidades.findBySscc("003456789012345675")).thenReturn(Optional.of(unidadDeB));
        when(unidades.findByCodigoExterno("EXT-77")).thenReturn(Optional.of(unidadDeB));
        assertThat(service.resolver("003456789012345675")).isSameAs(unidadDeB);
        assertThat(service.resolver("EXT-77")).isSameAs(unidadDeB);
    }

    @Test
    void codigoConFormaDeCortoPeroVerificadorMalaEsErrorDeDigitacion() {
        assertThatThrownBy(() -> service.resolver("AAAA-AAAB"))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo("RN_CODIGO_INVALIDO"));
    }

    @Test
    void codigoDesconocidoEs404() {
        assertThatThrownBy(() -> service.resolver("NO-EXISTE-123"))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getStatus().value()).isEqualTo(404));
    }

    @Test
    void unClienteSinClienteIdNoVeNada() {
        var sin = new UsuarioAutenticado(UUID.randomUUID(), "x@demo.cl", "CLIENTE", null);
        var p = service.buscar("", "", "", null, null, null, sin, org.springframework.data.domain.PageRequest.of(0, 10));
        assertThat(p.content()).isEmpty();
        assertThat(p.totalElements()).isZero();
        org.mockito.Mockito.verifyNoInteractions(unidades);
    }

    @Test
    void elFiltroDeClienteDeUnClienteNoSePuedeCambiar() {
        when(unidades.buscar(any(), any(), any(), org.mockito.ArgumentMatchers.anyBoolean(), any(),
                org.mockito.ArgumentMatchers.anyBoolean(), any(), org.mockito.ArgumentMatchers.anyBoolean(), any(), any()))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of()));
        service.buscar("", "", "", null, clienteB, null, cliente, org.springframework.data.domain.PageRequest.of(0, 10));
        org.mockito.Mockito.verify(unidades).buscar(any(), any(), any(), org.mockito.ArgumentMatchers.eq(true), any(),
                org.mockito.ArgumentMatchers.eq(false), org.mockito.ArgumentMatchers.eq(clienteA),
                org.mockito.ArgumentMatchers.eq(true), any(), any());
    }
}
