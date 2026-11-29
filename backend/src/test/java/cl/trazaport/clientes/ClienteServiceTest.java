package cl.trazaport.clientes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ClienteServiceTest {

    @Mock ClienteRepository repo;
    @Mock AuditoriaService auditoria;
    private ClienteService service;

    @BeforeEach
    void preparar() {
        when(repo.save(any(Cliente.class))).thenAnswer(inv -> {
            Cliente c = inv.getArgument(0);
            if (c.getId() == null) {
                c.setId(UUID.randomUUID());
            }
            return c;
        });
        service = new ClienteService(repo, auditoria);
    }

    private static ClienteSolicitud solicitud(String rut, String tipo) {
        return new ClienteSolicitud(rut, "  Importadora Sur SpA ", tipo, " Contacto@Sur.cl ");
    }

    private static String codigoDe(Throwable t) {
        return ((ReglaNegocioException) t).getCodigo();
    }

    @Test
    void guardaElRutNormalizadoYAudita() {
        ClienteDto dto = service.crear(solicitud("12.345.678-5", "importador"));

        assertThat(dto.rut()).isEqualTo("12345678-5");
        assertThat(dto.tipo()).isEqualTo("IMPORTADOR");
        assertThat(dto.razonSocial()).isEqualTo("Importadora Sur SpA");
        assertThat(dto.emailContacto()).isEqualTo("contacto@sur.cl");
        verify(auditoria).registrar(anyString(), anyString(), anyString(), any(), any());
    }

    @Test
    void rutInvalidoDa422SinGuardar() {
        assertThatThrownBy(() -> service.crear(solicitud("12.345.678-9", "IMPORTADOR")))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_RUT_INVALIDO"));
        verify(repo, never()).save(any());
    }

    @Test
    void rutDuplicadoDa409() {
        when(repo.existsByRut("12345678-5")).thenReturn(true);
        assertThatThrownBy(() -> service.crear(solicitud("12345678-5", "IMPORTADOR")))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("CLIENTE_RUT_DUPLICADO"));
        verify(repo, never()).save(any());
    }

    @Test
    void tipoInvalidoSeRechaza() {
        assertThatThrownBy(() -> service.crear(solicitud("12345678-5", "PROVEEDOR")))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_CLIENTE_TIPO_INVALIDO"));
    }

    @Test
    void actualizarNoChocaConElPropioRut() {
        Cliente existente = Cliente.nuevo();
        UUID id = UUID.randomUUID();
        existente.setId(id);
        existente.setRut("12345678-5");
        existente.setRazonSocial("Antes");
        existente.setTipo("IMPORTADOR");
        when(repo.findById(id)).thenReturn(java.util.Optional.of(existente));
        when(repo.existsByRutAndIdNot("12345678-5", id)).thenReturn(false);

        ClienteDto dto = service.actualizar(id, solicitud("12345678-5", "EXPORTADOR"));

        assertThat(dto.tipo()).isEqualTo("EXPORTADOR");
    }

    @Test
    void clienteInexistenteDa404() {
        UUID id = UUID.randomUUID();
        when(repo.findById(id)).thenReturn(java.util.Optional.empty());
        assertThatThrownBy(() -> service.obtener(id))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("CLIENTE_NO_ENCONTRADO"));
    }
}
