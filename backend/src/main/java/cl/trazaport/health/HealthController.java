package cl.trazaport.health;

import java.util.Map;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoint público de salud (T-002). No expone detalles internos. */
@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    @GetMapping
    @PreAuthorize("permitAll()")
    public Map<String, String> health() {
        return Map.of("estado", "ok");
    }
}
