package cl.trazaport.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import cl.trazaport.common.audit.AuditoriaService;
import cl.trazaport.common.error.ReglaNegocioException;
import cl.trazaport.config.TrazaPortProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * T-012: refresh token opaco y rotatorio. Un token ya usado que reaparece indica robo o reuso:
 * se revocan todos los tokens del usuario.
 */
@Service
@Transactional(noRollbackFor = ReglaNegocioException.class)
public class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    public record Emitido(String tokenPlano, Instant expira) {}

    private record Creado(RefreshToken entidad, String plano) {}

    private final RefreshTokenRepository repo;
    private final TrazaPortProperties props;
    private final Clock clock;
    private final AuditoriaService auditoria;

    public RefreshTokenService(RefreshTokenRepository repo, TrazaPortProperties props, Clock clock,
            AuditoriaService auditoria) {
        this.repo = repo;
        this.props = props;
        this.clock = clock;
        this.auditoria = auditoria;
    }

    public static String hash(String plano) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(plano.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public Emitido emitir(UUID usuarioId) {
        Creado c = crear(usuarioId);
        return new Emitido(c.plano(), c.entidad().getExpiraEn());
    }

    /** Devuelve el token vigente o lanza 401 (y ante reuso revoca todos los del usuario). */
    public RefreshToken buscarValido(String plano) {
        if (plano == null || plano.isBlank()) {
            throw tokenInvalido();
        }
        RefreshToken t = repo.findByTokenHash(hash(plano)).orElseThrow(RefreshTokenService::tokenInvalido);
        if (t.isRevocado()) {
            repo.revocarTodos(t.getUsuarioId());
            auditoria.registrar(t.getUsuarioId(), "REFRESH_REUSO", "refresh_token", null, null,
                    Map.of("motivo", "token revocado presentado de nuevo"));
            throw tokenInvalido();
        }
        if (!clock.instant().isBefore(t.getExpiraEn())) {
            throw tokenInvalido();
        }
        return t;
    }

    /** Revoca el token viejo y emite uno nuevo enlazado a él. */
    public Emitido rotar(RefreshToken viejo) {
        Creado nuevo = crear(viejo.getUsuarioId());
        viejo.setRevocado(true);
        viejo.setReemplazadoPor(nuevo.entidad().getId());
        repo.save(viejo);
        return new Emitido(nuevo.plano(), nuevo.entidad().getExpiraEn());
    }

    /** Logout: revoca el token si existe. Devuelve el usuario dueño, si lo había. */
    public Optional<UUID> revocar(String plano) {
        if (plano == null || plano.isBlank()) {
            return Optional.empty();
        }
        return repo.findByTokenHash(hash(plano)).map(t -> {
            t.setRevocado(true);
            repo.save(t);
            return t.getUsuarioId();
        });
    }

    public void revocarTodos(UUID usuarioId) {
        repo.revocarTodos(usuarioId);
    }

    private Creado crear(UUID usuarioId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String plano = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        RefreshToken t = new RefreshToken();
        t.setUsuarioId(usuarioId);
        t.setTokenHash(hash(plano));
        t.setExpiraEn(clock.instant().plus(Duration.ofHours(props.refreshHours())));
        t.setRevocado(false);
        RefreshToken guardado = repo.save(t);
        return new Creado(guardado, plano);
    }

    private static ReglaNegocioException tokenInvalido() {
        return new ReglaNegocioException("TOKEN_INVALIDO", "Sesión inválida o expirada.", HttpStatus.UNAUTHORIZED);
    }
}
