package pe.paradise.clinica.paciente;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import jakarta.persistence.*;

/** Alergias y antecedentes (columnas *_cifrado) se mapearán cuando exista el servicio de cifrado. */
@Entity
@Table(name = "paciente")
public class Paciente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tipo_doc", nullable = false, length = 3)
    private String tipoDoc;

    @Column(name = "num_doc", nullable = false, length = 15)
    private String numDoc;

    @Column(nullable = false, length = 80)
    private String nombres;

    @Column(nullable = false, length = 80)
    private String apellidos;

    @Column(name = "fecha_nacimiento")
    private LocalDate fechaNacimiento;

    @Column(length = 20)
    private String telefono;

    @Column(length = 150)
    private String email;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "creado_en", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime creadoEn;

    protected Paciente() { }

    public Paciente(String tipoDoc, String numDoc, String nombres, String apellidos, LocalDate fechaNacimiento, String telefono, String email) {
        this.tipoDoc = tipoDoc;
        this.numDoc = numDoc;
        actualizar(nombres, apellidos, fechaNacimiento, telefono, email);
    }

    public void actualizar(String nombres, String apellidos, LocalDate fechaNacimiento, String telefono, String email) {
        this.nombres = nombres;
        this.apellidos = apellidos;
        this.fechaNacimiento = fechaNacimiento;
        this.telefono = telefono;
        this.email = email;
    }

    public void desactivar() { this.activo = false; }

    public Long getId() { return id; }
    public String getTipoDoc() { return tipoDoc; }
    public String getNumDoc() { return numDoc; }
    public String getNombres() { return nombres; }
    public String getApellidos() { return apellidos; }
    public LocalDate getFechaNacimiento() { return fechaNacimiento; }
    public String getTelefono() { return telefono; }
    public String getEmail() { return email; }
    public boolean isActivo() { return activo; }
}
