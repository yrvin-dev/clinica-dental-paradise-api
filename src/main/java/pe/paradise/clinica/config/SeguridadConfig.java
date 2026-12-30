package pe.paradise.clinica.config;

import static org.springframework.http.HttpMethod.*;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Permisos por rol a nivel de URL. Los permisos por sede (la recepción solo ve sus sedes)
 * y por dueño (el odontólogo solo ve sus citas) se revisan en los servicios con UsuarioActual.
 */
@Configuration
public class SeguridadConfig {

    @Bean
    SecurityFilterChain filtros(HttpSecurity http, JwtAuthenticationConverter conversor) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())   // API sin cookies: el token va en la cabecera Authorization
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .oauth2ResourceServer(o -> o.jwt(jwt -> jwt.jwtAuthenticationConverter(conversor)))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(POST, "/api/auth/login").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**", "/actuator/health").permitAll()
                        .requestMatchers("/api/usuarios/yo").authenticated()
                        .requestMatchers("/api/usuarios/**").hasRole("ADMIN")
                        .requestMatchers(GET, "/api/sedes/**", "/api/odontologos/**", "/api/bloqueos/**", "/api/tratamientos/**").authenticated()
                        .requestMatchers("/api/sedes/**", "/api/odontologos/**", "/api/horarios/**", "/api/bloqueos/**", "/api/tratamientos/**").hasRole("ADMIN")
                        .requestMatchers(GET, "/api/pacientes/**").hasAnyRole("ADMIN", "RECEPCION", "ODONTOLOGO")
                        .requestMatchers("/api/pacientes/**").hasAnyRole("ADMIN", "RECEPCION")
                        .requestMatchers(GET, "/api/citas/**").authenticated()
                        .requestMatchers(PATCH, "/api/citas/*/estado").authenticated()   // el odontólogo marca sus citas
                        .requestMatchers("/api/citas/**").hasAnyRole("ADMIN", "RECEPCION")
                        .requestMatchers("/api/presupuestos/**").hasAnyRole("ADMIN", "RECEPCION", "ODONTOLOGO")
                        .anyRequest().denyAll())
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
