package cl.trazaport.documentos;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record DocumentoDto(
        UUID id,
        String numero,
        String tipo,
        UUID documentoPadreId,
        UUID clienteId,
        String clienteNombre,
        UUID agenteId,
        String manifiesto,
        String naviera,
        String naveViaje,
        String tipoOperacion,
        int bultosDeclarados,
        BigDecimal pesoDeclaradoKg,
        BigDecimal volumenDeclaradoM3,
        BigDecimal valorCifUsd,
        String estadoAduanero,
        String autorizacionRef,
        LocalDate autorizacionFecha,
        UUID autorizacionRegistradaPor,
        UUID autorizacionConfirmadaPor,
        LocalDate fechaArriboEstimada,
        Instant creadoEn) {

    public static DocumentoDto de(Documento d, String clienteNombre) {
        return new DocumentoDto(d.getId(), d.getNumero(), d.getTipo(), d.getDocumentoPadreId(), d.getClienteId(),
                clienteNombre, d.getAgenteId(), d.getManifiesto(), d.getNaviera(), d.getNaveViaje(),
                d.getTipoOperacion(), d.getBultosDeclarados(), d.getPesoDeclaradoKg(), d.getVolumenDeclaradoM3(),
                d.getValorCifUsd(), d.getEstadoAduanero(), d.getAutorizacionRef(), d.getAutorizacionFecha(),
                d.getAutorizacionRegistradaPor(), d.getAutorizacionConfirmadaPor(), d.getFechaArriboEstimada(),
                d.getCreadoEn());
    }
}
