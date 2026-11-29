package cl.trazaport.common.numerador;

import java.util.List;

import cl.trazaport.common.error.ReglaNegocioException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * T-041 / RN-02: correlativo sin saltos. Bloquea la fila (FOR UPDATE) dentro de la transacción del
 * llamador: si se revierte, el número no se consume. Una secuencia de PostgreSQL dejaría saltos.
 */
@Service
public class NumeradorService {

    static final String SQL_BLOQUEAR = "SELECT ultimo FROM numeradores WHERE nombre = ? FOR UPDATE";
    static final String SQL_AVANZAR = "UPDATE numeradores SET ultimo = ultimo + 1 WHERE nombre = ?";

    private final JdbcTemplate jdbc;

    public NumeradorService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public long siguiente(String nombre) {
        List<Long> filas = jdbc.query(SQL_BLOQUEAR, (rs, i) -> rs.getLong(1), nombre);
        if (filas.isEmpty()) {
            throw new ReglaNegocioException("RN_COMPROBANTE_NUMERACION", "No existe el numerador " + nombre + ".");
        }
        jdbc.update(SQL_AVANZAR, nombre);
        return filas.get(0) + 1;
    }
}
