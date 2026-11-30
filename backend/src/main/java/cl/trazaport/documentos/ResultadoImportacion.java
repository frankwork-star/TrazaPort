package cl.trazaport.documentos;

import java.util.List;

/** Resultado de POST /documentos/importar: las filas válidas se importan y las inválidas se listan con su motivo. */
public record ResultadoImportacion(int filasTotal, int filasOk, List<ErrorFilaImportacion> errores) {
}
