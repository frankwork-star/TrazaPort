package cl.trazaport.clientes;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cuerpo de POST y PUT. El RUT puede venir con puntos y guion: el servidor lo valida y normaliza. */
public record ClienteSolicitud(
        @NotBlank @Size(max = 14) String rut,
        @NotBlank @Size(max = 150) String razonSocial,
        @NotBlank @Size(max = 15) String tipo,
        @Email @Size(max = 120) String emailContacto) {}
