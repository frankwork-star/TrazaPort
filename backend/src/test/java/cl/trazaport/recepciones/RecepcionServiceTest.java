package cl.trazaport.recepciones;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.codigo.CodigoService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.common.evento.EstadoPolicy;
import cl.trazaport.common.evento.EventoService;
import cl.trazaport.common.numerador.NumeradorService;
import cl.trazaport.contenedores.Contenedor;
import cl.trazaport.contenedores.ContenedorRepository;
import cl.trazaport.documentos.Documento;
import cl.trazaport.documentos.DocumentoRepository;
import cl.trazaport.incidencias.Incidencia;
import cl.trazaport.incidencias.IncidenciaRepository;
import cl.trazaport.inventario.InventarioService;
import cl.trazaport.inventario.UnidadLogistica;
import cl.trazaport.inventario.UnidadRepository;
import cl.trazaport.parametros.ParametroService;
import cl.trazaport.recepciones.RecepcionSolicitud.UnidadSolicitud;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RecepcionServiceTest {

    @Mock RecepcionRepository recepciones;
    @Mock ComprobanteRepository comprobantes;
    @Mock DocumentoRepository documentos;
    @Mock ContenedorRepository contenedores;
    @Mock UnidadRepository unidades;
    @Mock IncidenciaRepository incidencias;
    @Mock InventarioService inventario;
    @Mock NumeradorService numerador;
    @Mock ParametroService parametros;
    @Mock EstadoPolicy policy;
    @Mock EventoService eventos;
    @Mock AuditoriaService auditoria;

    private final Clock reloj = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);
    private final UUID usuario = UUID.randomUUID();
    private Documento doc;
    private RecepcionService service;

    @BeforeEach
    void preparar() {
        doc = Documento.nuevo(Documento.HOUSE, UUID.randomUUID());
        doc.setId(UUID.randomUUID());
        doc.setNumero("HBL-001");
        doc.setClienteId(UUID.randomUUID());
        doc.setBultosDeclarados(10);
        doc.setPesoDeclaradoKg(new BigDecimal("1000.00"));
        when(documentos.findById(doc.getId())).thenReturn(Optional.of(doc));
        when(parametros.obtenerEntero("plazo_deposito_dias", 90)).thenReturn(90);
        when(parametros.valor("prefijo_comprobante")).thenReturn(Optional.of("CR"));
        when(numerador.siguiente("comprobante_recepcion")).thenReturn(123L);
        when(recepciones.saveAndFlush(any(Recepcion.class))).thenAnswer(i -> {
            Recepcion r = i.getArgument(0);
            r.setId(UUID.randomUUID());
            return r;
        });
        when(comprobantes.save(any(ComprobanteRecepcion.class))).thenAnswer(i -> {
            ComprobanteRecepcion c = i.getArgument(0);
            c.setId(UUID.randomUUID());
            return c;
        });
        when(inventario.crear(any(), any(), anyString(), anyString(), any())).thenAnswer(i -> {
            UnidadLogistica u = i.getArgument(0);
            u.setId(UUID.randomUUID());
            u.setCodigoCorto("ABCD2345");
            return u;
        });
        when(comprobantes.findByRecepcionIdOrderByVersionDesc(any())).thenReturn(List.of());
        when(unidades.findByRecepcionIdOrderByCodigoCorto(any())).thenReturn(List.of());
        when(incidencias.findByRecepcionIdOrderByCreadoEn(any())).thenReturn(List.of());
        service = new RecepcionService(recepciones, comprobantes, documentos, contenedores, unidades, incidencias,
                inventario, numerador, parametros, policy, eventos, auditoria, reloj);
    }

    private static UnidadSolicitud unidad(int bultos, String peso, String fisico) {
        return new UnidadSolicitud("Cajas de repuestos", "PALLET", bultos, new BigDecimal(peso), null, fisico, null);
    }

    private RecepcionSolicitud solicitud(int bultos, String peso, String tipoPeso, String obs,
            List<UnidadSolicitud> us) {
        return new RecepcionSolicitud(doc.getId(), null, "ab-1234", "Juan Pérez", null, null, new BigDecimal(peso),
                tipoPeso, bultos, obs, null, us);
    }

    private List<UnidadLogistica> unidadesCreadas() {
        ArgumentCaptor<UnidadLogistica> c = ArgumentCaptor.forClass(UnidadLogistica.class);
        verify(inventario, org.mockito.Mockito.atLeast(0)).crear(c.capture(), any(), anyString(), anyString(), any());
        return new ArrayList<>(c.getAllValues());
    }

    @Test
    void recepcionConformeCreaComprobanteYUnidadesConElEstadoDelDocumento() {
        var s = solicitud(10, "1000.00", "DOCUMENTAL", null, List.of(unidad(10, "1000.00", null)));
        RecepcionDetalle d = service.confirmar(s, usuario, null);
        assertThat(d.estado()).isEqualTo("CONFORME");
        assertThat(d.origen()).isEqualTo("EN_LINEA");
        var u = unidadesCreadas();
        assertThat(u).hasSize(1);
        assertThat(u.get(0).getEstadoAduanero()).isEqualTo(UnidadLogistica.PENDIENTE);
        assertThat(u.get(0).getEstadoOperativo()).isEqualTo("ALMACENADA");
        assertThat(u.get(0).getDocumentoId()).isEqualTo(doc.getId());
        assertThat(u.get(0).getFechaLimiteDeposito()).isEqualTo(u.get(0).getFechaRecepcion().plusDays(90));
        verify(incidencias, never()).save(any());
    }

    @Test
    void siElDocumentoYaEstaLiberadoLasUnidadesNacenLiberadas() {
        doc.setEstadoAduanero(Documento.LIBERADO);
        service.confirmar(solicitud(10, "1000.00", "DOCUMENTAL", null, List.of(unidad(10, "1000.00", null))), usuario, null);
        assertThat(unidadesCreadas().get(0).getEstadoAduanero()).isEqualTo(UnidadLogistica.LIBERADA);
    }

    @Test
    void sobreElDeclaradoElExcesoSeSeparaComoSobranteSinDocumento() {
        var s = solicitud(13, "1300.00", "VERIFICADO", "Llegaron 3 bultos de más",
                List.of(unidad(8, "800.00", null), unidad(5, "500.00", null)));
        service.confirmar(s, usuario, null);
        var u = unidadesCreadas();
        // 8 completos + 2 de los 5 al documento (10) y 3 de sobrante.
        assertThat(u).hasSize(3);
        assertThat(u.get(1).getBultos()).isEqualTo(2);
        assertThat(u.get(1).getPesoKg()).isEqualByComparingTo("200.00");
        assertThat(u.get(1).getDocumentoId()).isEqualTo(doc.getId());
        assertThat(u.get(2).getBultos()).isEqualTo(3);
        assertThat(u.get(2).getPesoKg()).isEqualByComparingTo("300.00");
        assertThat(u.get(2).getEstadoAduanero()).isEqualTo(UnidadLogistica.SOBRANTE);
        assertThat(u.get(2).getDocumentoId()).isNull();
        ArgumentCaptor<Incidencia> inc = ArgumentCaptor.forClass(Incidencia.class);
        verify(incidencias).save(inc.capture());
        assertThat(inc.getValue().getTipo()).isEqualTo("SOBRANTE");
        assertThat(inc.getValue().getBultosDiferencia()).isEqualTo(3);
    }

    @Test
    void faltanteGeneraIncidenciaConDiferenciaNegativa() {
        var s = solicitud(8, "800.00", "DOCUMENTAL", "Faltan 2 pallets", List.of(unidad(8, "800.00", null)));
        RecepcionDetalle d = service.confirmar(s, usuario, null);
        assertThat(d.estado()).isEqualTo("CON_OBSERVACIONES");
        ArgumentCaptor<Incidencia> inc = ArgumentCaptor.forClass(Incidencia.class);
        verify(incidencias).save(inc.capture());
        assertThat(inc.getValue().getTipo()).isEqualTo("FALTANTE");
        assertThat(inc.getValue().getBultosDiferencia()).isEqualTo(-2);
        assertThat(inc.getValue().getKilosDiferencia()).isEqualByComparingTo("-200.00");
    }

    @Test
    void recepcionAcumuladaDescuentaLoYaRecibido() {
        when(unidades.bultosRecibidos(doc.getId())).thenReturn(6L);
        when(unidades.pesoRecibido(doc.getId())).thenReturn(new BigDecimal("600.00"));
        var s = solicitud(4, "400.00", "DOCUMENTAL", null, List.of(unidad(4, "400.00", null)));
        RecepcionDetalle d = service.confirmar(s, usuario, null);
        assertThat(d.estado()).isEqualTo("CONFORME");
        verify(incidencias, never()).save(any());
    }

    @Test
    void danoExigePesoVerificadoYObservaciones() {
        var danado = List.of(unidad(10, "1000.00", "DANADO"));
        assertThatThrownBy(() -> service.confirmar(solicitud(10, "1000.00", "DOCUMENTAL", "golpe", danado), usuario, null))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo("RN_RECEPCION_PESO_VERIFICADO"));
        assertThatThrownBy(() -> service.confirmar(solicitud(10, "1000.00", "VERIFICADO", " ", danado), usuario, null))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo("RN_RECEPCION_OBSERVACION"));
    }

    @Test
    void diferenciaDePesoExigePesoVerificado() {
        var s = solicitud(10, "1100.00", "DOCUMENTAL", "pesa más", List.of(unidad(10, "1100.00", null)));
        assertThatThrownBy(() -> service.confirmar(s, usuario, null))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo("RN_RECEPCION_PESO_VERIFICADO"));
    }

    @Test
    void danoConPesoVerificadoYObservacionCreaIncidenciaDano() {
        var s = solicitud(10, "1000.00", "VERIFICADO", "Caja aplastada", List.of(unidad(10, "1000.00", "DANADO")));
        service.confirmar(s, usuario, null);
        ArgumentCaptor<Incidencia> inc = ArgumentCaptor.forClass(Incidencia.class);
        verify(incidencias).save(inc.capture());
        assertThat(inc.getValue().getTipo()).isEqualTo("DANO");
        assertThat(inc.getValue().getUnidadId()).isNotNull();
    }

    @Test
    void lasUnidadesDebenSumarLosTotalesDeLaRecepcion() {
        assertThatThrownBy(() -> service.confirmar(
                solicitud(10, "1000.00", "DOCUMENTAL", null, List.of(unidad(9, "1000.00", null))), usuario, null))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo("RN_RECEPCION_UNIDADES_BULTOS"));
        assertThatThrownBy(() -> service.confirmar(
                solicitud(10, "1000.00", "DOCUMENTAL", null, List.of(unidad(10, "990.00", null))), usuario, null))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo("RN_RECEPCION_UNIDADES_PESO"));
        verify(numerador, never()).siguiente(anyString());
    }

    @Test
    void fechaFuturaSeRechazaYPasadaSeMarcaDiferida() {
        var us = List.of(unidad(10, "1000.00", null));
        var futura = new RecepcionSolicitud(doc.getId(), null, "AB1234", "Juan", null, null, new BigDecimal("1000.00"),
                "DOCUMENTAL", 10, null, Instant.parse("2026-06-15T13:00:00Z"), us);
        assertThatThrownBy(() -> service.confirmar(futura, usuario, null))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo("RN_RECEPCION_FECHA_FUTURA"));
        var pasada = new RecepcionSolicitud(doc.getId(), null, "AB1234", "Juan", null, null, new BigDecimal("1000.00"),
                "DOCUMENTAL", 10, null, Instant.parse("2026-06-15T10:00:00Z"), us);
        assertThat(service.confirmar(pasada, usuario, null).origen()).isEqualTo("DIFERIDO");
    }

    @Test
    void masterConHouseNoSeRecibeDirectamente() {
        when(documentos.existsByDocumentoPadreId(doc.getId())).thenReturn(true);
        Documento master = Documento.nuevo(Documento.MASTER, null);
        master.setId(doc.getId());
        when(documentos.findById(doc.getId())).thenReturn(Optional.of(master));
        assertThatThrownBy(() -> service.confirmar(
                solicitud(10, "1000.00", "DOCUMENTAL", null, List.of(unidad(10, "1000.00", null))), usuario, null))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo("RN_RECEPCION_DOCUMENTO_MASTER"));
    }

    @Test
    void elContenedorPasaDeEsperadoARecibido() {
        Contenedor c = Contenedor.nuevo();
        c.setId(UUID.randomUUID());
        c.setDocumentoId(doc.getDocumentoPadreId());
        c.setEstado(Contenedor.ESPERADO);
        when(contenedores.findById(c.getId())).thenReturn(Optional.of(c));
        var s = new RecepcionSolicitud(doc.getId(), c.getId(), "AB1234", "Juan", null, null, new BigDecimal("1000.00"),
                "DOCUMENTAL", 10, null, null, List.of(unidad(10, "1000.00", null)));
        service.confirmar(s, usuario, null);
        assertThat(c.getEstado()).isEqualTo("RECIBIDO");
    }

    @Test
    void mismaClaveDeIdempotenciaDevuelveLaRecepcionOriginalSinCrearOtra() {
        Recepcion previa = new Recepcion();
        previa.setId(UUID.randomUUID());
        previa.setDocumentoId(doc.getId());
        when(recepciones.findByIdempotencyKey("k-1")).thenReturn(Optional.of(previa));
        var s = solicitud(10, "1000.00", "DOCUMENTAL", null, List.of(unidad(10, "1000.00", null)));
        RecepcionDetalle d = service.confirmar(s, usuario, "k-1");
        assertThat(d.id()).isEqualTo(previa.getId());
        verify(numerador, never()).siguiente(anyString());
        verify(recepciones, never()).saveAndFlush(any());
    }

    @Test
    void repartirParteLaUnidadQueCruzaElLimite() {
        var partes = RecepcionService.repartir(List.of(unidad(3, "100.00", null)), 1);
        assertThat(partes).hasSize(2);
        assertThat(partes.get(0).bultos()).isEqualTo(1);
        assertThat(partes.get(0).pesoKg()).isEqualByComparingTo("33.33");
        assertThat(partes.get(1).sobrante()).isTrue();
        assertThat(partes.get(1).pesoKg()).isEqualByComparingTo("66.67");
        assertThat(partes.get(0).pesoKg().add(partes.get(1).pesoKg())).isEqualByComparingTo("100.00");
    }

    @Test
    void formatoDelComprobanteUsaPrefijoYSeisDigitos() {
        assertThat(service.formatearNumero(123)).isEqualTo("CR-000123");
        assertThat(CodigoService.formatear("ABCD2345")).isEqualTo("ABCD-2345");
    }
}
