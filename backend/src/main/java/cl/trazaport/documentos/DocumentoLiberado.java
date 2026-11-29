package cl.trazaport.documentos;

import java.util.UUID;

/**
 * Evento de dominio: el documento quedó LIBERADO tras la doble confirmación (RN-12).
 * El inventario (épica 5) lo escucha para pasar las unidades del documento a LIBERADA.
 */
public record DocumentoLiberado(UUID documentoId) {}
