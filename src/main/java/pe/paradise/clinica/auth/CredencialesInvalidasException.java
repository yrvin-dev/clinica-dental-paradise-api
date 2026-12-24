package pe.paradise.clinica.auth;

public class CredencialesInvalidasException extends RuntimeException {
    public CredencialesInvalidasException() { super("Correo o contraseña incorrectos."); }
}
