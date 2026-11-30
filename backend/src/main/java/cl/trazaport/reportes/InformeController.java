package cl.trazaport.reportes;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Informes T-080/081/082. Con {@code Accept: text/csv} devuelven un CSV descargable; en otro caso, JSON.
 * Rutas: /reportes/faltantes-sobrantes, /subastables, /recepcionadas, /no-entregadas.
 */
@RestController
@RequestMapping("/api/v1/reportes")
public class InformeController {

    static final MediaType CSV = new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8);
    private static final String ROLES = "hasAnyRole('ADMIN','JEFE_OPERACIONES','ENCARGADO_INVENTARIO','ENCARGADO_DOCUMENTAL')";

    private final InformeService service;

    public InformeController(InformeService service) {
        this.service = service;
    }

    @GetMapping("/faltantes-sobrantes")
    @PreAuthorize(ROLES)
    public ResponseEntity<?> faltantesSobrantes(@RequestHeader(value = HttpHeaders.ACCEPT, required = false) String accept,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        if (pideCsv(accept)) {
            return csv("faltantes-sobrantes.csv", service.faltantesSobrantesCsv(desde, hasta));
        }
        return ResponseEntity.ok(service.faltantesSobrantes(desde, hasta));
    }

    @GetMapping("/subastables")
    @PreAuthorize(ROLES)
    public ResponseEntity<?> subastables(@RequestHeader(value = HttpHeaders.ACCEPT, required = false) String accept,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        if (pideCsv(accept)) {
            return csv("subastables.csv", service.subastablesCsv(desde, hasta));
        }
        return ResponseEntity.ok(service.subastables(desde, hasta));
    }

    @GetMapping("/recepcionadas")
    @PreAuthorize(ROLES)
    public ResponseEntity<?> recepcionadas(@RequestHeader(value = HttpHeaders.ACCEPT, required = false) String accept,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        if (pideCsv(accept)) {
            return csv("recepcionadas.csv", service.recepcionadasCsv(desde, hasta, false));
        }
        List<RecepcionadaFila> filas = service.recepcionadas(desde, hasta, false);
        return ResponseEntity.ok(filas);
    }

    @GetMapping("/no-entregadas")
    @PreAuthorize(ROLES)
    public ResponseEntity<?> noEntregadas(@RequestHeader(value = HttpHeaders.ACCEPT, required = false) String accept,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        if (pideCsv(accept)) {
            return csv("no-entregadas.csv", service.recepcionadasCsv(desde, hasta, true));
        }
        return ResponseEntity.ok(service.recepcionadas(desde, hasta, true));
    }

    static boolean pideCsv(String accept) {
        return accept != null && accept.toLowerCase().contains("text/csv");
    }

    private static ResponseEntity<String> csv(String archivo, String contenido) {
        return ResponseEntity.ok().contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + archivo + "\"")
                .body(contenido);
    }
}
