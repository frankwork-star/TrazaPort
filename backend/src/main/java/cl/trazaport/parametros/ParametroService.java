package cl.trazaport.parametros;

import org.springframework.stereotype.Service;

/**
 * Lectura de parámetros de negocio. Versión mínima para la Épica 1; en T-022 se agrega
 * caché, edición por ADMIN y la siembra completa.
 */
@Service
public class ParametroService {

    private final ParametroRepository repo;

    public ParametroService(ParametroRepository repo) {
        this.repo = repo;
    }

    public int obtenerEntero(String clave, int porDefecto) {
        return repo.findById(clave)
                .map(Parametro::getValor)
                .map(v -> {
                    try {
                        return Integer.parseInt(v.trim());
                    } catch (NumberFormatException e) {
                        return porDefecto;
                    }
                })
                .orElse(porDefecto);
    }
}
