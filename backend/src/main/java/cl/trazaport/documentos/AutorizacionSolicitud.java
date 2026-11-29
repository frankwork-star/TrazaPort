package cl.trazaport.documentos;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AutorizacionSolicitud(@NotBlank @Size(max = 60) String ref, @NotNull LocalDate fecha) {}
