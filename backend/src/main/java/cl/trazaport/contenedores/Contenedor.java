package cl.trazaport.contenedores;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "contenedores")
public class Contenedor {

    public static final String ESPERADO = "ESPERADO";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "numero", nullable = false, length = 11)
    private String numero;

    @Column(name = "tipo_tamano", length = 10)
    private String tipoTamano;

    @Column(name = "documento_id", nullable = false)
    private UUID documentoId;

    @Column(name = "sello", length = 30)
    private String sello;

    @Column(name = "estado", nullable = false, length = 15)
    private String estado = ESPERADO;

    @Column(name = "creado_en", nullable = false, insertable = false, updatable = false)
    private Instant creadoEn;

    protected Contenedor() {}

    public static Contenedor nuevo() { return new Contenedor(); }

    public UUID getId() { return id; }
    public String getNumero() { return numero; }
    public String getTipoTamano() { return tipoTamano; }
    public UUID getDocumentoId() { return documentoId; }
    public String getSello() { return sello; }
    public String getEstado() { return estado; }
    public Instant getCreadoEn() { return creadoEn; }

    public void setId(UUID id) { this.id = id; }
    public void setNumero(String numero) { this.numero = numero; }
    public void setTipoTamano(String tipoTamano) { this.tipoTamano = tipoTamano; }
    public void setDocumentoId(UUID documentoId) { this.documentoId = documentoId; }
    public void setSello(String sello) { this.sello = sello; }
    public void setEstado(String estado) { this.estado = estado; }
}
