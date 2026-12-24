package pe.paradise.clinica.auth;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import jakarta.validation.constraints.*;

public final class AuthDtos {

    private AuthDtos() { }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) { }

    public record LoginResponse(String token, String tipo, Instant expiraEn, String rol) { }

    public record UsuarioRequest(
            @NotBlank @Email @Size(max = 150) String email,
            @NotBlank @Size(min = 10, max = 72, message = "la contraseña debe tener entre 10 y 72 caracteres") String password,
            @NotNull @Pattern(regexp = "ADMIN|RECEPCION", message = "usa ADMIN o RECEPCION (los odontólogos se crean en /api/odontologos)") String rol,
            Set<Long> sedeIds) { }

    public record SedesRequest(@NotNull Set<Long> sedeIds) { }

    public record UsuarioResponse(Long id, String email, String rol, boolean activo, List<Long> sedeIds) { }
}
