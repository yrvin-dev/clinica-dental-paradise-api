package pe.paradise.clinica.comun;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Quién hace la operación. Mientras no exista el login devuelve el usuario técnico "sistema"
 * (migración V2); con JWT pasará a leer el usuario autenticado.
 */
@Component
public class UsuarioActual {

    private final JdbcClient jdbc;
    private Long sistemaId;

    public UsuarioActual(JdbcClient jdbc) { this.jdbc = jdbc; }

    public long id() {
        if (sistemaId == null) {
            sistemaId = jdbc.sql("SELECT id FROM usuario WHERE email = 'sistema@paradise.local'")
                    .query(Long.class).single();
        }
        return sistemaId;
    }
}
