package cl.trazaport.recepciones;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RecepcionSolicitud(
        @NotNull UUID documentoId,
        UUID contenedorId,
        @NotBlank @Size(max = 10) @Pattern(regexp = "[A-Za-z0-9-]{4,10}", message = "Patente no válida") String patenteCamion,
        @NotBlank @Size(max = 100) String nombreConductor,
        @Size(max = 12) String rutConductor,
        @Size(max = 30) String selloRecibido,
        @NotNull @DecimalMin("0.00") BigDecimal pesoRecibidoKg,
        @NotBlank @Pattern(regexp = "VERIFICADO|DOCUMENTAL") String tipoPeso,
        @Min(1) int bultosRecibidos,
        @Size(max = 1000) String observaciones,
        Instant fechaHoraEvento,
        @NotEmpty List<@Valid UnidadSolicitud> unidades) {

    public record UnidadSolicitud(
            @NotBlank @Size(max = 200) String descripcion,
            @NotBlank @Pattern(regexp = "PALLET|CAJA|BULTO") String tipo,
            @Min(1) int bultos,
            @NotNull @DecimalMin("0.00") BigDecimal pesoKg,
            @DecimalMin("0.000") BigDecimal volumenM3,
            @Pattern(regexp = "SIN_DANOS|DANADO") String estadoFisico,
            @Size(max = 60) String codigoExterno) {
    }
}
