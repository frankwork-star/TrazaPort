package cl.trazaport.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Denegación por defecto: ningún endpoint puede quedar sin @PreAuthorize explícito.
 * (En T-091 se complementa con una prueba de integración por rol.)
 */
class PermisosEndpointsTest {

    @Test
    void todoEndpointDeclaraSuPreAuthorize() throws Exception {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));

        List<String> sinRegla = new ArrayList<>();
        int revisados = 0;
        for (BeanDefinition bd : scanner.findCandidateComponents("cl.trazaport")) {
            Class<?> clase = Class.forName(bd.getBeanClassName());
            if (clase.getName().contains("Test")) {
                continue; // controladores falsos de otras pruebas
            }
            for (Method m : clase.getDeclaredMethods()) {
                if (AnnotatedElementUtils.hasAnnotation(m, RequestMapping.class)) {
                    revisados++;
                    if (!AnnotatedElementUtils.hasAnnotation(m, PreAuthorize.class)) {
                        sinRegla.add(clase.getSimpleName() + "." + m.getName());
                    }
                }
            }
        }

        assertThat(revisados).as("endpoints encontrados").isGreaterThan(5);
        assertThat(sinRegla).as("endpoints sin @PreAuthorize").isEmpty();
    }
}
