package cl.trazaport.inventario;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "unidades_logisticas")
public class UnidadLogistica {

    public static final String SIN_DANOS = "SIN_DANOS";
    public static final String DANADO = "DANADO";
    public static final String PENDIENTE = "PENDIENTE_DESTINACION";
    public static final String LIBERADA = "LIBERADA";
    public static final String RETENIDA = "RETENIDA";
    public static final String SOBRANTE = "SOBRANTE_SIN_DOCUMENTO";
    public static final String ALMACENADA = "ALMACENADA";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "codigo_corto", nullable = false, length = 8)
    private String codigoCorto;

    @Column(name = "codigo_externo", length = 60)
    private String codigoExterno;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "sscc", length = 18)
    private String sscc;

    @Column(name = "tipo", nullable = false, length = 10)
    private String tipo;

    @Column(name = "padre_id")
    private UUID padreId;

    @Column(name = "contenedor_id")
    private UUID contenedorId;

    @Column(name = "documento_id")
    private UUID documentoId;

    @Column(name = "cliente_id")
    private UUID clienteId;

    @Column(name = "recepcion_id", nullable = false)
    private UUID recepcionId;

    @Column(name = "comprobante_id")
    private UUID comprobanteId;

    @Column(name = "ubicacion_id")
    private UUID ubicacionId;

    @Column(name = "descripcion", nullable = false, length = 200)
    private String descripcion;

    @Column(name = "bultos", nullable = false)
    private int bultos;

    @Column(name = "peso_kg", nullable = false, precision = 12, scale = 2)
    private BigDecimal pesoKg;

    @Column(name = "volumen_m3", precision = 10, scale = 3)
    private BigDecimal volumenM3;

    @Column(name = "estado_fisico", nullable = false, length = 10)
    private String estadoFisico = SIN_DANOS;

    @Column(name = "estado_aduanero", nullable = false, length = 30)
    private String estadoAduanero = PENDIENTE;

    @Column(name = "estado_operativo", nullable = false, length = 15)
    private String estadoOperativo = ALMACENADA;

    @Column(name = "identificacion_debil", nullable = false)
    private boolean identificacionDebil;

    @Column(name = "fecha_recepcion", nullable = false)
    private LocalDate fechaRecepcion;

    @Column(name = "fecha_limite_deposito", nullable = false)
    private LocalDate fechaLimiteDeposito;

    @Version
    @Column(name = "version", nullable = false)
    private int version;

    public UUID getId() { return id; }
    public String getCodigoCorto() { return codigoCorto; }
    public String getCodigoExterno() { return codigoExterno; }
    public String getSscc() { return sscc; }
    public String getTipo() { return tipo; }
    public UUID getPadreId() { return padreId; }
    public UUID getContenedorId() { return contenedorId; }
    public UUID getDocumentoId() { return documentoId; }
    public UUID getClienteId() { return clienteId; }
    public UUID getRecepcionId() { return recepcionId; }
    public UUID getComprobanteId() { return comprobanteId; }
    public UUID getUbicacionId() { return ubicacionId; }
    public String getDescripcion() { return descripcion; }
    public int getBultos() { return bultos; }
    public BigDecimal getPesoKg() { return pesoKg; }
    public BigDecimal getVolumenM3() { return volumenM3; }
    public String getEstadoFisico() { return estadoFisico; }
    public String getEstadoAduanero() { return estadoAduanero; }
    public String getEstadoOperativo() { return estadoOperativo; }
    public boolean isIdentificacionDebil() { return identificacionDebil; }
    public LocalDate getFechaRecepcion() { return fechaRecepcion; }
    public LocalDate getFechaLimiteDeposito() { return fechaLimiteDeposito; }
    public int getVersion() { return version; }

    public void setId(UUID id) { this.id = id; }
    public void setCodigoCorto(String v) { this.codigoCorto = v; }
    public void setCodigoExterno(String v) { this.codigoExterno = v; }
    public void setSscc(String v) { this.sscc = v; }
    public void setTipo(String v) { this.tipo = v; }
    public void setPadreId(UUID v) { this.padreId = v; }
    public void setContenedorId(UUID v) { this.contenedorId = v; }
    public void setDocumentoId(UUID v) { this.documentoId = v; }
    public void setClienteId(UUID v) { this.clienteId = v; }
    public void setRecepcionId(UUID v) { this.recepcionId = v; }
    public void setComprobanteId(UUID v) { this.comprobanteId = v; }
    public void setUbicacionId(UUID v) { this.ubicacionId = v; }
    public void setDescripcion(String v) { this.descripcion = v; }
    public void setBultos(int v) { this.bultos = v; }
    public void setPesoKg(BigDecimal v) { this.pesoKg = v; }
    public void setVolumenM3(BigDecimal v) { this.volumenM3 = v; }
    public void setEstadoFisico(String v) { this.estadoFisico = v; }
    public void setEstadoAduanero(String v) { this.estadoAduanero = v; }
    public void setEstadoOperativo(String v) { this.estadoOperativo = v; }
    public void setIdentificacionDebil(boolean v) { this.identificacionDebil = v; }
    public void setFechaRecepcion(LocalDate v) { this.fechaRecepcion = v; }
    public void setFechaLimiteDeposito(LocalDate v) { this.fechaLimiteDeposito = v; }
}
