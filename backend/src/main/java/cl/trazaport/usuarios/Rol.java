package cl.trazaport.usuarios;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "roles")
public class Rol {

    @Id
    private Short id;

    @Column(name = "codigo", nullable = false, length = 30)
    private String codigo;

    protected Rol() {}

    public Rol(Short id, String codigo) {
        this.id = id;
        this.codigo = codigo;
    }

    public Short getId() { return id; }
    public String getCodigo() { return codigo; }
}
