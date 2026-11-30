package cl.trazaport.reportes;

import java.util.List;

/**
 * Generador de CSV para Excel en español: separador «;», UTF-8 con BOM y fin de línea CRLF.
 * Protege contra inyección de fórmulas (OWASP «CSV Injection»): una celda de texto que empieza con = + - @
 * (o tabulación/retorno) se antepone con una comilla simple.
 */
final class Csv {

    private static final String BOM = "﻿";

    private Csv() {
    }

    static String generar(List<String> cabecera, List<List<Object>> filas) {
        StringBuilder sb = new StringBuilder(BOM);
        sb.append(String.join(";", cabecera.stream().map(Csv::celda).toList())).append("\r\n");
        for (List<Object> fila : filas) {
            sb.append(String.join(";", fila.stream().map(Csv::celda).toList())).append("\r\n");
        }
        return sb.toString();
    }

    static String celda(Object valor) {
        if (valor == null) {
            return "";
        }
        String s = valor.toString();
        boolean esTexto = !(valor instanceof Number);
        if (esTexto && !s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) {
            s = "'" + s;
        }
        if (s.contains(";") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            s = "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}
