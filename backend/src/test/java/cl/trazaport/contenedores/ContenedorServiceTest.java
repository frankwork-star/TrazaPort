package cl.trazaport.contenedores;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.documentos.Documento;
import cl.trazaport.documentos.DocumentoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ContenedorServiceTest {

    @Mock ContenedorRepository repo;
    @Mock DocumentoRepository documentos;
    @Mock AuditoriaService auditoria;
    private ContenedorService service;
    private final UUID masterId = UUID.randomUUID();
    private final UUID houseId = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        Documento master = Documento.nuevo(Documento.MASTER, null);
        master.setId(masterId);
        master.setNumero("MBL-1");
        Documento house = Documento.nuevo(Documento.HOUSE, masterId);
        house.setId(houseId);
        house.setNumero("HBL-1");
        when(documentos.findById(masterId)).thenReturn(Optional.of(master));
        when(documentos.findById(houseId)).thenReturn(Optional.of(house));
        when(repo.save(any(Contenedor.class))).thenAnswer(inv -> {
            Contenedor c = inv.getArgument(0);
            if (c.getId() == null) {
                c.setId(UUID.randomUUID());
            }
            return c;
        });
        service = new ContenedorService(repo, documentos, auditoria);
    }

    private static String codigoDe(Throwable t) {
        return ((ReglaNegocioException) t).getCodigo();
    }

    @Test
    void creaConNumeroValidoNormalizadoYEstadoEsperado() {
        ContenedorDto dto = service.crear(new ContenedorSolicitud("csqu 3054383", "40HC", masterId, " SELLO-9 "));

        assertThat(dto.numero()).isEqualTo("CSQU3054383");
        assertThat(dto.estado()).isEqualTo("ESPERADO");
        assertThat(dto.sello()).isEqualTo("SELLO-9");
        assertThat(dto.documentoNumero()).isEqualTo("MBL-1");
    }

    @Test
    void digitoErradoSeRechazaSinGuardar() {
        assertThatThrownBy(() -> service.crear(new ContenedorSolicitud("CSQU3054384", null, masterId, null)))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_CONTENEDOR_NUMERO_INVALIDO"));
        verify(repo, never()).save(any());
    }

    @Test
    void duplicadoDa409() {
        when(repo.existsByNumero("CSQU3054383")).thenReturn(true);
        assertThatThrownBy(() -> service.crear(new ContenedorSolicitud("CSQU3054383", null, masterId, null)))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("CONTENEDOR_NUMERO_DUPLICADO"));
    }

    @Test
    void noSeVinculaAUnHouse() {
        assertThatThrownBy(() -> service.crear(new ContenedorSolicitud("CSQU3054383", null, houseId, null)))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_CONTENEDOR_DOCUMENTO_INVALIDO"));
    }

    @Test
    void documentoInexistenteDa404() {
        assertThatThrownBy(() -> service.crear(new ContenedorSolicitud("CSQU3054383", null, UUID.randomUUID(), null)))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("DOCUMENTO_NO_ENCONTRADO"));
    }

    @Test
    void unContenedorRecibidoNoCambiaDeNumeroNiDeDocumento() {
        Contenedor c = Contenedor.nuevo();
        UUID id = UUID.randomUUID();
        c.setId(id);
        c.setNumero("CSQU3054383");
        c.setDocumentoId(masterId);
        c.setEstado("RECIBIDO");
        when(repo.findById(id)).thenReturn(Optional.of(c));

        assertThatThrownBy(() -> service.actualizar(id, new ContenedorSolicitud("MSKU9070051", null, masterId, null)))
                .satisfies(t -> assertThat(codigoDe(t)).isEqualTo("RN_CONTENEDOR_ESTADO"));

        // Cambiar solo el sello sí se permite.
        ContenedorDto dto = service.actualizar(id, new ContenedorSolicitud("CSQU3054383", "20DV", masterId, "NUEVO"));
        assertThat(dto.sello()).isEqualTo("NUEVO");
    }
}
