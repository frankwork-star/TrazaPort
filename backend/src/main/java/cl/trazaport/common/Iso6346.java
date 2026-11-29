package cl.trazaport.common;

import cl.trazaport.common.error.ReglaNegocioException;

/** Número de contenedor ISO 6346: 4 letras + 6 dígitos + dígito verificador. */
public final class Iso6346 {

    private Iso6346() {}

    /** Devuelve el número normalizado (mayúsculas, sin espacios ni guiones) o lanza 422. */
    public static String normalizar(String entrada) {
        String n = entrada == null ? "" : entrada.replace(" ", "").replace("-", "").toUpperCase();
        if (!n.matches("[A-Z]{4}\\d{7}") || calcularDv(n.substring(0, 10)) != n.charAt(10) - '0') {
            throw new ReglaNegocioException("RN_CONTENEDOR_NUMERO_INVALIDO",
                    "El número de contenedor no es válido (formato ABCU1234567 con dígito verificador ISO 6346).");
        }
        return n;
    }

    /** Valor de cada letra: A=10, B=12, C=13… (se saltan los múltiplos de 11). */
    static int valorLetra(char c) {
        int v = 10;
        for (char x = 'A'; x <= 'Z'; x++) {
            if (v % 11 == 0) {
                v++;
            }
            if (x == c) {
                return v;
            }
            v++;
        }
        throw new IllegalArgumentException("Letra no válida: " + c);
    }

    /** Recibe las 10 primeras posiciones; devuelve el dígito esperado. */
    static int calcularDv(String primeras10) {
        long suma = 0;
        for (int i = 0; i < 10; i++) {
            char c = primeras10.charAt(i);
            int valor = Character.isLetter(c) ? valorLetra(c) : c - '0';
            suma += (long) valor << i; // valor * 2^i
        }
        return (int) ((suma % 11) % 10);
    }
}
