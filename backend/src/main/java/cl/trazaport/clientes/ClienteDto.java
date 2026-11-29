package cl.trazaport.clientes;

import java.time.Instant;
import java.util.UUID;

public record ClienteDto(UUID id, String rut, String razonSocial, String tipo, String emailContacto,
        boolean activo, Instant creadoEn) {

    public static ClienteDto de(Cliente c) {
        return new ClienteDto(c.getId(), c.getRut(), c.getRazonSocial(), c.getTipo(), c.getEmailContacto(),
                c.isActivo(), c.getCreadoEn());
    }
}
