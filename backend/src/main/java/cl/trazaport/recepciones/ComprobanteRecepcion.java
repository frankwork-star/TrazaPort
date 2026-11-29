package cl.trazaport.recepciones;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "comprobantes_recepcion")
public class ComprobanteRecepcion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "recepcion_id", nullable = false)
    private UUID recepcionId;

    @Column(name = "numero", nullable = false)
    private long numero;

    @Column(name = "version", nullable = false)
    private int version = 1;

    @Column(name = "tipo_peso", nullable = false, length = 10)
    private String tipoPeso;

    @Column(name = "peso_kg", nullable = false, precision = 12, scale = 2)
    private BigDecimal pesoKg;

    @Column(name = "bultos", nullable = false)
    private int bultos;

    @Column(name = "ref_autorizacion_aduana", length = 60)
    private String refAutorizacionAduana;

    @Column(name = "anulado", nullable = false)
    private boolean anulado;

    @Column(name = "fecha_emision", nullable = false, insertable = false, updatable = false)
    private Instant fechaEmision;

    public UUID getId() { return id; }
    public UUID getRecepcionId() { return recepcionId; }
    public long getNumero() { return numero; }
    public int getVersion() { return version; }
    public String getTipoPeso() { return tipoPeso; }
    public BigDecimal getPesoKg() { return pesoKg; }
    public int getBultos() { return bultos; }
    public String getRefAutorizacionAduana() { return refAutorizacionAduana; }
    public boolean isAnulado() { return anulado; }
    public Instant getFechaEmision() { return fechaEmision; }

    public void setId(UUID v) { this.id = v; }
    public void setRecepcionId(UUID v) { this.recepcionId = v; }
    public void setNumero(long v) { this.numero = v; }
    public void setVersion(int v) { this.version = v; }
    public void setTipoPeso(String v) { this.tipoPeso = v; }
    public void setPesoKg(BigDecimal v) { this.pesoKg = v; }
    public void setBultos(int v) { this.bultos = v; }
    public void setRefAutorizacionAduana(String v) { this.refAutorizacionAduana = v; }
}
