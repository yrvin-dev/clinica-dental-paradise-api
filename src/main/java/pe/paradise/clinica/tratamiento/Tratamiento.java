package pe.paradise.clinica.tratamiento;

import java.math.BigDecimal;
import java.math.RoundingMode;

import jakarta.persistence.*;

/** Tratamiento del catálogo. Su precio es el de referencia: cada presupuesto guarda el suyo. */
@Entity
@Table(name = "tratamiento_catalogo")
public class Tratamiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(name = "precio_base", nullable = false, precision = 10, scale = 2)
    private BigDecimal precioBase;

    @Column(name = "sesiones_estimadas", nullable = false)
    private short sesionesEstimadas;

    @Column(nullable = false)
    private boolean activo = true;

    protected Tratamiento() { }

    public Tratamiento(String nombre, BigDecimal precioBase, int sesionesEstimadas) {
        actualizar(nombre, precioBase, sesionesEstimadas);
    }

    public void actualizar(String nombre, BigDecimal precioBase, int sesionesEstimadas) {
        this.nombre = nombre;
        this.precioBase = precioBase.setScale(2, RoundingMode.UNNECESSARY);   // la API ya rechaza más de 2 decimales
        this.sesionesEstimadas = (short) sesionesEstimadas;
    }

    public void desactivar() { this.activo = false; }

    public Long getId() { return id; }
    public String getNombre() { return nombre; }
    public BigDecimal getPrecioBase() { return precioBase; }
    public int getSesionesEstimadas() { return sesionesEstimadas; }
    public boolean isActivo() { return activo; }
}
