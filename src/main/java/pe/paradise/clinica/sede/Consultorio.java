package pe.paradise.clinica.sede;

import jakarta.persistence.*;

@Entity
@Table(name = "consultorio")
public class Consultorio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sede_id", nullable = false)
    private Long sedeId;

    @Column(nullable = false, length = 60)
    private String nombre;

    @Column(nullable = false)
    private boolean activo = true;

    protected Consultorio() { }

    public Consultorio(Long sedeId, String nombre) {
        this.sedeId = sedeId;
        this.nombre = nombre;
    }

    public void desactivar() { this.activo = false; }

    public Long getId() { return id; }
    public Long getSedeId() { return sedeId; }
    public String getNombre() { return nombre; }
    public boolean isActivo() { return activo; }
}
