package cl.trazaport.auth;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.SecretKey;

import cl.trazaport.config.TrazaPortProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

/** Emite y valida el access token (HS256). El secreto viene de JWT_SECRET (mínimo 32 caracteres). */
@Service
public class JwtService {

    private final SecretKey clave;
    private final Duration vigencia;
    private final Clock clock;

    public JwtService(TrazaPortProperties props, Clock clock) {
        String secreto = props.jwt() == null ? null : props.jwt().secret();
        byte[] bytes = secreto == null ? new byte[0] : secreto.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET debe tener al menos 32 caracteres.");
        }
        this.clave = Keys.hmacShaKeyFor(bytes);
        this.vigencia = Duration.ofMinutes(props.jwt().accessMinutes());
        this.clock = clock;
    }

    public String generar(UsuarioAutenticado u) {
        Instant ahora = clock.instant();
        JwtBuilder b = Jwts.builder()
                .subject(u.id().toString())
                .claim("email", u.email())
                .claim("rol", u.rol())
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plus(vigencia)));
        if (u.clienteId() != null) {
            b.claim("cid", u.clienteId().toString());
        }
        return b.signWith(clave).compact();
    }

    /** Devuelve vacío si el token está mal firmado, alterado, expirado o mal formado. */
    public Optional<UsuarioAutenticado> validar(String token) {
        try {
            Claims c = Jwts.parser()
                    .verifyWith(clave)
                    .clock(() -> Date.from(clock.instant()))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            String cid = c.get("cid", String.class);
            return Optional.of(new UsuarioAutenticado(
                    UUID.fromString(c.getSubject()),
                    c.get("email", String.class),
                    c.get("rol", String.class),
                    cid == null ? null : UUID.fromString(cid)));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public long expiresInSeconds() {
        return vigencia.toSeconds();
    }
}
