package cl.trazaport.clientes;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "clientes")
public class Cliente {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "rut", nullable = false, length = 12)
    private String rut;

    @Column(name = "razon_social", nullable = false, length = 150)
    private String razonSocial;

    @Column(name = "tipo", nullable = false, length = 15)
    private String tipo;

    @Column(name = "email_contacto", length = 120)
    private String emailContacto;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "creado_en", nullable = false, insertable = false, updatable = false)
    private Instant creadoEn;

    protected Cliente() {}

    public UUID getId() { return id; }
    public String getRut() { return rut; }
    public String getRazonSocial() { return razonSocial; }
    public String getTipo() { return tipo; }
    public String getEmailContacto() { return emailContacto; }
    public boolean isActivo() { return activo; }
    public Instant getCreadoEn() { return creadoEn; }

    public void setId(UUID id) { this.id = id; }
    public void setRut(String rut) { this.rut = rut; }
    public void setRazonSocial(String razonSocial) { this.razonSocial = razonSocial; }
    public void setTipo(String tipo) { this.tipo = tipo; }
    public void setEmailContacto(String emailContacto) { this.emailContacto = emailContacto; }
    public void setActivo(boolean activo) { this.activo = activo; }

    public static Cliente nuevo() { return new Cliente(); }
}
