package cl.trazaport.contenedores;

import java.time.Instant;
import java.util.UUID;

public record ContenedorDto(UUID id, String numero, String tipoTamano, UUID documentoId, String documentoNumero,
        String sello, String estado, Instant creadoEn) {

    public static ContenedorDto de(Contenedor c, String documentoNumero) {
        return new ContenedorDto(c.getId(), c.getNumero(), c.getTipoTamano(), c.getDocumentoId(), documentoNumero,
                c.getSello(), c.getEstado(), c.getCreadoEn());
    }
}
