package cl.trazaport.common;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/** Formato de paginación de la API: {content, page, size, totalElements}. */
public record Pagina<T>(List<T> content, int page, int size, long totalElements) {

    public static <E, T> Pagina<T> de(Page<E> p, Function<E, T> mapa) {
        return new Pagina<>(p.getContent().stream().map(mapa).toList(),
                p.getNumber(), p.getSize(), p.getTotalElements());
    }
}
