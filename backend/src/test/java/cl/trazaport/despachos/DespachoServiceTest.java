package cl.trazaport.despachos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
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

import cl.trazaport.auth.UsuarioAutenticado;
import cl.trazaport.clientes.Cliente;
import cl.trazaport.clientes.ClienteRepository;
import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.codigo.CodigoService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.common.evento.EstadoPolicy;
import cl.trazaport.common.evento.EventoService;
import cl.trazaport.common.numerador.NumeradorService;
import cl.trazaport.despachos.DespachoLineas.Linea;
import cl.trazaport.documentos.Documento;
import cl.trazaport.documentos.DocumentoRepository;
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

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DespachoServiceTest {

    @Mock DespachoRepository despachos;
    @Mock DespachoLineas lineas;
    @Mock UnidadRepository unidades;
    @Mock DocumentoRepository documentos;
    @Mock UbicacionRepository ubicaciones;
    @Mock ClienteRepository clientes;
    @Mock NumeradorService numerador;
    @Mock EventoService eventos;
    @Mock AuditoriaService auditoria;

    private final Clock reloj = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);
    private final UUID clienteA = UUID.randomUUID();
    private final UUID clienteB = UUID.randomUUID();
    private final UsuarioAutenticado jefe = new UsuarioAutenticado(UUID.randomUUID(), "j@demo.cl", "JEFE_OPERACIONES", null);
    private final UsuarioAutenticado operador = new UsuarioAutenticado(UUID.randomUUID(), "o@demo.cl", "OPERADOR", null);
    private final UsuarioAutenticado clienteDeA = new UsuarioAutenticado(UUID.randomUUID(), "a@demo.cl", "CLIENTE", clienteA);

    private DespachoService service;
    private Despacho despacho;
    private UnidadLogistica u1;
    private UnidadLogistica u2;
    private Documento docOk;

    private UnidadLogistica unidad(UUID cliente, UUID documentoId, int bultos) {
        UnidadLogistica u = new UnidadLogistica();
        u.setId(UUID.randomUUID());
        u.setCodigoCorto(new CodigoService().generar());
        u.setClienteId(cliente);
        u.setDocumentoId(documentoId);
        u.setBultos(bultos);
        u.setPesoKg(new BigDecimal("100.00"));
        u.setDescripcion("Repuestos");
        u.setEstadoOperativo("ALMACENADA");
        u.setEstadoAduanero("LIBERADA");
        return u;
    }

    @BeforeEach
    void preparar() {
        docOk = Documento.nuevo(Documento.HOUSE, null);
        docOk.setId(UUID.randomUUID());
        docOk.setAutorizacionRegistradaPor(UUID.randomUUID());
        docOk.setAutorizacionConfirmadaPor(UUID.randomUUID());
        when(documentos.findById(docOk.getId())).thenReturn(Optional.of(docOk));

        u1 = unidad(clienteA, docOk.getId(), 10);
        u2 = unidad(clienteA, docOk.getId(), 5);
        despacho = new Despacho();
        despacho.setId(UUID.randomUUID());
        despacho.setNumero(7);
        despacho.setClienteId(clienteA);
        despacho.setEstado(Despacho.SOLICITADO);
        when(despachos.findById(despacho.getId())).thenReturn(Optional.of(despacho));
        when(despachos.saveAndFlush(any(Despacho.class))).thenAnswer(i -> {
            Despacho d = i.getArgument(0);
            d.setId(UUID.randomUUID());
            return d;
        });
        when(clientes.existsById(any())).thenReturn(true);
        when(clientes.findById(any())).thenReturn(Optional.of(Cliente.nuevo()));
        when(numerador.siguiente("despacho")).thenReturn(8L);
        when(unidades.findAllById(any())).thenAnswer(i -> {
            List<UnidadLogistica> r = new ArrayList<>();
            for (UUID id : (Iterable<UUID>) i.getArgument(0)) {
                for (UnidadLogistica u : List.of(u1, u2)) {
                    if (u.getId().equals(id)) r.add(u);
                }
            }
            return r;
        });
        when(lineas.de(despacho.getId())).thenReturn(List.of(new Linea(u1.getId(), 10), new Linea(u2.getId(), 5)));
        EstadoPolicy policy = new EstadoPolicy(auditoria);
        service = new DespachoService(despachos, lineas, unidades, documentos, ubicaciones, clientes, numerador,
                policy, eventos, auditoria, reloj);
    }

    private void esperaCodigo(Runnable r, String codigo) {
        assertThatThrownBy(r::run).isInstanceOfSatisfying(ReglaNegocioException.class,
                e -> assertThat(e.getCodigo()).isEqualTo(codigo));
    }

    // ---- solicitar ----

    @Test
    void solicitarCreaDespachoSolicitadoConNumeroCorrelativo() {
        var s = new DespachoSolicitud(clienteA, List.of(new DespachoSolicitud.Linea(u1.getId(), 3)), "DUS-1");
        DespachoDto d = service.solicitar(s, jefe, "clave-1");
        assertThat(d.estado()).isEqualTo("SOLICITADO");
        assertThat(d.numero()).isEqualTo("DE-000008");
        verify(lineas).guardar(any(), any());
    }

    @Test
    void unClienteNoPuedeIncluirUnidadesAjenas404() {
        UnidadLogistica ajena = unidad(clienteB, UUID.randomUUID(), 4);
        u2 = ajena;
        var s = new DespachoSolicitud(null, List.of(new DespachoSolicitud.Linea(ajena.getId(), 1)), null);
        assertThatThrownBy(() -> service.solicitar(s, clienteDeA, null)).isInstanceOfSatisfying(
                ReglaNegocioException.class, e -> assertThat(e.getStatus().value()).isEqualTo(404));
        verify(despachos, never()).saveAndFlush(any());
        verify(numerador, never()).siguiente(anyString());
    }

    @Test
    void elClienteUsaSiempreSuPropioClienteIgnorandoElDelCuerpo() {
        var s = new DespachoSolicitud(clienteB, List.of(new DespachoSolicitud.Linea(u1.getId(), 1)), null);
        service.solicitar(s, clienteDeA, null);
        ArgumentCaptor<Despacho> c = ArgumentCaptor.forClass(Despacho.class);
        verify(despachos).saveAndFlush(c.capture());
        assertThat(c.getValue().getClienteId()).isEqualTo(clienteA);
    }

    @Test
    void unidadRepetidaSeRechaza() {
        var s = new DespachoSolicitud(clienteA, List.of(new DespachoSolicitud.Linea(u1.getId(), 1),
                new DespachoSolicitud.Linea(u1.getId(), 2)), null);
        esperaCodigo(() -> service.solicitar(s, jefe, null), "RN_DESPACHO_DUPLICADO");
    }

    @Test
    void mismaClaveDeIdempotenciaDevuelveElOriginalSinCrearOtro() {
        when(despachos.findByIdempotencyKey("k")).thenReturn(Optional.of(despacho));
        var s = new DespachoSolicitud(clienteA, List.of(new DespachoSolicitud.Linea(u1.getId(), 1)), null);
        DespachoDto d = service.solicitar(s, jefe, "k");
        assertThat(d.id()).isEqualTo(despacho.getId());
        verify(numerador, never()).siguiente(anyString());
        verify(despachos, never()).saveAndFlush(any());
    }

    // ---- validar ----

    @Test
    void validarConTodoEnOrdenPreparaLasUnidadesYGeneraEventos() {
        DespachoDto d = service.validar(despacho.getId(), jefe);
        assertThat(d.estado()).isEqualTo("VALIDADO");
        assertThat(u1.getEstadoOperativo()).isEqualTo("PREPARADA");
        assertThat(u2.getEstadoOperativo()).isEqualTo("PREPARADA");
        verify(eventos, times(2)).registrar(any());
    }

    @Test
    void validarAcumulaTodosLosMotivosSinDetenerseEnElPrimero() {
        u1.setEstadoAduanero("RETENIDA");              // retenida
        u2.setEstadoAduanero("PENDIENTE_DESTINACION"); // sin autorización
        when(lineas.de(despacho.getId())).thenReturn(List.of(new Linea(u1.getId(), 10), new Linea(u2.getId(), 99)));
        DespachoDto d = service.validar(despacho.getId(), jefe);
        assertThat(d.estado()).isEqualTo("BLOQUEADO");
        assertThat(d.motivosBloqueo()).extracting(m -> m.codigo())
                .containsExactlyInAnyOrder("RN_DESPACHO_RETENIDA", "RN_DESPACHO_SIN_AUTORIZACION", "RN_DESPACHO_CANTIDAD");
        // un bloqueo no cambia el estado de las unidades ni genera eventos
        assertThat(u1.getEstadoOperativo()).isEqualTo("ALMACENADA");
        verify(eventos, never()).registrar(any());
    }

    @Test
    void validarDetectaClienteAjenoEstadoOperativoYZonaRetenida() {
        u1.setClienteId(clienteB);
        u2.setEstadoOperativo("EN_INSPECCION");
        Ubicacion zona = Ubicacion.nueva("SUBASTA", "S", 1, 1, 1, 5);
        zona.setId(UUID.randomUUID());
        u2.setUbicacionId(zona.getId());
        when(ubicaciones.findAllById(any())).thenReturn(List.of(zona));
        DespachoDto d = service.validar(despacho.getId(), jefe);
        assertThat(d.motivosBloqueo()).extracting(m -> m.codigo())
                .contains("RN_DESPACHO_CLIENTE", "RN_DESPACHO_ESTADO", "RN_DESPACHO_RETENIDA");
    }

    @Test
    void autorizacionRegistradaYConfirmadaPorElMismoUsuarioBloquea() {
        UUID mismo = UUID.randomUUID();
        docOk.setAutorizacionRegistradaPor(mismo);
        docOk.setAutorizacionConfirmadaPor(mismo);
        DespachoDto d = service.validar(despacho.getId(), jefe);
        assertThat(d.estado()).isEqualTo("BLOQUEADO");
        assertThat(d.motivosBloqueo()).extracting(m -> m.codigo()).contains("RN_DESPACHO_SIN_AUTORIZACION");
    }

    @Test
    void unDespachoBloqueadoSePuedeRevalidarTrasCorregirLaCausa() {
        u2.setEstadoAduanero("PENDIENTE_DESTINACION");
        assertThat(service.validar(despacho.getId(), jefe).estado()).isEqualTo("BLOQUEADO");
        u2.setEstadoAduanero("LIBERADA"); // se autorizó el documento
        assertThat(service.validar(despacho.getId(), jefe).estado()).isEqualTo("VALIDADO");
    }

    @Test
    void soloSeValidaUnDespachoSolicitadoOBloqueado() {
        despacho.setEstado(Despacho.EJECUTADO);
        esperaCodigo(() -> service.validar(despacho.getId(), jefe), "RN_DESPACHO_ESTADO");
    }

    // ---- ejecutar ----

    private EjecucionSolicitud ejecucion(String... codigos) {
        return new EjecucionSolicitud("AB1234", "Pedro", null, List.of(codigos));
    }

    private String cod(UnidadLogistica u) {
        return CodigoService.formatear(u.getCodigoCorto());
    }

    @Test
    void ejecutarExigeDespachoValidado() {
        esperaCodigo(() -> service.ejecutar(despacho.getId(), ejecucion(cod(u1), cod(u2)), operador), "RN_DESPACHO_ESTADO");
    }

    @Test
    void unCodigoDeMasOMenosRechazaLaEjecucion() {
        despacho.setEstado(Despacho.VALIDADO);
        u1.setEstadoOperativo("PREPARADA");
        u2.setEstadoOperativo("PREPARADA");
        esperaCodigo(() -> service.ejecutar(despacho.getId(), ejecucion(cod(u1)), operador), "RN_EJECUCION_CODIGOS");
        esperaCodigo(() -> service.ejecutar(despacho.getId(), ejecucion(cod(u1), cod(u2), "ZZZZ-ZZZZ"), operador),
                "RN_EJECUCION_CODIGOS");
        esperaCodigo(() -> service.ejecutar(despacho.getId(), ejecucion(cod(u1), cod(u1)), operador), "RN_EJECUCION_CODIGOS");
        assertThat(u1.getEstadoOperativo()).isEqualTo("PREPARADA");
        verify(eventos, never()).registrar(any());
    }

    @Test
    void retiroTotalDejaLaUnidadDespachadaYParcialDejaSaldo() {
        despacho.setEstado(Despacho.VALIDADO);
        u1.setEstadoOperativo("PREPARADA");
        u2.setEstadoOperativo("PREPARADA");
        when(lineas.de(despacho.getId())).thenReturn(List.of(new Linea(u1.getId(), 10), new Linea(u2.getId(), 2)));

        DespachoDto d = service.ejecutar(despacho.getId(), ejecucion(cod(u1).toLowerCase(), cod(u2)), operador);

        assertThat(d.estado()).isEqualTo("EJECUTADO");
        assertThat(u1.getEstadoOperativo()).isEqualTo("DESPACHADA");   // total: 10 de 10
        assertThat(u2.getEstadoOperativo()).isEqualTo("ALMACENADA");   // parcial: 2 de 5
        assertThat(u2.getBultos()).isEqualTo(3);
        assertThat(u2.getPesoKg()).isEqualByComparingTo("60.00");      // 100 kg - 2/5
        assertThat(despacho.getPatenteCamion()).isEqualTo("AB1234");
        ArgumentCaptor<EventoService.NuevoEvento> ev = ArgumentCaptor.forClass(EventoService.NuevoEvento.class);
        verify(eventos, times(2)).registrar(ev.capture());
        assertThat(ev.getAllValues()).allMatch(e -> e.tipo().equals("DESPACHO"));
    }

    // ---- cancelar ----

    @Test
    void cancelarUnDespachoValidadoDevuelveLasUnidadesAAlmacenada() {
        despacho.setEstado(Despacho.VALIDADO);
        u1.setEstadoOperativo("PREPARADA");
        u2.setEstadoOperativo("PREPARADA");
        DespachoDto d = service.cancelar(despacho.getId(), jefe);
        assertThat(d.estado()).isEqualTo("CANCELADO");
        assertThat(u1.getEstadoOperativo()).isEqualTo("ALMACENADA");
        assertThat(u2.getEstadoOperativo()).isEqualTo("ALMACENADA");
    }

    @Test
    void noSeCancelaUnDespachoEjecutadoOYaCancelado() {
        despacho.setEstado(Despacho.EJECUTADO);
        esperaCodigo(() -> service.cancelar(despacho.getId(), jefe), "RN_DESPACHO_ESTADO");
        despacho.setEstado(Despacho.CANCELADO);
        esperaCodigo(() -> service.cancelar(despacho.getId(), jefe), "RN_DESPACHO_ESTADO");
    }

    // ---- acceso de clientes ----

    @Test
    void unClienteNoVeElDespachoDeOtro() {
        despacho.setClienteId(clienteB);
        assertThatThrownBy(() -> service.obtener(despacho.getId(), clienteDeA)).isInstanceOfSatisfying(
                ReglaNegocioException.class, e -> assertThat(e.getStatus().value()).isEqualTo(404));
    }

    @Test
    void losMotivosSeGuardanYSeLeenSinPerderDatos() {
        var m = List.of(new DespachoDto.Motivo("RN_DESPACHO_RETENIDA", "ABCD-2345", "Retenida por la autoridad."));
        assertThat(DespachoService.decodificar(DespachoService.codificar(m))).isEqualTo(m);
    }
}
