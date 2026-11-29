package cl.trazaport.usuarios;

import cl.trazaport.config.TrazaPortProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Crea el primer administrador a partir de ADMIN_BOOTSTRAP_EMAIL y ADMIN_BOOTSTRAP_PASSWORD.
 * Solo actúa si no existe ningún ADMIN. Después del primer arranque conviene borrar
 * ADMIN_BOOTSTRAP_PASSWORD de las variables de entorno.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final TrazaPortProperties props;
    private final UsuarioService usuarios;

    public AdminBootstrap(TrazaPortProperties props, UsuarioService usuarios) {
        this.props = props;
        this.usuarios = usuarios;
    }

    @Override
    public void run(ApplicationArguments args) {
        var cfg = props.adminBootstrap();
        if (cfg == null || isBlank(cfg.email()) || isBlank(cfg.password())) {
            return;
        }
        if (usuarios.crearAdministradorInicial(cfg.email(), cfg.password())) {
            log.info("Administrador inicial creado ({}). Elimina ADMIN_BOOTSTRAP_PASSWORD del entorno.", cfg.email());
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
