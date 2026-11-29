package cl.trazaport.documentos;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Un HOUSE dentro de un alta consolidada: hereda operación, naviera, nave y agente del MASTER. */
public record HouseSolicitud(
        @NotBlank @Size(max = 30) String numero,
        @NotNull UUID clienteId,
        @Min(1) int bultosDeclarados,
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal pesoDeclaradoKg,
        @DecimalMin("0.001") @Digits(integer = 7, fraction = 3) BigDecimal volumenDeclaradoM3,
        @DecimalMin("0.00") @Digits(integer = 12, fraction = 2) BigDecimal valorCifUsd) {}
