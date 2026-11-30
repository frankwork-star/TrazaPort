package cl.trazaport.contenedores;

import java.util.UUID;

public record DesconsolidacionDto(UUID contenedorId, String numero, String estado, int bultosDeclarados,
        int bultosRecibidos, int diferencia, UUID incidenciaId, int unidades) {
}
