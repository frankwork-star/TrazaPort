package cl.trazaport.despachos;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "despachos")
public class Despacho {

    public static final String SOLICITADO = "SOLICITADO";
    public static final String VALIDADO = "VALIDADO";
    public static final String BLOQUEADO = "BLOQUEADO";
    public static final String EJECUTADO = "EJECUTADO";
    public static final String CANCELADO = "CANCELADO";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "numero", nullable = false, updatable = false)
    private long numero;

    @Column(name = "cliente_id", nullable = false, updatable = false)
    private UUID clienteId;

    @Column(name = "estado", nullable = false, length = 12)
    private String estado = SOLICITADO;

    @Column(name = "documento_ref", length = 60)
    private String documentoRef;

    @Column(name = "motivos_bloqueo")
    private String motivosBloqueo;

    @Column(name = "solicitado_por", nullable = false, updatable = false)
    private UUID solicitadoPor;

    @Column(name = "validado_por")
    private UUID validadoPor;

    @Column(name = "ejecutado_por")
    private UUID ejecutadoPor;

    @Column(name = "patente_camion", length = 10)
    private String patenteCamion;

    @Column(name = "nombre_conductor", length = 100)
    private String nombreConductor;

    @Column(name = "rut_conductor", length = 12)
    private String rutConductor;

    @Column(name = "idempotency_key", length = 60, updatable = false)
    private String idempotencyKey;

    @Column(name = "creado_en", nullable = false, insertable = false, updatable = false)
    private Instant creadoEn;

    @Column(name = "validado_en")
    private Instant validadoEn;

    @Column(name = "ejecutado_en")
    private Instant ejecutadoEn;

    public UUID getId() { return id; }
    public long getNumero() { return numero; }
    public UUID getClienteId() { return clienteId; }
    public String getEstado() { return estado; }
    public String getDocumentoRef() { return documentoRef; }
    public String getMotivosBloqueo() { return motivosBloqueo; }
    public UUID getSolicitadoPor() { return solicitadoPor; }
    public UUID getValidadoPor() { return validadoPor; }
    public UUID getEjecutadoPor() { return ejecutadoPor; }
    public String getPatenteCamion() { return patenteCamion; }
    public String getNombreConductor() { return nombreConductor; }
    public String getRutConductor() { return rutConductor; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public Instant getCreadoEn() { return creadoEn; }
    public Instant getValidadoEn() { return validadoEn; }
    public Instant getEjecutadoEn() { return ejecutadoEn; }

    public void setId(UUID v) { this.id = v; }
    public void setNumero(long v) { this.numero = v; }
    public void setClienteId(UUID v) { this.clienteId = v; }
    public void setEstado(String v) { this.estado = v; }
    public void setDocumentoRef(String v) { this.documentoRef = v; }
    public void setMotivosBloqueo(String v) { this.motivosBloqueo = v; }
    public void setSolicitadoPor(UUID v) { this.solicitadoPor = v; }
    public void setValidadoPor(UUID v) { this.validadoPor = v; }
    public void setEjecutadoPor(UUID v) { this.ejecutadoPor = v; }
    public void setPatenteCamion(String v) { this.patenteCamion = v; }
    public void setNombreConductor(String v) { this.nombreConductor = v; }
    public void setRutConductor(String v) { this.rutConductor = v; }
    public void setIdempotencyKey(String v) { this.idempotencyKey = v; }
    public void setValidadoEn(Instant v) { this.validadoEn = v; }
    public void setEjecutadoEn(Instant v) { this.ejecutadoEn = v; }
}
