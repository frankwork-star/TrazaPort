package cl.trazaport.inventario;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;

/** RN-06 / alertas de permanencia: días en depósito y nivel (el mayor umbral alcanzado). */
public final class Permanencia {

    private Permanencia() {
    }

    /** "60,75,85" → [60, 75, 85] ordenado; ignora valores inválidos. */
    public static List<Integer> umbrales(String texto) {
        if (texto == null || texto.isBlank()) {
            return List.of(60, 75, 85);
        }
        List<Integer> lista = Arrays.stream(texto.split(","))
                .map(String::trim)
                .filter(t -> t.matches("\\d{1,3}"))
                .map(Integer::parseInt)
                .sorted()
                .toList();
        return lista.isEmpty() ? List.of(60, 75, 85) : lista;
    }

    public static long dias(LocalDate recepcion, LocalDate hoy) {
        return Math.max(0, ChronoUnit.DAYS.between(recepcion, hoy));
    }

    /** 0 si no alcanza ningún umbral. */
    public static int nivel(long dias, List<Integer> umbrales) {
        int nivel = 0;
        for (int u : umbrales) {
            if (dias >= u) {
                nivel = u;
            }
        }
        return nivel;
    }

    public static boolean vencida(LocalDate limite, LocalDate hoy) {
        return hoy.isAfter(limite);
    }
}
