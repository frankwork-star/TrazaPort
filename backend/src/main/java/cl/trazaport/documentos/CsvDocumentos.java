package cl.trazaport.documentos;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * T-034: lectura y conversión del CSV de manifiesto, sin acceso a datos (así se prueba aislada).
 * Acepta «;» o «,» como separador, comillas dobles, BOM UTF-8 y decimales con coma o punto.
 */
final class CsvDocumentos {

    static final Set<String> OBLIGATORIAS = Set.of("numero", "tipo", "rutcliente", "tipooperacion", "bultos", "pesokg");
    static final Set<String> OPCIONALES = Set.of("numeropadre", "manifiesto", "naviera", "naveviaje", "volumenm3",
            "valorcifusd", "fechaarribo");

    /** Falla de una celda concreta. */
    static final class CeldaInvalida extends RuntimeException {
        private final String campo;

        CeldaInvalida(String campo, String mensaje) {
            super(mensaje);
            this.campo = campo;
        }

        String campo() {
            return campo;
        }
    }

    /** Fila ya convertida a tipos; el cliente y el padre aún se identifican por RUT y número. */
    record FilaDocumento(String numero, String tipo, String rutCliente, String numeroPadre, String manifiesto,
            String naviera, String naveViaje, String tipoOperacion, int bultos, BigDecimal pesoKg,
            BigDecimal volumenM3, BigDecimal valorCifUsd, LocalDate fechaArribo) {
    }

    private static final DateTimeFormatter[] FECHAS = {DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("dd-MM-uuuu"), DateTimeFormatter.ofPattern("dd/MM/uuuu")};

    private CsvDocumentos() {
    }

    /** «Número BL» → «numerobl»: minúsculas, sin tildes, espacios, guiones ni puntos. */
    static String claveColumna(String titulo) {
        String s = Normalizer.normalize(titulo == null ? "" : titulo, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    static char detectarSeparador(String texto) {
        int fin = texto.indexOf('\n');
        String primera = fin < 0 ? texto : texto.substring(0, fin);
        long puntoComa = primera.chars().filter(c -> c == ';').count();
        long coma = primera.chars().filter(c -> c == ',').count();
        return puntoComa >= coma && puntoComa > 0 ? ';' : ',';
    }

    /** Divide el texto en filas de celdas, respetando comillas (con «""» como comilla escapada y saltos de línea). */
    static List<List<String>> parsear(String texto) {
        if (texto.startsWith("﻿")) {
            texto = texto.substring(1);
        }
        char sep = detectarSeparador(texto);
        List<List<String>> filas = new ArrayList<>();
        List<String> fila = new ArrayList<>();
        StringBuilder celda = new StringBuilder();
        boolean entreComillas = false;
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (entreComillas) {
                if (c == '"') {
                    if (i + 1 < texto.length() && texto.charAt(i + 1) == '"') {
                        celda.append('"');
                        i++;
                    } else {
                        entreComillas = false;
                    }
                } else {
                    celda.append(c);
                }
            } else if (c == '"') {
                entreComillas = true;
            } else if (c == sep) {
                fila.add(celda.toString());
                celda.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < texto.length() && texto.charAt(i + 1) == '\n') {
                    i++;
                }
                fila.add(celda.toString());
                celda.setLength(0);
                agregar(filas, fila);
                fila = new ArrayList<>();
            } else {
                celda.append(c);
            }
        }
        if (celda.length() > 0 || !fila.isEmpty()) {
            fila.add(celda.toString());
            agregar(filas, fila);
        }
        return filas;
    }

    /** Las filas totalmente vacías se ignoran, pero se cuentan para numerar bien. */
    private static void agregar(List<List<String>> filas, List<String> fila) {
        filas.add(fila);
    }

    static boolean vacia(List<String> fila) {
        return fila.stream().allMatch(c -> c.trim().isEmpty());
    }

    /** Índice de cada columna conocida; devuelve las obligatorias que faltan en {@code faltantes}. */
    static Map<String, Integer> indices(List<String> encabezado, List<String> faltantes) {
        Map<String, Integer> idx = new HashMap<>();
        for (int i = 0; i < encabezado.size(); i++) {
            String clave = claveColumna(encabezado.get(i));
            if (OBLIGATORIAS.contains(clave) || OPCIONALES.contains(clave)) {
                idx.putIfAbsent(clave, i);
            }
        }
        for (String o : OBLIGATORIAS) {
            if (!idx.containsKey(o)) {
                faltantes.add(o);
            }
        }
        return idx;
    }

