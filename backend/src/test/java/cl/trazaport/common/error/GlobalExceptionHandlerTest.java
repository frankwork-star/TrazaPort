package cl.trazaport.common.error;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

    record Entrada(@NotBlank String nombre) {}

    @RestController
    static class FalsoController {
        @PostMapping("/validar")
        String validar(@Valid @RequestBody Entrada e) { return "ok"; }

        @GetMapping("/regla")
        String regla() { throw new ReglaNegocioException("RN_PRUEBA", "Regla de prueba incumplida"); }

        @GetMapping("/boom")
        String boom() { throw new IllegalStateException("detalle interno secreto"); }
    }

    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new FalsoController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void validacion_devuelve422_conCodigoYErrores() throws Exception {
        mvc.perform(post("/validar").contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("VALIDACION_CAMPOS"))
                .andExpect(jsonPath("$.errores[0].campo").value("nombre"));
    }

    @Test
    void reglaDeNegocio_devuelveCodigoEstable() throws Exception {
        mvc.perform(get("/regla"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("RN_PRUEBA"));
    }

    @Test
    void errorInesperado_noFiltraDetallesInternos() throws Exception {
        mvc.perform(get("/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.codigo").value("ERROR_INTERNO"))
                .andExpect(jsonPath("$.detail").value("Ocurrió un error inesperado."));
    }
}
