package cl.trazaport.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import jakarta.servlet.http.HttpServletResponse;

/** Escribe respuestas Problem Details desde los filtros (fuera de Spring MVC). Solo recibe textos fijos. */
final class ProblemJson {

    private ProblemJson() {}

    static void escribir(HttpServletResponse res, int status, String title, String detail, String codigo)
            throws IOException {
        res.setStatus(status);
        res.setContentType("application/problem+json");
        res.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String json = "{\"title\":\"" + title + "\",\"status\":" + status
                + ",\"detail\":\"" + detail + "\",\"codigo\":\"" + codigo + "\"}";
        res.getWriter().write(json);
    }
}
