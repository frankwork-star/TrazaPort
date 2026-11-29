package cl.trazaport.incidencias;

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
@Table(name = "incidencias")
public class Incidencia {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "unidad_id")
    private UUID unidadId;

    @Column(name = "recepcion_id")
    private UUID recepcionId;

    @Column(name = "documento_id")
    private UUID documentoId;

    @Column(name = "tipo", nullable = false, length = 10)
    private String tipo;

    @Column(name = "bultos_diferencia")
    private Integer bultosDiferencia;

    @Column(name = "kilos_diferencia", precision = 12, scale = 2)
    private BigDecimal kilosDiferencia;

    @Column(name = "descripcion", nullable = false)
    private String descripcion;

    @Column(name = "estado", nullable = false, length = 16)
    private String estado = "ABIERTA";

    @Column(name = "detectada_por", nullable = false)
    private UUID detectadaPor;

    @Column(name = "creado_en", nullable = false, insertable = false, updatable = false)
    private Instant creadoEn;

    public UUID getId() { return id; }
    public UUID getUnidadId() { return unidadId; }
    public UUID getRecepcionId() { return recepcionId; }
    public UUID getDocumentoId() { return documentoId; }
    public String getTipo() { return tipo; }
    public Integer getBultosDiferencia() { return bultosDiferencia; }
    public BigDecimal getKilosDiferencia() { return kilosDiferencia; }
    public String getDescripcion() { return descripcion; }
    public String getEstado() { return estado; }
    public UUID getDetectadaPor() { return detectadaPor; }
    public Instant getCreadoEn() { return creadoEn; }

    public void setUnidadId(UUID v) { this.unidadId = v; }
    public void setRecepcionId(UUID v) { this.recepcionId = v; }
    public void setDocumentoId(UUID v) { this.documentoId = v; }
    public void setTipo(String v) { this.tipo = v; }
    public void setBultosDiferencia(Integer v) { this.bultosDiferencia = v; }
    public void setKilosDiferencia(BigDecimal v) { this.kilosDiferencia = v; }
    public void setDescripcion(String v) { this.descripcion = v; }
    public void setDetectadaPor(UUID v) { this.detectadaPor = v; }
}
