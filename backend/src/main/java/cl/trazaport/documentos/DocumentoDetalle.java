package cl.trazaport.documentos;

import java.math.BigDecimal;
import java.util.List;

import cl.trazaport.contenedores.ContenedorDto;

/** Documento con sus HOUSE, contenedores y lo que falta por declarar en los HOUSE. */
public record DocumentoDetalle(
        DocumentoDto documento,
        String padreNumero,
        List<DocumentoDto> hijos,
        List<ContenedorDto> contenedores,
        int bultosEnHijos,
        BigDecimal pesoEnHijosKg) {}
