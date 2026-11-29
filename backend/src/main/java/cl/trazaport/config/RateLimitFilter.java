package cl.trazaport.config;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.web.filter.OncePerRequestFilter;

/** Limita ráfagas de POST /api/v1/auth/login por IP (T-013). */
public class RateLimitFilter extends OncePerRequestFilter {

    private final LoginRateLimiter limiter;

    public RateLimitFilter(LoginRateLimiter limiter) {
        this.limiter = limiter;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        return !("POST".equals(req.getMethod()) && "/api/v1/auth/login".equals(req.getRequestURI()));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        if (!limiter.permitir(req.getRemoteAddr())) {
            res.setHeader("Retry-After", "60");
            ProblemJson.escribir(res, 429, "Demasiadas solicitudes",
                    "Demasiados intentos de inicio de sesión. Espera un minuto.", "RATE_LIMIT");
            return;
        }
        chain.doFilter(req, res);
    }
}
