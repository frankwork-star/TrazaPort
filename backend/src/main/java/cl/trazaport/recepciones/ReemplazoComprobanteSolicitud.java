package cl.trazaport.recepciones;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Cuerpo de POST /comprobantes/{id}/reemplazo (RN-19): autorización de Aduanas y motivo son obligatorios. */
public record ReemplazoComprobanteSolicitud(
        @NotBlank @Size(max = 60) String refAutorizacionAduana,
        @NotBlank @Size(max = 200) String motivo,
        @NotNull @Pattern(regexp = "VERIFICADO|DOCUMENTAL") String tipoPeso,
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal pesoKg,
        @NotNull @Min(0) Integer bultos) {
}
