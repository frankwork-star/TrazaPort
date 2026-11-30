package cl.trazaport.contenedores;

import jakarta.validation.constraints.Size;

/**
 * Cuerpo (opcional) de POST /contenedores/{id}/desconsolidar. Si los bultos recibidos no coinciden con los
 * declarados, hay que enviar confirmarDiferencia=true: se abre una incidencia y se desconsolida (RN-09).
 */
public record DesconsolidarSolicitud(Boolean confirmarDiferencia, @Size(max = 500) String observaciones) {

    public boolean confirma() {
        return Boolean.TRUE.equals(confirmarDiferencia);
    }
}
