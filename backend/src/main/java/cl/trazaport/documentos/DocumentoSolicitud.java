package cl.trazaport.documentos;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Cuerpo de POST /documentos y PUT /documentos/{id}. */
public record DocumentoSolicitud(
        @NotBlank @Size(max = 30) String numero,
        @NotBlank @Size(max = 6) String tipo,
        UUID documentoPadreId,
        @NotNull UUID clienteId,
        UUID agenteId,
        @Size(max = 30) String manifiesto,
        @Size(max = 60) String naviera,
        @Size(max = 60) String naveViaje,
        @NotBlank @Size(max = 12) String tipoOperacion,
        @Min(1) int bultosDeclarados,
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal pesoDeclaradoKg,
        @DecimalMin("0.001") @Digits(integer = 7, fraction = 3) BigDecimal volumenDeclaradoM3,
        @DecimalMin("0.00") @Digits(integer = 12, fraction = 2) BigDecimal valorCifUsd,
        LocalDate fechaArriboEstimada) {}
