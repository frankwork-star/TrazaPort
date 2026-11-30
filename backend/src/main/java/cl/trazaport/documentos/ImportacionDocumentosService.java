package cl.trazaport.documentos;

import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import cl.trazaport.common.Rut;
import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.documentos.CsvDocumentos.CeldaInvalida;
import cl.trazaport.documentos.CsvDocumentos.FilaDocumento;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * T-034: importa un manifiesto desde CSV validando fila a fila. Cada fila se guarda en su propia transacción
 * (esta clase NO es transaccional), así que las filas válidas se importan aunque otras fallen. Los MASTER deben ir
 * antes que sus HOUSE: el padre se busca por número y la fila hija reutiliza todas las reglas de
 * {@link DocumentoService#crear}.
 */
@Service
public class ImportacionDocumentosService {

    static final int MAX_FILAS = 1000;
    static final int MAX_BYTES = 1_000_000;

    private final DocumentoService documentos;
    private final JdbcTemplate jdbc;
    private final AuditoriaService auditoria;

    public ImportacionDocumentosService(DocumentoService documentos, JdbcTemplate jdbc, AuditoriaService auditoria) {
        this.documentos = documentos;
        this.jdbc = jdbc;
        this.auditoria = auditoria;
    }

    public ResultadoImportacion importar(byte[] contenido) {
        String texto = decodificar(contenido);
        List<List<String>> filas = CsvDocumentos.parsear(texto);
        if (filas.isEmpty() || CsvDocumentos.vacia(filas.get(0))) {
            throw new ReglaNegocioException("RN_IMPORTACION_ARCHIVO", "El archivo está vacío o no tiene encabezado.");
        }
        List<String> faltantes = new ArrayList<>();
        Map<String, Integer> idx = CsvDocumentos.indices(filas.get(0), faltantes);
        if (!faltantes.isEmpty()) {
            throw new ReglaNegocioException("RN_IMPORTACION_ARCHIVO",
                    "Faltan columnas obligatorias en el encabezado: " + String.join(", ", faltantes.stream().sorted().toList())
                            + ".");
        }
        if (filas.size() - 1 > MAX_FILAS) {
            throw new ReglaNegocioException("RN_IMPORTACION_ARCHIVO",
                    "El archivo tiene más de " + MAX_FILAS + " filas: divídelo en partes.");
        }

        int total = 0;
        int ok = 0;
        List<ErrorFilaImportacion> errores = new ArrayList<>();
        for (int i = 1; i < filas.size(); i++) {
            List<String> celdas = filas.get(i);
            if (CsvDocumentos.vacia(celdas)) {
                continue;
            }
            total++;
            int numeroFila = i + 1;
            String numero = celdas.size() > idx.get("numero") ? celdas.get(idx.get("numero")).trim() : "";
            try {
                importarFila(CsvDocumentos.convertir(celdas, idx));
                ok++;
            } catch (CeldaInvalida e) {
                errores.add(new ErrorFilaImportacion(numeroFila, numero, e.campo(), "RN_IMPORTACION_FILA", e.getMessage()));
            } catch (ReglaNegocioException e) {
                errores.add(new ErrorFilaImportacion(numeroFila, numero, null, e.getCodigo(), e.getMessage()));
            } catch (DataAccessException e) {
                errores.add(new ErrorFilaImportacion(numeroFila, numero, null, "RN_IMPORTACION_FILA",
                        "No se pudo guardar la fila (¿número repetido?)."));
            }
        }
        auditoria.registrar("DOCUMENTOS_IMPORTADOS", "documento", "importacion-csv", null,
                Map.of("filas", total, "importadas", ok, "conError", errores.size()));
        return new ResultadoImportacion(total, ok, errores);
    }

    private void importarFila(FilaDocumento f) {
        String rut;
        try {
            rut = Rut.normalizar(f.rutCliente());
        } catch (ReglaNegocioException e) {
            throw new CeldaInvalida("rutCliente", e.getMessage());
        }
        UUID clienteId = clientePorRut(rut).orElseThrow(() -> new CeldaInvalida("rutCliente",
                "No existe un cliente activo con el RUT " + rut + "."));
        UUID padreId = null;
        if (f.numeroPadre() != null) {
            padreId = documentoPorNumero(f.numeroPadre()).orElseThrow(() -> new CeldaInvalida("numeroPadre",
                    "El MASTER " + f.numeroPadre() + " no existe (¿está después de este HOUSE en el archivo?)."));
        }
        documentos.crear(new DocumentoSolicitud(f.numero(), f.tipo(), padreId, clienteId, null, f.manifiesto(),
                f.naviera(), f.naveViaje(), f.tipoOperacion(), f.bultos(), f.pesoKg(), f.volumenM3(), f.valorCifUsd(),
                f.fechaArribo()));
    }

    protected Optional<UUID> clientePorRut(String rut) {
        return jdbc.query("SELECT id FROM clientes WHERE rut = ? AND activo = true",
                (rs, n) -> rs.getObject("id", UUID.class), rut).stream().findFirst();
    }

    protected Optional<UUID> documentoPorNumero(String numero) {
        return jdbc.query("SELECT id FROM documentos_transporte WHERE numero = ?",
                (rs, n) -> rs.getObject("id", UUID.class), numero.trim().toUpperCase(java.util.Locale.ROOT)).stream().findFirst();
    }

    /** UTF-8 estricto: un archivo en otra codificación se rechaza en vez de guardar caracteres rotos. */
    static String decodificar(byte[] contenido) {
        if (contenido == null || contenido.length == 0) {
            throw new ReglaNegocioException("RN_IMPORTACION_ARCHIVO", "El archivo está vacío.");
        }
        if (contenido.length > MAX_BYTES) {
            throw new ReglaNegocioException("RN_IMPORTACION_ARCHIVO", "El archivo supera 1 MB.");
        }
        try {
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(contenido)).toString();
        } catch (CharacterCodingException e) {
            throw new ReglaNegocioException("RN_IMPORTACION_ARCHIVO",
                    "El archivo debe estar en UTF-8 (en Excel: Guardar como «CSV UTF-8»).");
        }
    }
}
