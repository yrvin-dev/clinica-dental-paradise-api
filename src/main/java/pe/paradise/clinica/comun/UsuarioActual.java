package pe.paradise.clinica.comun;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Quién hace la operación, leído del token JWT. Las sedes y la ficha de odontólogo se consultan
 * en la base en cada uso, así un cambio de sedes hecho por el administrador rige de inmediato.
 */
@Component
public class UsuarioActual {

    private final JdbcClient jdbc;

    public UsuarioActual(JdbcClient jdbc) { this.jdbc = jdbc; }

    public long id() { return Long.parseLong(jwt().getSubject()); }

    public String rol() { return jwt().getClaimAsString("rol"); }

    public boolean esAdmin() { return "ADMIN".equals(rol()); }

    public boolean esOdontologo() { return "ODONTOLOGO".equals(rol()); }

    public List<Long> sedes() {
        return jdbc.sql("""
                SELECT us.sede_id FROM usuario_sede us JOIN usuario u ON u.id = us.usuario_id
                WHERE us.usuario_id = ? AND u.activo
                """).param(id()).query(Long.class).list();
    }

    /** El ADMIN entra a todas las sedes; el resto solo a las suyas. */
    public void exigirSede(long sedeId) {
        if (!esAdmin() && !sedes().contains(sedeId)) {
            throw new AccessDeniedException("No tienes acceso a esa sede.");
        }
    }

    /** Ficha de odontólogo del usuario actual (solo para el rol ODONTOLOGO). */
    public long odontologoId() {
        return jdbc.sql("SELECT id FROM odontologo WHERE usuario_id = ?").param(id()).query(Long.class)
                .optional().orElseThrow(() -> new AccessDeniedException("Tu usuario no tiene ficha de odontólogo."));
    }

    private static Jwt jwt() {
        if (SecurityContextHolder.getContext().getAuthentication() != null
                && SecurityContextHolder.getContext().getAuthentication().getPrincipal() instanceof Jwt jwt) {
            return jwt;
        }
        throw new AccessDeniedException("Se requiere iniciar sesión.");
    }
}
