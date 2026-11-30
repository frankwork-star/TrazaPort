package cl.trazaport.documentos;

/** Error de una fila del CSV (la fila 1 es el encabezado; los datos parten en la 2, como en Excel). */
public record ErrorFilaImportacion(int fila, String numero, String campo, String codigo, String mensaje) {
}
