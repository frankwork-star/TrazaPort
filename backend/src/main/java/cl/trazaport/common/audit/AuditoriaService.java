package cl.trazaport.common.audit;

import java.util.Map;
import java.util.UUID;

import cl.trazaport.auth.UsuarioAutenticado;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * RN-18: toda escritura deja un registro en la tabla de solo agregado "auditoria".
 * Nunca se deben pasar contraseñas, hashes ni tokens en los mapas de valores.
 */
@Service
public class AuditoriaService {

    private static final String SQL = """
            INSERT INTO auditoria (usuario_id, accion, entidad, entidad_id, valor_anterior, valor_nuevo, ip_origen)
            VALUES (?, ?, ?, ?, ?::jsonb, ?::jsonb, ?::inet)
            """;

    private final JdbcTemplate jdbc;

    public AuditoriaService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Registra con el usuario autenticado de la petición actual (si lo hay). */
    public void registrar(String accion, String entidad, String entidadId,
            Map<String, Object> anterior, Map<String, Object> nuevo) {
        registrar(usuarioActual(), accion, entidad, entidadId, anterior, nuevo);
    }

    /** Registra indicando el usuario explícitamente (login, bootstrap, etc.). */
    public void registrar(UUID usuarioId, String accion, String entidad, String entidadId,
            Map<String, Object> anterior, Map<String, Object> nuevo) {
        jdbc.update(SQL,
                usuarioId,
                accion,
                entidad,
                entidadId,
                anterior == null ? null : JsonMini.aJson(anterior),
                nuevo == null ? null : JsonMini.aJson(nuevo),
                ipActual());
    }

    private UUID usuarioActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UsuarioAutenticado u) {
            return u.id();
        }
        return null;
    }

    private String ipActual() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            String ip = attrs.getRequest().getRemoteAddr();
            if (ip != null) {
                int zona = ip.indexOf('%'); // IPv6 con zona no es válido para INET
                return zona >= 0 ? ip.substring(0, zona) : ip;
            }
        }
        return null;
    }
}
