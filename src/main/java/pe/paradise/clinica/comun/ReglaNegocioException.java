package pe.paradise.clinica.comun;

/** Datos válidos en forma pero que rompen una regla de la clínica (responde 422). */
public class ReglaNegocioException extends RuntimeException {
    public ReglaNegocioException(String mensaje) { super(mensaje); }
}
