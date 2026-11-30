package cl.trazaport.documentos;

import java.io.IOException;

import cl.trazaport.common.error.ReglaNegocioException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** T-034: POST /documentos/importar (multipart, campo «archivo»). */
@RestController
@RequestMapping("/api/v1/documentos")
public class ImportacionDocumentosController {

    private final ImportacionDocumentosService service;

    public ImportacionDocumentosController(ImportacionDocumentosService service) {
        this.service = service;
    }

    @PostMapping("/importar")
    @PreAuthorize("hasRole('ENCARGADO_DOCUMENTAL')")
    public ResultadoImportacion importar(@RequestParam("archivo") MultipartFile archivo) {
        if (archivo.getSize() > ImportacionDocumentosService.MAX_BYTES) {
            throw new ReglaNegocioException("RN_IMPORTACION_ARCHIVO", "El archivo supera 1 MB.");
        }
        try {
            return service.importar(archivo.getBytes());
        } catch (IOException e) {
            throw new ReglaNegocioException("RN_IMPORTACION_ARCHIVO", "No se pudo leer el archivo.");
        }
    }
}
