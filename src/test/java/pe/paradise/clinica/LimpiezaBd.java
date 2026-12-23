package pe.paradise.clinica;

import org.springframework.jdbc.core.JdbcTemplate;

/** Deja la base vacía entre tests, conservando el usuario técnico "sistema" de la migración V2. */
final class LimpiezaBd {

    private LimpiezaBd() { }

    static void limpiar(JdbcTemplate jdbc) {
        jdbc.execute("TRUNCATE sede, paciente, odontologo, tratamiento_catalogo, auditoria RESTART IDENTITY CASCADE");
        jdbc.update("DELETE FROM usuario WHERE email <> 'sistema@paradise.local'");
    }
}
