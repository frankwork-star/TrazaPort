package cl.trazaport.ubicaciones;

import java.util.UUID;

/**
 * ocupacion: unidades hoy en la ubicación. Vale 0 hasta que exista el inventario (épica 5);
 * el campo ya forma parte del contrato para que el frontend no cambie.
 */
public record UbicacionDto(UUID id, String codigo, String tipoZona, String zona, int fila, int posicion, int nivel,
        int capacidad, int ocupacion, boolean activa) {

    public static UbicacionDto de(Ubicacion u) {
        return new UbicacionDto(u.getId(), u.getCodigo(), u.getTipoZona(), u.getZona(), u.getFila(), u.getPosicion(),
                u.getNivel(), u.getCapacidad(), 0, u.isActiva());
    }
}
