package pe.paradise.clinica.auth;

import java.net.URI;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import pe.paradise.clinica.auth.AuthDtos.*;
import pe.paradise.clinica.comun.UsuarioActual;

@Tag(name = "Acceso y usuarios")
@RestController
@RequestMapping("/api")
public class AuthController {

    private final AuthService auth;
    private final UsuarioService usuarios;
    private final UsuarioActual actual;

    public AuthController(AuthService auth, UsuarioService usuarios, UsuarioActual actual) {
        this.auth = auth;
        this.usuarios = usuarios;
        this.actual = actual;
    }

    @Operation(summary = "Iniciar sesión", description = "Devuelve un JWT válido por 8 horas. Úsalo como 'Authorization: Bearer <token>'.")
    @SecurityRequirements   // público
    @PostMapping("/auth/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest r, HttpServletRequest request) {
        return auth.login(r, request.getRemoteAddr());
    }

    @GetMapping("/usuarios/yo")
    public UsuarioResponse yo() { return usuarios.obtener(actual.id()); }

    @Operation(summary = "Crear usuario de recepción o administrador (solo ADMIN)")
    @PostMapping("/usuarios")
    public ResponseEntity<UsuarioResponse> crear(@Valid @RequestBody UsuarioRequest r) {
        UsuarioResponse creado = usuarios.crear(r);
        return ResponseEntity.created(URI.create("/api/usuarios/" + creado.id())).body(creado);
    }

    @GetMapping("/usuarios/{id}")
    public UsuarioResponse obtener(@PathVariable long id) { return usuarios.obtener(id); }

    @PutMapping("/usuarios/{id}/sedes")
    public UsuarioResponse cambiarSedes(@PathVariable long id, @Valid @RequestBody SedesRequest r) {
        return usuarios.cambiarSedes(id, r.sedeIds());
    }

    @DeleteMapping("/usuarios/{id}")
    public ResponseEntity<Void> desactivar(@PathVariable long id) {
        usuarios.desactivar(id);
        return ResponseEntity.noContent().build();
    }
}
