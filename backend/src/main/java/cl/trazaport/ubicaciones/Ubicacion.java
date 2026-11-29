package cl.trazaport.ubicaciones;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "ubicaciones")
public class Ubicacion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "codigo", nullable = false, length = 20)
    private String codigo;

    @Column(name = "tipo_zona", nullable = false, length = 12)
    private String tipoZona;

    @Column(name = "zona", nullable = false, length = 6)
    private String zona;

    @Column(name = "fila", nullable = false)
    private short fila;

    @Column(name = "posicion", nullable = false)
    private short posicion;

    @Column(name = "nivel", nullable = false)
    private short nivel = 1;

    @Column(name = "capacidad", nullable = false)
    private short capacidad;

    @Column(name = "activa", nullable = false)
    private boolean activa = true;

    protected Ubicacion() {}

    public static Ubicacion nueva(String tipoZona, String zona, int fila, int posicion, int nivel, int capacidad) {
        Ubicacion u = new Ubicacion();
        u.definir(tipoZona, zona, fila, posicion, nivel, capacidad);
        return u;
    }

    /** Cambia los datos y recalcula el código ZONA-FILA-POSICIÓN-NIVEL (ej. B-04-12-02). */
    public void definir(String tipoZona, String zona, int fila, int posicion, int nivel, int capacidad) {
        this.tipoZona = tipoZona;
        this.zona = zona;
        this.fila = (short) fila;
        this.posicion = (short) posicion;
        this.nivel = (short) nivel;
        this.capacidad = (short) capacidad;
        this.codigo = construirCodigo(zona, fila, posicion, nivel);
    }

    public static String construirCodigo(String zona, int fila, int posicion, int nivel) {
        return "%s-%02d-%02d-%02d".formatted(zona, fila, posicion, nivel);
    }

    public UUID getId() { return id; }
    public String getCodigo() { return codigo; }
    public String getTipoZona() { return tipoZona; }
    public String getZona() { return zona; }
    public short getFila() { return fila; }
    public short getPosicion() { return posicion; }
    public short getNivel() { return nivel; }
    public short getCapacidad() { return capacidad; }
    public boolean isActiva() { return activa; }
    public void setActiva(boolean activa) { this.activa = activa; }
    public void setId(UUID id) { this.id = id; }
}
