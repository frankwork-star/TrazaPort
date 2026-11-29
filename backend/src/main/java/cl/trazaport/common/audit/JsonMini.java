package cl.trazaport.common.audit;

import java.util.Collection;
import java.util.Iterator;
import java.util.Map;

/** Serializador JSON mínimo para los valores de auditoría (mapas, listas, números, texto). */
final class JsonMini {

    private JsonMini() {}

    static String aJson(Object o) {
        if (o == null) return "null";
        if (o instanceof Map<?, ?> m) {
            StringBuilder sb = new StringBuilder("{");
            Iterator<? extends Map.Entry<?, ?>> it = m.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<?, ?> e = it.next();
                sb.append(texto(String.valueOf(e.getKey()))).append(':').append(aJson(e.getValue()));
                if (it.hasNext()) sb.append(',');
            }
            return sb.append('}').toString();
        }
        if (o instanceof Collection<?> c) {
            StringBuilder sb = new StringBuilder("[");
            Iterator<?> it = c.iterator();
            while (it.hasNext()) {
                sb.append(aJson(it.next()));
                if (it.hasNext()) sb.append(',');
            }
            return sb.append(']').toString();
        }
        if (o instanceof Number || o instanceof Boolean) return o.toString();
        return texto(o.toString());
    }

    private static String texto(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char ch : s.toCharArray()) {
            switch (ch) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (ch < 0x20) sb.append(String.format("\\u%04x", (int) ch));
                    else sb.append(ch);
                }
            }
        }
        return sb.append('"').toString();
    }
}
