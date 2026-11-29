package cl.trazaport.inventario;

import java.time.Instant;

/** Un renglón de la línea de tiempo de una unidad. */
public record EventoDto(long id, String tipoEvento, String ubicacionOrigen, String ubicacionDestino, String usuario,
        String equipo, String documentoRef, String observaciones, String origen, Instant fechaHoraEvento,
        Instant fechaHoraRegistro) {
}
