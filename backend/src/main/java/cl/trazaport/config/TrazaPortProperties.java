package cl.trazaport.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Propiedades propias (ver trazaport.yml). Los secretos llegan por variables de entorno. */
@ConfigurationProperties(prefix = "trazaport")
public record TrazaPortProperties(
        Jwt jwt,
        int refreshHours,
        boolean cookieSecure,
        String corsAllowedOrigins,
        Bootstrap adminBootstrap) {

    public record Jwt(String secret, int accessMinutes) {}

    public record Bootstrap(String email, String password) {}
}
