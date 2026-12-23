package pe.paradise.clinica.odontologo;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "odontologo")
public class Odontologo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(nullable = false, length = 80)
    private String nombres;

    @Column(nullable = false, length = 80)
    private String apellidos;

    @Column(nullable = false, length = 20)
    private String cop;

    @Column(length = 80)
    private String especialidad;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "color_agenda", nullable = false, length = 7)
    private String colorAgenda;

    protected Odontologo() { }

    public Odontologo(Long usuarioId, String nombres, String apellidos, String cop, String especialidad, String colorAgenda) {
        this.usuarioId = usuarioId;
        this.nombres = nombres;
        this.apellidos = apellidos;
        this.cop = cop;
        this.especialidad = especialidad;
        this.colorAgenda = colorAgenda;
    }

    public Long getId() { return id; }
    public Long getUsuarioId() { return usuarioId; }
    public String getNombres() { return nombres; }
    public String getApellidos() { return apellidos; }
    public String getCop() { return cop; }
    public String getEspecialidad() { return especialidad; }
    public String getColorAgenda() { return colorAgenda; }
}
