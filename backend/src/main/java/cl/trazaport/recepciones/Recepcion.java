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
@Table(name = "recepciones")
public class Recepcion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "documento_id")
    private UUID documentoId;

    @Column(name = "contenedor_id")
    private UUID contenedorId;

    @Column(name = "usuario_id", nullable = false)
    private UUID usuarioId;

    @Column(name = "patente_camion", nullable = false, length = 10)
    private String patenteCamion;

    @Column(name = "nombre_conductor", nullable = false, length = 100)
    private String nombreConductor;

    @Column(name = "rut_conductor", length = 12)
    private String rutConductor;

    @Column(name = "sello_recibido", length = 30)
    private String selloRecibido;

    @Column(name = "peso_recibido_kg", nullable = false, precision = 12, scale = 2)
    private BigDecimal pesoRecibidoKg;

    @Column(name = "tipo_peso", nullable = false, length = 10)
    private String tipoPeso;

    @Column(name = "bultos_recibidos", nullable = false)
    private int bultosRecibidos;

    @Column(name = "observaciones_embalaje")
    private String observacionesEmbalaje;

    @Column(name = "estado", nullable = false, length = 20)
    private String estado;

    @Column(name = "origen", nullable = false, length = 10)
    private String origen;

    @Column(name = "fecha_hora_evento", nullable = false)
    private Instant fechaHoraEvento;

    @Column(name = "fecha_hora_registro", nullable = false, insertable = false, updatable = false)
    private Instant fechaHoraRegistro;

    @Column(name = "idempotency_key", length = 60)
    private String idempotencyKey;

    public UUID getId() { return id; }
    public UUID getDocumentoId() { return documentoId; }
    public UUID getContenedorId() { return contenedorId; }
    public UUID getUsuarioId() { return usuarioId; }
    public String getPatenteCamion() { return patenteCamion; }
    public String getNombreConductor() { return nombreConductor; }
    public String getRutConductor() { return rutConductor; }
    public String getSelloRecibido() { return selloRecibido; }
    public BigDecimal getPesoRecibidoKg() { return pesoRecibidoKg; }
    public String getTipoPeso() { return tipoPeso; }
    public int getBultosRecibidos() { return bultosRecibidos; }
    public String getObservacionesEmbalaje() { return observacionesEmbalaje; }
    public String getEstado() { return estado; }
    public String getOrigen() { return origen; }
    public Instant getFechaHoraEvento() { return fechaHoraEvento; }
    public Instant getFechaHoraRegistro() { return fechaHoraRegistro; }
    public String getIdempotencyKey() { return idempotencyKey; }

    public void setId(UUID v) { this.id = v; }
    public void setDocumentoId(UUID v) { this.documentoId = v; }
    public void setContenedorId(UUID v) { this.contenedorId = v; }
    public void setUsuarioId(UUID v) { this.usuarioId = v; }
    public void setPatenteCamion(String v) { this.patenteCamion = v; }
    public void setNombreConductor(String v) { this.nombreConductor = v; }
    public void setRutConductor(String v) { this.rutConductor = v; }
    public void setSelloRecibido(String v) { this.selloRecibido = v; }
    public void setPesoRecibidoKg(BigDecimal v) { this.pesoRecibidoKg = v; }
    public void setTipoPeso(String v) { this.tipoPeso = v; }
    public void setBultosRecibidos(int v) { this.bultosRecibidos = v; }
    public void setObservacionesEmbalaje(String v) { this.observacionesEmbalaje = v; }
    public void setEstado(String v) { this.estado = v; }
    public void setOrigen(String v) { this.origen = v; }
    public void setFechaHoraEvento(Instant v) { this.fechaHoraEvento = v; }
    public void setIdempotencyKey(String v) { this.idempotencyKey = v; }
}
