package cl.trazaport.documentos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class ImportacionDocumentosServiceTest {

    private static final String ENC = "numero;tipo;numeroPadre;rutCliente;tipoOperacion;bultos;pesoKg\n";

    private final DocumentoService documentos = mock(DocumentoService.class);
    private ImportacionDocumentosService service;

    @BeforeEach
    void preparar() {
        service = new ImportacionDocumentosService(documentos, mock(JdbcTemplate.class), mock(AuditoriaService.class)) {
            @Override
            protected Optional<UUID> clientePorRut(String rut) {
                return rut.equals("76123456-0") ? Optional.of(UUID.randomUUID()) : Optional.empty();
            }

            @Override
            protected Optional<UUID> documentoPorNumero(String numero) {
                return numero.equals("MBL-001") ? Optional.of(UUID.randomUUID()) : Optional.empty();
            }
        };
    }

    private ResultadoImportacion importar(String csv) {
        return service.importar(csv.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void importaLasValidasYListaElErrorDeLaInvalidaConSuNumeroDeFila() {
        var r = importar(ENC
                + "MBL-001;MASTER;;76123456-0;IMPORTACION;4;400\n"
                + "HBL-001;HOUSE;MBL-001;76123456-0;IMPORTACION;2;200\n"
                + "HBL-002;HOUSE;MBL-001;99999999-9;IMPORTACION;2;200\n"
                + "HBL-003;HOUSE;MBL-001;76123456-0;IMPORTACION;dos;200\n");

        assertThat(r.filasTotal()).isEqualTo(4);
        assertThat(r.filasOk()).isEqualTo(2);
        assertThat(r.errores()).hasSize(2);
        assertThat(r.errores().get(0).fila()).isEqualTo(4);
        assertThat(r.errores().get(0).numero()).isEqualTo("HBL-002");
        assertThat(r.errores().get(0).campo()).isEqualTo("rutCliente");
        assertThat(r.errores().get(1).fila()).isEqualTo(5);
        assertThat(r.errores().get(1).campo()).isEqualTo("bultos");
        verify(documentos, times(2)).crear(any());
    }

    @Test
    void unaReglaDeNegocioDelServicioSeInformaPorFilaYNoDetieneLaImportacion() {
        doThrow(new ReglaNegocioException("RN_DOCUMENTO_DUPLICADO", "El BL ya existe.")).when(documentos)
                .crear(org.mockito.ArgumentMatchers.argThat(s -> s != null && s.numero().equals("MBL-001")));
        var r = importar(ENC
                + "MBL-001;MASTER;;76123456-0;IMPORTACION;4;400\n"
                + "MBL-002;MASTER;;76123456-0;IMPORTACION;4;400\n");

        assertThat(r.filasOk()).isEqualTo(1);
        assertThat(r.errores()).hasSize(1);
        assertThat(r.errores().get(0).codigo()).isEqualTo("RN_DOCUMENTO_DUPLICADO");
        assertThat(r.errores().get(0).fila()).isEqualTo(2);
    }

    @Test
    void ignoraFilasVaciasPeroLaNumeracionSigueLaDelArchivo() {
        var r = importar(ENC + "\n;;;;;;\nMBL-009;MASTER;;99999999-9;IMPORTACION;4;400\n");
        assertThat(r.filasTotal()).isEqualTo(1);
        assertThat(r.errores().get(0).fila()).isEqualTo(4);
    }

    @Test
    void unRutConDigitoVerificadorMalaSeSenialaEnLaColumnaRut() {
        var r = importar(ENC + "MBL-1;MASTER;;76123456-9;IMPORTACION;4;400\n");
        assertThat(r.errores().get(0).campo()).isEqualTo("rutCliente");
        assertThat(r.errores().get(0).mensaje()).contains("RUT");
    }

    @Test
    void elRutSeAceptaConPuntosOSinGuion() {
        var r = importar(ENC + "MBL-1;MASTER;;76.123.456-0;IMPORTACION;4;400\nMBL-2;MASTER;;761234560;IMPORTACION;4;400\n");
        assertThat(r.filasOk()).isEqualTo(2);
    }

    @Test
    void unHouseCuyoMasterNoExisteSeRechazaConUnaPistaDelOrden() {
        var r = importar(ENC + "HBL-1;HOUSE;MBL-XXX;76123456-0;IMPORTACION;2;200\n");
        assertThat(r.errores().get(0).campo()).isEqualTo("numeroPadre");
        assertThat(r.errores().get(0).mensaje()).contains("después");
    }

    @Test
    void rechazaArchivosInvalidosCompletos() {
        assertThatThrownBy(() -> service.importar(new byte[0])).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> importar("numero;tipo\nA;B\n")).isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("Faltan columnas");
        assertThatThrownBy(() -> service.importar(new byte[] {(byte) 0xE1, (byte) 0xF1, 0x0A}))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("UTF-8");
        assertThatThrownBy(() -> service.importar(new byte[ImportacionDocumentosService.MAX_BYTES + 1]))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("1 MB");
    }

    @Test
    void rechazaArchivosConDemasiadasFilas() {
        StringBuilder sb = new StringBuilder(ENC);
        for (int i = 0; i < ImportacionDocumentosService.MAX_FILAS + 1; i++) {
            sb.append("X").append(i).append(";MASTER;;76123456-0;IMPORTACION;1;1\n");
        }
        assertThatThrownBy(() -> importar(sb.toString())).isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("más de");
    }
}
