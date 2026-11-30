package cl.trazaport.common.codigo;

import java.security.SecureRandom;
import java.util.function.Predicate;

import cl.trazaport.common.error.ReglaNegocioException;
import org.springframework.stereotype.Service;

/**
 * T-040 / RN-05: código corto de 8 caracteres: 7 símbolos aleatorios (SecureRandom) + 1 verificador.
 * Alfabeto de 32 símbolos sin ambigüedades (sin 0, O, 1, I). Se muestra como XXXX-XXXX.
 *
 * Verificador: símbolo en la posición (suma índice_i × (2·i + 1)) mod 32. Los pesos son impares, por lo
 * tanto coprimos con 32: cualquier carácter mal digitado cambia la suma y se detecta.
 */
@Service
public class CodigoService {

    static final String ALFABETO = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    public static final String ALFABETO_PUBLICO = ALFABETO;
    public static final int LARGO = 8;
    private static final int MAX_REINTENTOS = 25;

    private final SecureRandom azar = new SecureRandom();

    public String generar() {
        StringBuilder sb = new StringBuilder(LARGO);
        for (int i = 0; i < LARGO - 1; i++) {
            sb.append(ALFABETO.charAt(azar.nextInt(ALFABETO.length())));
        }
        sb.append(verificador(sb.toString()));
        return sb.toString();
    }

    public String generarUnico(Predicate<String> yaExiste) {
        for (int intento = 0; intento < MAX_REINTENTOS; intento++) {
            String c = generar();
            if (!yaExiste.test(c)) {
                return c;
            }
        }
        throw new IllegalStateException("No se pudo generar un código corto único");
    }

    /** Normaliza lo digitado y valida el verificador sin consultar la base. */
    public String normalizar(String entrada) {
        String c = entrada == null ? "" : entrada.replace("-", "").replace(" ", "").toUpperCase();
        if (!esValido(c)) {
            throw new ReglaNegocioException("RN_CODIGO_INVALIDO",
                    "Código mal digitado: revisa los caracteres e inténtalo de nuevo.");
        }
        return c;
    }

    public static boolean esValido(String codigo) {
        if (codigo == null || codigo.length() != LARGO) {
            return false;
        }
        for (int i = 0; i < LARGO; i++) {
            if (ALFABETO.indexOf(codigo.charAt(i)) < 0) {
                return false;
            }
        }
        return verificador(codigo.substring(0, LARGO - 1)) == codigo.charAt(LARGO - 1);
    }

    public static String formatear(String codigo) {
        return codigo == null || codigo.length() != LARGO ? codigo : codigo.substring(0, 4) + "-" + codigo.substring(4);
    }

    static char verificador(String sieteSimbolos) {
        int suma = 0;
        for (int i = 0; i < sieteSimbolos.length(); i++) {
            suma += ALFABETO.indexOf(sieteSimbolos.charAt(i)) * (2 * i + 1);
        }
        return ALFABETO.charAt(suma % ALFABETO.length());
    }
}
