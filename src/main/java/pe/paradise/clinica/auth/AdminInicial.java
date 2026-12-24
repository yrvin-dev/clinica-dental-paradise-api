package pe.paradise.clinica.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Crea el primer administrador al arrancar si no hay ningún ADMIN activo y se definieron
 * APP_ADMIN_EMAIL y APP_ADMIN_PASSWORD. Así ninguna contraseña queda en el código ni en las migraciones.
 */
@Component
public class AdminInicial implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInicial.class);

    private final JdbcClient jdbc;
    private final PasswordEncoder encoder;
    private final String email;
    private final String password;

    public AdminInicial(JdbcClient jdbc, PasswordEncoder encoder,
                        @Value("${app.admin.email}") String email, @Value("${app.admin.password}") String password) {
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        boolean hayAdmin = jdbc.sql("SELECT EXISTS (SELECT 1 FROM usuario WHERE rol = 'ADMIN' AND activo)")
                .query(Boolean.class).single();
        if (hayAdmin || email.isBlank() || password.isBlank()) return;
        if (password.length() < 10) throw new IllegalStateException("APP_ADMIN_PASSWORD debe tener al menos 10 caracteres.");
        jdbc.sql("INSERT INTO usuario (email, password_hash, rol) VALUES (?, ?, 'ADMIN')")
                .params(email.toLowerCase().trim(), encoder.encode(password)).update();
        log.info("Administrador inicial creado: {}", email);
    }
}
