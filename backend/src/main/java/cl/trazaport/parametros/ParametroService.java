package cl.trazaport.parametros;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * T-022: parámetros de negocio con caché en memoria. Al editar uno, la entrada se descarta tras el
 * commit, así que el cambio rige sin reiniciar (con una sola instancia de la API, como en Render free).
 */
@Service
@Transactional(noRollbackFor = ReglaNegocioException.class)
public class ParametroService {

    private final ParametroRepository repo;
    private final AuditoriaService auditoria;
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    public ParametroService(ParametroRepository repo, AuditoriaService auditoria) {
        this.repo = repo;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true)
    public List<ParametroDto> listar() {
        return repo.findAll().stream()
                .sorted((a, b) -> a.getClave().compareTo(b.getClave()))
                .map(ParametroDto::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public int obtenerEntero(String clave, int porDefecto) {
        return valor(clave).map(v -> {
            try {
                return Integer.parseInt(v.trim());
            } catch (NumberFormatException e) {
                return porDefecto;
            }
        }).orElse(porDefecto);
    }

    @Transactional(readOnly = true)
    public Optional<String> valor(String clave) {
        String enCache = cache.get(clave);
        if (enCache != null) {
            return Optional.of(enCache);
        }
        Optional<String> leido = repo.findById(clave).map(Parametro::getValor);
        leido.ifPresent(v -> cache.put(clave, v));
        return leido;
    }

    public ParametroDto actualizar(String clave, String valorNuevo) {
        Parametro p = repo.findById(clave).orElseThrow(() ->
                new ReglaNegocioException("PARAMETRO_NO_ENCONTRADO", "El parámetro no existe.", HttpStatus.NOT_FOUND));
        String valor = valorNuevo.trim();
        validar(clave, valor);

        String anterior = p.getValor();
        p.setValor(valor);
        repo.save(p);
        descartarTrasCommit(clave);

        Map<String, Object> antes = new LinkedHashMap<>();
        antes.put("valor", anterior);
        Map<String, Object> despues = new LinkedHashMap<>();
        despues.put("valor", valor);
        auditoria.registrar("PARAMETRO_ACTUALIZADO", "parametro", clave, antes, despues);
        return ParametroDto.de(p);
    }

    private void descartarTrasCommit(String clave) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cache.remove(clave);
                }
            });
        } else {
            cache.remove(clave);
        }
    }

    // ---------- validación por clave ----------

    static void validar(String clave, String valor) {
        switch (clave) {
            case "plazo_deposito_dias" -> entero(clave, valor, 1, 365);
            case "max_intentos_login" -> entero(clave, valor, 1, 20);
            case "bloqueo_login_minutos" -> entero(clave, valor, 1, 1440);
            case "max_unidades_por_recepcion" -> entero(clave, valor, 1, 5000);
            case "alerta_permanencia_dias" -> umbrales(clave, valor);
            case "prefijo_comprobante" -> texto(clave, valor, v -> v.matches("[A-Z]{1,4}"),
                    "Usa de 1 a 4 letras mayúsculas.");
            default -> { /* clave sin regla específica: solo se exige que no esté vacía */ }
        }
    }

    private static void entero(String clave, String valor, int min, int max) {
        try {
            int n = Integer.parseInt(valor);
            if (n >= min && n <= max) {
                return;
            }
        } catch (NumberFormatException ignorado) {
            // cae al error de abajo
        }
        throw invalido(clave, "Debe ser un número entero entre " + min + " y " + max + ".");
    }

    private static void umbrales(String clave, String valor) {
        List<Integer> numeros = new ArrayList<>();
        try {
            for (String parte : valor.split(",")) {
                numeros.add(Integer.parseInt(parte.trim()));
            }
        } catch (NumberFormatException e) {
            throw invalido(clave, "Usa números separados por coma, por ejemplo 60,75,85.");
        }
        boolean creciente = true;
        for (int i = 0; i < numeros.size(); i++) {
            if (numeros.get(i) < 1 || numeros.get(i) > 365 || (i > 0 && numeros.get(i) <= numeros.get(i - 1))) {
                creciente = false;
            }
        }
        if (!creciente) {
            throw invalido(clave, "Los umbrales deben ser días entre 1 y 365, en orden creciente (60,75,85).");
        }
    }

    private static void texto(String clave, String valor, Predicate<String> ok, String mensaje) {
        if (!ok.test(valor)) {
            throw invalido(clave, mensaje);
        }
    }

    private static ReglaNegocioException invalido(String clave, String detalle) {
        return new ReglaNegocioException("RN_PARAMETRO_INVALIDO", "Valor no válido para " + clave + ". " + detalle);
    }
}
