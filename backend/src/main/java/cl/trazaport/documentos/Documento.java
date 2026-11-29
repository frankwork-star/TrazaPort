package cl.trazaport.documentos;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "documentos_transporte")
public class Documento {

    public static final String MASTER = "MASTER";
    public static final String HOUSE = "HOUSE";
    public static final String PENDIENTE = "PENDIENTE_DESTINACION";
    public static final String LIBERADO = "LIBERADO";
    public static final String RETENIDO = "RETENIDO";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "numero", nullable = false, length = 30)
    private String numero;

    @Column(name = "tipo", nullable = false, length = 6, updatable = false)
    private String tipo;

    @Column(name = "documento_padre_id", updatable = false)
    private UUID documentoPadreId;

    @Column(name = "cliente_id", nullable = false)
    private UUID clienteId;

    @Column(name = "agente_id")
    private UUID agenteId;

    @Column(name = "manifiesto", length = 30)
    private String manifiesto;

    @Column(name = "naviera", length = 60)
    private String naviera;

    @Column(name = "nave_viaje", length = 60)
    private String naveViaje;

    @Column(name = "tipo_operacion", nullable = false, length = 12)
    private String tipoOperacion;

    @Column(name = "bultos_declarados", nullable = false)
    private int bultosDeclarados;

    @Column(name = "peso_declarado_kg", nullable = false, precision = 12, scale = 2)
    private BigDecimal pesoDeclaradoKg;

    @Column(name = "volumen_declarado_m3", precision = 10, scale = 3)
    private BigDecimal volumenDeclaradoM3;

    @Column(name = "valor_cif_usd", precision = 14, scale = 2)
    private BigDecimal valorCifUsd;

    @Column(name = "estado_aduanero", nullable = false, length = 25)
    private String estadoAduanero = PENDIENTE;

    @Column(name = "autorizacion_ref", length = 60)
    private String autorizacionRef;

    @Column(name = "autorizacion_fecha")
    private LocalDate autorizacionFecha;

    @Column(name = "autorizacion_registrada_por")
    private UUID autorizacionRegistradaPor;

    @Column(name = "autorizacion_confirmada_por")
    private UUID autorizacionConfirmadaPor;

    @Column(name = "fecha_arribo_estimada")
    private LocalDate fechaArriboEstimada;

    @Column(name = "creado_en", nullable = false, insertable = false, updatable = false)
    private Instant creadoEn;

    protected Documento() {}

    public static Documento nuevo(String tipo, UUID padreId) {
        Documento d = new Documento();
        d.tipo = tipo;
        d.documentoPadreId = padreId;
        return d;
    }

    public boolean esMaster() { return MASTER.equals(tipo); }

    public UUID getId() { return id; }
    public String getNumero() { return numero; }
    public String getTipo() { return tipo; }
    public UUID getDocumentoPadreId() { return documentoPadreId; }
    public UUID getClienteId() { return clienteId; }
    public UUID getAgenteId() { return agenteId; }
    public String getManifiesto() { return manifiesto; }
    public String getNaviera() { return naviera; }
    public String getNaveViaje() { return naveViaje; }
    public String getTipoOperacion() { return tipoOperacion; }
    public int getBultosDeclarados() { return bultosDeclarados; }
    public BigDecimal getPesoDeclaradoKg() { return pesoDeclaradoKg; }
    public BigDecimal getVolumenDeclaradoM3() { return volumenDeclaradoM3; }
    public BigDecimal getValorCifUsd() { return valorCifUsd; }
    public String getEstadoAduanero() { return estadoAduanero; }
    public String getAutorizacionRef() { return autorizacionRef; }
    public LocalDate getAutorizacionFecha() { return autorizacionFecha; }
    public UUID getAutorizacionRegistradaPor() { return autorizacionRegistradaPor; }
    public UUID getAutorizacionConfirmadaPor() { return autorizacionConfirmadaPor; }
    public LocalDate getFechaArriboEstimada() { return fechaArriboEstimada; }
    public Instant getCreadoEn() { return creadoEn; }

    public void setId(UUID id) { this.id = id; }
    public void setNumero(String numero) { this.numero = numero; }
    public void setClienteId(UUID clienteId) { this.clienteId = clienteId; }
    public void setAgenteId(UUID agenteId) { this.agenteId = agenteId; }
    public void setManifiesto(String manifiesto) { this.manifiesto = manifiesto; }
    public void setNaviera(String naviera) { this.naviera = naviera; }
    public void setNaveViaje(String naveViaje) { this.naveViaje = naveViaje; }
    public void setTipoOperacion(String tipoOperacion) { this.tipoOperacion = tipoOperacion; }
    public void setBultosDeclarados(int bultosDeclarados) { this.bultosDeclarados = bultosDeclarados; }
    public void setPesoDeclaradoKg(BigDecimal pesoDeclaradoKg) { this.pesoDeclaradoKg = pesoDeclaradoKg; }
    public void setVolumenDeclaradoM3(BigDecimal volumenDeclaradoM3) { this.volumenDeclaradoM3 = volumenDeclaradoM3; }
    public void setValorCifUsd(BigDecimal valorCifUsd) { this.valorCifUsd = valorCifUsd; }
    public void setEstadoAduanero(String estadoAduanero) { this.estadoAduanero = estadoAduanero; }
    public void setAutorizacionRef(String autorizacionRef) { this.autorizacionRef = autorizacionRef; }
    public void setAutorizacionFecha(LocalDate autorizacionFecha) { this.autorizacionFecha = autorizacionFecha; }
    public void setAutorizacionRegistradaPor(UUID u) { this.autorizacionRegistradaPor = u; }
    public void setAutorizacionConfirmadaPor(UUID u) { this.autorizacionConfirmadaPor = u; }
    public void setFechaArriboEstimada(LocalDate fechaArriboEstimada) { this.fechaArriboEstimada = fechaArriboEstimada; }
}
