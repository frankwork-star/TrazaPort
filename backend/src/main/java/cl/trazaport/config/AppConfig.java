package cl.trazaport.config;

import java.time.Clock;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@EnableConfigurationProperties(TrazaPortProperties.class)
public class AppConfig {

    /** Reloj inyectable: las pruebas lo reemplazan por uno fijo. */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    /** BCrypt con costo 10: equilibrio razonable para la CPU compartida del plan gratuito. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }
}
