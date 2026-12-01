package cl.trazaport.config;

import java.time.Clock;
import java.util.Arrays;
import java.util.List;

import org.springframework.security.web.header.writers.CrossOriginResourcePolicyHeaderWriter;
import org.springframework.beans.factory.annotation.Qualifier;
import cl.trazaport.auth.JwtService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * T-013: denegación por defecto. Todo requiere autenticación salvo las rutas públicas, y cada
 * endpoint declara además su @PreAuthorize (lo verifica una prueba).
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtService jwtService, Clock clock,
            @Qualifier("corsConfigurationSource") CorsConfigurationSource cors) throws Exception {

        var limiter = new LoginRateLimiter(10, 60_000, clock);

        http
            .csrf(csrf -> csrf.disable()) // API sin sesión: el access token va en cabecera; el refresh usa SameSite=Strict
            .cors(c -> c.configurationSource(cors))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(a -> a
                .requestMatchers(HttpMethod.GET, "/api/v1/health").permitAll()
                .requestMatchers(HttpMethod.POST,
                        "/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout").permitAll()
                        .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**", "/actuator/**").permitAll()
                .anyRequest().authenticated())
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req, res, ex) -> ProblemJson.escribir(res, 401, "No autenticado",
                        "Debes iniciar sesión.", "NO_AUTENTICADO"))
                .accessDeniedHandler((req, res, ex) -> ProblemJson.escribir(res, 403, "Acceso denegado",
                        "No tienes permiso para esta operación.", "ACCESO_DENEGADO")))
            .headers(h -> h
                .contentSecurityPolicy(c -> c.policyDirectives("default-src 'none'; frame-ancestors 'none'"))
                .httpStrictTransportSecurity(s -> s.includeSubDomains(true).maxAgeInSeconds(31_536_000))
                .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                .crossOriginResourcePolicy(c -> c.policy(
                        CrossOriginResourcePolicyHeaderWriter.CrossOriginResourcePolicy.SAME_ORIGIN))
                .frameOptions(f -> f.deny()))
            .addFilterBefore(new RateLimitFilter(limiter), UsernamePasswordAuthenticationFilter.class)
            .addFilterBefore(new JwtAuthFilter(jwtService), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /** CORS restringido a los orígenes de CORS_ALLOWED_ORIGINS (vacío = ninguno). */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(TrazaPortProperties props) {
        var config = new CorsConfiguration();
        String origenes = props.corsAllowedOrigins() == null ? "" : props.corsAllowedOrigins();
        List<String> lista = Arrays.stream(origenes.split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).toList();
        config.setAllowedOrigins(lista);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Idempotency-Key"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    /** Evita que Boot genere un usuario en memoria con contraseña impresa en el log. */
    @Bean
    public UserDetailsService userDetailsService() {
        return username -> {
            throw new UsernameNotFoundException("No se usa autenticación por UserDetails");
        };
    }
}
