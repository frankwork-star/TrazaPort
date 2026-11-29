package cl.trazaport.documentos;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Alta atómica de un MASTER con sus HOUSE (cero HOUSE = BL único de un contenedor completo). */
public record ConsolidadoSolicitud(
        @NotNull @Valid DocumentoSolicitud master,
        @NotNull @Size(max = 50) List<@Valid HouseSolicitud> houses) {}
