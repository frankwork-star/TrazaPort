package cl.trazaport.parametros;

public record ParametroDto(String clave, String valor, String descripcion) {

    public static ParametroDto de(Parametro p) {
        return new ParametroDto(p.getClave(), p.getValor(), p.getDescripcion());
    }
}
