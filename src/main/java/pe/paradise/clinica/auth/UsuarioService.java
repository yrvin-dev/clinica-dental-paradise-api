package pe.paradise.clinica.auth;

import java.util.List;
import java.util.Set;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.paradise.clinica.auth.AuthDtos.*;
import pe.paradise.clinica.comun.NoEncontradoException;
import pe.paradise.clinica.comun.ReglaNegocioException;

@Service
@Transactional
public class UsuarioService {

    private final JdbcClient jdbc;
    private final PasswordEncoder encoder;

    public UsuarioService(JdbcClient jdbc, PasswordEncoder encoder) {
        this.jdbc = jdbc;
        this.encoder = encoder;
    }

    public UsuarioResponse crear(UsuarioRequest r) {
        Set<Long> sedes = r.sedeIds() == null ? Set.of() : r.sedeIds();
        if ("RECEPCION".equals(r.rol()) && sedes.isEmpty()) {
            throw new ReglaNegocioException("Un usuario de recepción necesita al menos una sede.");
        }
        long id = jdbc.sql("INSERT INTO usuario (email, password_hash, rol) VALUES (?, ?, ?) RETURNING id")
                .params(r.email().toLowerCase().trim(), encoder.encode(r.password()), r.rol())
                .query(Long.class).single();
        asignar(id, sedes);
        return obtener(id);
    }

    /** Reemplaza las sedes del usuario (sirve también para odontólogos). */
    public UsuarioResponse cambiarSedes(long id, Set<Long> sedes) {
        obtener(id);
        jdbc.sql("DELETE FROM usuario_sede WHERE usuario_id = ?").param(id).update();
        asignar(id, sedes);
        return obtener(id);
    }

    public void desactivar(long id) {
        if (jdbc.sql("UPDATE usuario SET activo = FALSE WHERE id = ?").param(id).update() == 0) {
            throw new NoEncontradoException("No existe el usuario " + id + ".");
        }
    }

    @Transactional(readOnly = true)
    public UsuarioResponse obtener(long id) {
        record Fila(Long id, String email, String rol, boolean activo) { }
        Fila u = jdbc.sql("SELECT id, email, rol, activo FROM usuario WHERE id = ?").param(id)
                .query(Fila.class).optional()
                .orElseThrow(() -> new NoEncontradoException("No existe el usuario " + id + "."));
        List<Long> sedes = jdbc.sql("SELECT sede_id FROM usuario_sede WHERE usuario_id = ? ORDER BY sede_id")
                .param(id).query(Long.class).list();
        return new UsuarioResponse(u.id(), u.email(), u.rol(), u.activo(), sedes);
    }

    private void asignar(long usuarioId, Set<Long> sedes) {
        for (Long sede : sedes) {
            jdbc.sql("INSERT INTO usuario_sede (usuario_id, sede_id) VALUES (?, ?)").params(usuarioId, sede).update();
        }
    }
}