    static FilaDocumento convertir(List<String> celdas, Map<String, Integer> idx) {
        String numero = texto(celdas, idx, "numero", true, 30);
        String tipo = texto(celdas, idx, "tipo", true, 6).toUpperCase(Locale.ROOT);
        if (!tipo.equals("MASTER") && !tipo.equals("HOUSE")) {
            throw new CeldaInvalida("tipo", "El tipo debe ser MASTER o HOUSE.");
        }
        String operacion = texto(celdas, idx, "tipooperacion", true, 12).toUpperCase(Locale.ROOT)
                .replace("IMPORTACIÓN", "IMPORTACION").replace("EXPORTACIÓN", "EXPORTACION");
        String padre = texto(celdas, idx, "numeropadre", false, 30);
        if (tipo.equals("HOUSE") && padre == null) {
            throw new CeldaInvalida("numeroPadre", "Un HOUSE debe indicar el número de su MASTER.");
        }
        if (tipo.equals("MASTER") && padre != null) {
            throw new CeldaInvalida("numeroPadre", "Un MASTER no lleva documento padre.");
        }
        BigDecimal peso = decimal(celdas, idx, "pesokg", "pesoKg", true);
        if (peso.signum() <= 0) {
            throw new CeldaInvalida("pesoKg", "El peso debe ser mayor que 0.");
        }
        return new FilaDocumento(numero, tipo, texto(celdas, idx, "rutcliente", true, 14), padre,
                texto(celdas, idx, "manifiesto", false, 30), texto(celdas, idx, "naviera", false, 60),
                texto(celdas, idx, "naveviaje", false, 60), operacion, entero(celdas, idx, "bultos", "bultos"), peso,
                decimal(celdas, idx, "volumenm3", "volumenM3", false), decimal(celdas, idx, "valorcifusd", "valorCifUsd", false),
                fecha(celdas, idx, "fechaarribo", "fechaArribo"));
    }

    private static String crudo(List<String> celdas, Map<String, Integer> idx, String clave) {
        Integer i = idx.get(clave);
        if (i == null || i >= celdas.size()) {
            return null;
        }
        String v = celdas.get(i).trim();
        return v.isEmpty() ? null : v;
    }

    private static String texto(List<String> celdas, Map<String, Integer> idx, String clave, boolean obligatorio, int max) {
        String v = crudo(celdas, idx, clave);
        if (v == null) {
            if (obligatorio) {
                throw new CeldaInvalida(nombre(clave), "El campo es obligatorio.");
            }
            return null;
        }
        if (v.length() > max) {
            throw new CeldaInvalida(nombre(clave), "Máximo " + max + " caracteres.");
        }
        return v;
    }

    private static int entero(List<String> celdas, Map<String, Integer> idx, String clave, String campo) {
        String v = crudo(celdas, idx, clave);
        if (v == null) {
            throw new CeldaInvalida(campo, "El campo es obligatorio.");
        }
        try {
            int n = Integer.parseInt(v);
            if (n < 1) {
                throw new CeldaInvalida(campo, "Debe ser al menos 1.");
            }
            return n;
        } catch (NumberFormatException e) {
            throw new CeldaInvalida(campo, "Debe ser un número entero.");
        }
    }

    /** Acepta «395,5» y «395.5»; rechaza separadores de miles («1.234,5») para no malinterpretar. */
    static BigDecimal decimal(List<String> celdas, Map<String, Integer> idx, String clave, String campo, boolean obligatorio) {
        String v = crudo(celdas, idx, clave);
        if (v == null) {
            if (obligatorio) {
                throw new CeldaInvalida(campo, "El campo es obligatorio.");
            }
            return null;
        }
        if (v.contains(",") && v.contains(".")) {
            throw new CeldaInvalida(campo, "Usa solo una coma o un punto decimal, sin separador de miles.");
        }
        try {
            BigDecimal n = new BigDecimal(v.replace(',', '.'));
            if (n.signum() < 0) {
                throw new CeldaInvalida(campo, "No puede ser negativo.");
            }
            return n;
        } catch (NumberFormatException e) {
            throw new CeldaInvalida(campo, "Debe ser un número.");
        }
    }

    static LocalDate fecha(List<String> celdas, Map<String, Integer> idx, String clave, String campo) {
        String v = crudo(celdas, idx, clave);
        if (v == null) {
            return null;
        }
        for (DateTimeFormatter f : FECHAS) {
            try {
                return LocalDate.parse(v, f);
            } catch (DateTimeParseException ignorada) {
                // se prueba el formato siguiente
            }
        }
        throw new CeldaInvalida(campo, "La fecha debe ser AAAA-MM-DD o DD-MM-AAAA.");
    }

    private static String nombre(String clave) {
        return switch (clave) {
            case "rutcliente" -> "rutCliente";
            case "tipooperacion" -> "tipoOperacion";
            case "numeropadre" -> "numeroPadre";
            case "naveviaje" -> "naveViaje";
            default -> clave;
        };
    }
}
