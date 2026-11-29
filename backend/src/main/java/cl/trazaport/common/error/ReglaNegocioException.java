package cl.trazaport.common.error;

import org.springframework.http.HttpStatus;

/**
 * Error de regla de negocio. El codigo es estable (ej. RN_DESPACHO_RETENIDA)
 * y es lo que verifican las pruebas y traduce el frontend.
 */
public class ReglaNegocioException extends RuntimeException {

    private final String codigo;
    private final HttpStatus status;

    public ReglaNegocioException(String codigo, String detalle) {
        this(codigo, detalle, HttpStatus.UNPROCESSABLE_CONTENT);
    }

    public ReglaNegocioException(String codigo, String detalle, HttpStatus status) {
        super(detalle);
        this.codigo = codigo;
        this.status = status;
    }

    public String getCodigo() {
        return codigo;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
