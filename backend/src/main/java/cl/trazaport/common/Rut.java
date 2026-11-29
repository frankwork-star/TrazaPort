package cl.trazaport.common;

import cl.trazaport.common.error.ReglaNegocioException;

/** RUT chileno: normalización (12345678-5) y dígito verificador con módulo 11. */
public final class Rut {

    private Rut() {}

    /** Devuelve el RUT normalizado o lanza 422 RN_RUT_INVALIDO. Acepta puntos, espacios y guion opcional. */
    public static String normalizar(String entrada) {
        String limpio = entrada == null ? "" : entrada.replace(".", "").replace(" ", "").replace("-", "").toUpperCase();
        if (!limpio.matches("\\d{7,8}[0-9K]")) {
            throw invalido();
        }
        String cuerpo = limpio.substring(0, limpio.length() - 1);
        char dv = limpio.charAt(limpio.length() - 1);
        if (calcularDv(cuerpo) != dv) {
            throw invalido();
        }
        return cuerpo + "-" + dv;
    }

    public static char calcularDv(String cuerpo) {
        int suma = 0;
        int factor = 2;
        for (int i = cuerpo.length() - 1; i >= 0; i--) {
            suma += (cuerpo.charAt(i) - '0') * factor;
            factor = factor == 7 ? 2 : factor + 1;
        }
        int r = 11 - (suma % 11);
        return r == 11 ? '0' : r == 10 ? 'K' : (char) ('0' + r);
    }

    private static ReglaNegocioException invalido() {
        return new ReglaNegocioException("RN_RUT_INVALIDO", "El RUT no es válido (revisa el dígito verificador).");
    }
}
