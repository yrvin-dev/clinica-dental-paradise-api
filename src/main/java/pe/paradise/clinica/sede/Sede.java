package pe.paradise.clinica.sede;

import java.time.OffsetDateTime;

import jakarta.persistence.*;

@Entity
@Table(name = "sede")
public class Sede {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(nullable = false, length = 200)
    private String direccion;

    @Column(nullable = false, length = 80)
    private String distrito;

    @Column(length = 20)
    private String telefono;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "creado_en", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime creadoEn;

    protected Sede() { }

    public Sede(String nombre, String direccion, String distrito, String telefono) {
        actualizar(nombre, direccion, distrito, telefono);
    }

    public void actualizar(String nombre, String direccion, String distrito, String telefono) {
        this.nombre = nombre;
        this.direccion = direccion;
        this.distrito = distrito;
        this.telefono = telefono;
    }

    public void desactivar() { this.activo = false; }

    public Long getId() { return id; }
    public String getNombre() { return nombre; }
    public String getDireccion() { return direccion; }
    public String getDistrito() { return distrito; }
    public String getTelefono() { return telefono; }
    public boolean isActivo() { return activo; }
}
