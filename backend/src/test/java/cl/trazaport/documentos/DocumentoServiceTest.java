package cl.trazaport.documentos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import cl.trazaport.auth.UsuarioAutenticado;
import cl.trazaport.clientes.Cliente;
import cl.trazaport.clientes.ClienteRepository;
import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.contenedores.ContenedorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DocumentoServiceTest {

    @Mock DocumentoRepository repo;
    @Mock ClienteRepository clientes;
    @Mock ContenedorRepository contenedores;
    @Mock AuditoriaService auditoria;
    @Mock ApplicationEventPublisher eventos;

    // 2026-06-15 12:00 UTC
    private final Clock reloj = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);
    private final Map<UUID, Documento> bd = new HashMap<>();
    private final UUID clienteId = UUID.randomUUID();
    private final UsuarioAutenticado staff = new UsuarioAutenticado(UUID.randomUUID(), "doc@demo.cl", "ENCARGADO_DOCUMENTAL", null);
    private DocumentoService service;

    @BeforeEach
    void preparar() {
        Cliente cliente = Cliente.nuevo();
        cliente.setId(clienteId);
        cliente.setRazonSocial("Importadora Sur");
        cliente.setActivo(true);
        when(clientes.findById(clienteId)).thenReturn(Optional.of(cliente));
        when(clientes.findAllById(anyIterable())).thenReturn(List.of(cliente));

        when(repo.save(any(Documento.class))).thenAnswer(inv -> {
            Documento d = inv.getArgument(0);
            if (d.getId() == null) {
                d.setId(UUID.randomUUID());
            }
            bd.put(d.getId(), d);
            return d;
        });
        when(repo.findById(any(UUID.class))).thenAnswer(inv -> Optional.ofNullable(bd.get(inv.<UUID>getArgument(0))));
        when(repo.findByDocumentoPadreIdOrderByNumero(any(UUID.class))).thenAnswer(inv -> {
            UUID padre = inv.getArgument(0);
            return bd.values().stream().filter(d -> padre.equals(d.getDocumentoPadreId())).toList();
        });
        when(repo.existsByDocumentoPadreId(any(UUID.class))).thenAnswer(inv -> {
            UUID padre = inv.getArgument(0);
            return bd.values().stream().anyMatch(d -> padre.equals(d.getDocumentoPadreId()));
        });
        when(repo.existsByNumero(any(String.class))).thenAnswer(inv ->
                bd.values().stream().anyMatch(d -> d.getNumero().equals(inv.getArgument(0))));
        when(contenedores.findByDocumentoIdIn(anyCollection())).thenReturn(List.of());

        service = new DocumentoService(repo, clientes, contenedores, auditoria, eventos, reloj);
    }

    private static String codigoDe(Throwable t) {
        return ((ReglaNegocioException) t).getCodigo();
    }

    private DocumentoSolicitud solicitud(String numero, String tipo, UUID padre, int bultos, String kilos) {
        return new DocumentoSolicitud(numero, tipo, padre, clienteId, null, null, "MAERSK", "NAVE 12", "IMPORTACION",
                bultos, new BigDecimal(kilos), null, null, null);
    }

    private static HouseSolicitud house(String numero, int bultos, String kilos, UUID cliente) {
        return new HouseSolicitud(numero, cliente, bultos, new BigDecimal(kilos), null, null);
    }

    // ---------- T-030: jerarquía y validaciones ----------

    @Test
    void houseSinPadreSeRechaza() {
        assertThatThrownBy(() -> service.crear(solicitud("HBL-1", "HOUSE", null, 10, "100")))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_DOCUMENTO_HOUSE_SIN_PADRE"));
        verify(repo, never()).save(any());
    }

    @Test
    void masterConPadreSeRechaza() {
        assertThatThrownBy(() -> service.crear(solicitud("MBL-1", "MASTER", UUID.randomUUID(), 10, "100")))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_DOCUMENTO_MASTER_CON_PADRE"));
    }

    @Test
    void numeroDeBlRepetidoDa409() {
        service.crear(solicitud("mbl-001", "MASTER", null, 10, "100"));
        assertThatThrownBy(() -> service.crear(solicitud("MBL-001", "MASTER", null, 5, "50")))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("DOCUMENTO_NUMERO_DUPLICADO"));
    }

    @Test
    void numeroConEspaciosOSimbolosSeRechaza() {
        assertThatThrownBy(() -> service.crear(solicitud("MBL 001", "MASTER", null, 10, "100")))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_DOCUMENTO_NUMERO_INVALIDO"));
    }

    @Test
    void houseNoPuedeSumarMasQueElMaster() {
        DocumentoDto master = service.crear(solicitud("MBL-2", "MASTER", null, 100, "1000"));
        service.crear(solicitud("HBL-A", "HOUSE", master.id(), 60, "600"));
        assertThatThrownBy(() -> service.crear(solicitud("HBL-B", "HOUSE", master.id(), 50, "100")))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_DOCUMENTO_EXCEDE_MASTER"));
    }

    @Test
    void houseNoPuedeSumarMasKilosQueElMaster() {
        DocumentoDto master = service.crear(solicitud("MBL-3", "MASTER", null, 100, "1000"));
        assertThatThrownBy(() -> service.crear(solicitud("HBL-A", "HOUSE", master.id(), 10, "1000.01")))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_DOCUMENTO_EXCEDE_MASTER"));
    }

    @Test
    void padreDeUnHouseDebeSerMaster() {
        DocumentoDto master = service.crear(solicitud("MBL-4", "MASTER", null, 100, "1000"));
        DocumentoDto h = service.crear(solicitud("HBL-A", "HOUSE", master.id(), 10, "100"));
        assertThatThrownBy(() -> service.crear(solicitud("HBL-B", "HOUSE", h.id(), 1, "1")))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_DOCUMENTO_PADRE_INVALIDO"));
    }

    @Test
    void clienteInactivoSeRechaza() {
        Cliente inactivo = Cliente.nuevo();
        UUID id = UUID.randomUUID();
        inactivo.setId(id);
        inactivo.setActivo(false);
        when(clientes.findById(id)).thenReturn(Optional.of(inactivo));
        var s = new DocumentoSolicitud("MBL-5", "MASTER", null, id, null, null, null, null, "IMPORTACION", 1,
                new BigDecimal("1"), null, null, null);
        assertThatThrownBy(() -> service.crear(s))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_DOCUMENTO_CLIENTE_INVALIDO"));
    }

    // ---------- alta consolidada: MASTER con tres HOUSE ----------

    @Test
    void creaUnMasterConTresHouse() {
        var c = new ConsolidadoSolicitud(solicitud("MBL-10", "MASTER", null, 100, "1000"),
                List.of(house("HBL-10A", 40, "400", clienteId), house("HBL-10B", 30, "300", clienteId),
                        house("HBL-10C", 30, "300", clienteId)));

        DocumentoDetalle detalle = service.crearConsolidado(c, staff);

        assertThat(detalle.documento().tipo()).isEqualTo("MASTER");
        assertThat(detalle.hijos()).hasSize(3).allSatisfy(h -> {
            assertThat(h.tipo()).isEqualTo("HOUSE");
            assertThat(h.documentoPadreId()).isEqualTo(detalle.documento().id());
            assertThat(h.naviera()).isEqualTo("MAERSK"); // heredado del MASTER
        });
        assertThat(detalle.bultosEnHijos()).isEqualTo(100);
        assertThat(detalle.pesoEnHijosKg()).isEqualByComparingTo("1000");
    }

    @Test
    void consolidadoQueExcedeNoCreaNada() {
        var c = new ConsolidadoSolicitud(solicitud("MBL-11", "MASTER", null, 50, "500"),
                List.of(house("HBL-11A", 30, "300", clienteId), house("HBL-11B", 30, "100", clienteId)));

        assertThatThrownBy(() -> service.crearConsolidado(c, staff))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_DOCUMENTO_EXCEDE_MASTER"));
        verify(repo, never()).save(any());
        assertThat(bd).isEmpty();
    }

    @Test
    void consolidadoConNumerosRepetidosNoCreaNada() {
        var c = new ConsolidadoSolicitud(solicitud("MBL-12", "MASTER", null, 100, "1000"),
                List.of(house("HBL-X", 10, "100", clienteId), house("hbl-x", 10, "100", clienteId)));

        assertThatThrownBy(() -> service.crearConsolidado(c, staff))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("DOCUMENTO_NUMERO_DUPLICADO"));
        assertThat(bd).isEmpty();
    }

    // ---------- T-032: doble control (RN-12) ----------

    private UUID houseListo() {
        DocumentoDto master = service.crear(solicitud("MBL-20", "MASTER", null, 100, "1000"));
        return service.crear(solicitud("HBL-20", "HOUSE", master.id(), 10, "100")).id();
    }

    private static AutorizacionSolicitud aut() {
        return new AutorizacionSolicitud("DUS-123456", LocalDate.of(2026, 6, 15));
    }

    @Test
    void registrarYConfirmarConElMismoUsuarioSeRechaza() {
        UUID id = houseListo();
        UUID mismo = UUID.randomUUID();
        service.registrarAutorizacion(id, aut(), mismo);

        assertThatThrownBy(() -> service.confirmarAutorizacion(id, mismo))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_AUTORIZACION_MISMO_USUARIO"));
        assertThat(bd.get(id).getEstadoAduanero()).isEqualTo(Documento.PENDIENTE);
        verify(eventos, never()).publishEvent(any(Object.class));
    }

    @Test
    void confirmarSinRegistroSeRechaza() {
        UUID id = houseListo();
        assertThatThrownBy(() -> service.confirmarAutorizacion(id, UUID.randomUUID()))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_AUTORIZACION_SIN_REGISTRO"));
    }

    @Test
    void conDosUsuariosDistintosElDocumentoQuedaLiberadoYSePublicaElEvento() {
        UUID id = houseListo();
        service.registrarAutorizacion(id, aut(), UUID.randomUUID());
        assertThat(bd.get(id).getEstadoAduanero()).isEqualTo(Documento.PENDIENTE);

        DocumentoDto dto = service.confirmarAutorizacion(id, UUID.randomUUID());

        assertThat(dto.estadoAduanero()).isEqualTo("LIBERADO");
        assertThat(dto.autorizacionConfirmadaPor()).isNotEqualTo(dto.autorizacionRegistradaPor());
        verify(eventos).publishEvent(new DocumentoLiberado(id));
        verify(auditoria, atLeastOnce()).registrar(any(String.class), any(String.class), any(String.class), any(), any());
    }

    @Test
    void volverARegistrarMientrasEstaPendienteReemplazaYAnulaLaConfirmacion() {
        UUID id = houseListo();
        UUID primero = UUID.randomUUID();
        UUID segundo = UUID.randomUUID();
        service.registrarAutorizacion(id, aut(), primero);
        service.registrarAutorizacion(id, new AutorizacionSolicitud("DUS-999", LocalDate.of(2026, 6, 14)), segundo);

        assertThat(bd.get(id).getAutorizacionRef()).isEqualTo("DUS-999");
        assertThat(bd.get(id).getAutorizacionRegistradaPor()).isEqualTo(segundo);
        assertThat(bd.get(id).getAutorizacionConfirmadaPor()).isNull();
    }

    @Test
    void unDocumentoLiberadoNoSeAutorizaNiSeEdita() {
        UUID id = houseListo();
        service.registrarAutorizacion(id, aut(), UUID.randomUUID());
        service.confirmarAutorizacion(id, UUID.randomUUID());

        assertThatThrownBy(() -> service.registrarAutorizacion(id, aut(), UUID.randomUUID()))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_AUTORIZACION_ESTADO"));
        Documento d = bd.get(id);
        var s = new DocumentoSolicitud(d.getNumero(), "HOUSE", d.getDocumentoPadreId(), clienteId, null, null, null,
                null, "IMPORTACION", 10, new BigDecimal("100"), null, null, null);
        assertThatThrownBy(() -> service.actualizar(id, s))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_DOCUMENTO_BLOQUEADO"));
    }

    @Test
    void fechaFuturaSeRechaza() {
        UUID id = houseListo();
        assertThatThrownBy(() -> service.registrarAutorizacion(id,
                new AutorizacionSolicitud("DUS-1", LocalDate.of(2026, 6, 17)), UUID.randomUUID()))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_AUTORIZACION_FECHA_FUTURA"));
    }

    @Test
    void unMasterConsolidadoNoSeAutoriza() {
        DocumentoDto master = service.crear(solicitud("MBL-21", "MASTER", null, 100, "1000"));
        service.crear(solicitud("HBL-21", "HOUSE", master.id(), 10, "100"));
        assertThatThrownBy(() -> service.registrarAutorizacion(master.id(), aut(), UUID.randomUUID()))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_AUTORIZACION_DOC_NO_RETIRABLE"));
    }

    @Test
    void unBlUnicoSinHouseSiSeAutoriza() {
        DocumentoDto fcl = service.crear(solicitud("MBL-22", "MASTER", null, 100, "1000"));
        service.registrarAutorizacion(fcl.id(), aut(), UUID.randomUUID());
        assertThat(service.confirmarAutorizacion(fcl.id(), UUID.randomUUID()).estadoAduanero()).isEqualTo("LIBERADO");
    }

    // ---------- RN-16 ----------

    @Test
    void unClienteNoVeDocumentosDeOtroCliente() {
        UUID id = houseListo();
        var ajeno = new UsuarioAutenticado(UUID.randomUUID(), "c@x.cl", "CLIENTE", UUID.randomUUID());
        assertThatThrownBy(() -> service.obtener(id, ajeno))
                .satisfies(t -> {
                    assertThat(codigoDe(t)).isEqualTo("DOCUMENTO_NO_ENCONTRADO");
                    assertThat(((ReglaNegocioException) t).getStatus().value()).isEqualTo(404);
                });
    }

    @Test
    void unClienteVeSusPropiosDocumentosSinContenedores() {
        UUID id = houseListo();
        var propio = new UsuarioAutenticado(UUID.randomUUID(), "c@x.cl", "CLIENTE", clienteId);
        DocumentoDetalle d = service.obtener(id, propio);
        assertThat(d.documento().id()).isEqualTo(id);
        assertThat(d.contenedores()).isEmpty();
    }
}
