package pe.paradise.clinica.auth;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.paradise.clinica.auth.AuthDtos.*;

@Service
public class AuthService {

    private record Credencial(long id, String passwordHash, String rol, boolean activo) { }

    private final JdbcClient jdbc;
    private final PasswordEncoder encoder;
    private final JwtEncoder jwt;
    private final Clock reloj;
    private final long duracionHoras;
    /** Hash de relleno: si el correo no existe se compara igual, para no revelar qué correos existen por el tiempo de respuesta. */
    private final String hashRelleno;

    public AuthService(JdbcClient jdbc, PasswordEncoder encoder, JwtEncoder jwt, Clock reloj,
                       @Value("${app.jwt.duracion-horas}") long duracionHoras) {
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.jwt = jwt;
        this.reloj = reloj;
        this.duracionHoras = duracionHoras;
        this.hashRelleno = encoder.encode("relleno-para-tiempo-constante");
    }

    @Transactional
    public LoginResponse login(LoginRequest r, String ip) {
        Credencial c = jdbc.sql("SELECT id, password_hash, rol, activo FROM usuario WHERE email = ?")
                .param(r.email().toLowerCase().trim())
                .query((rs, n) -> new Credencial(rs.getLong("id"), rs.getString("password_hash"), rs.getString("rol"), rs.getBoolean("activo")))
                .optional().orElse(null);

        boolean claveOk = encoder.matches(r.password(), c == null ? hashRelleno : c.passwordHash());
        if (c == null || !c.activo() || !claveOk) throw new CredencialesInvalidasException();

        Instant ahora = Instant.now(reloj);
        Instant expira = ahora.plus(duracionHoras, ChronoUnit.HOURS);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("clinica-dental-paradise-api")
                .subject(String.valueOf(c.id()))
                .issuedAt(ahora)
                .expiresAt(expira)
                .claim("rol", c.rol())
                .build();
        String token = jwt.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        jdbc.sql("INSERT INTO auditoria (usuario_id, accion, entidad, entidad_id, ip) VALUES (?, 'LOGIN', 'usuario', ?, CAST(? AS INET))")
                .params(c.id(), c.id(), ip).update();
        return new LoginResponse(token, "Bearer", expira, c.rol());
    }
}
