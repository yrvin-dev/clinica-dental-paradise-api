package pe.paradise.clinica.sede;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class SedeDtos {

    private SedeDtos() { }

    public record SedeRequest(
            @NotBlank @Size(max = 100) String nombre,
            @NotBlank @Size(max = 200) String direccion,
            @NotBlank @Size(max = 80) String distrito,
            @Pattern(regexp = "^[0-9+ ]{6,20}$", message = "teléfono inválido") String telefono) { }

    public record SedeResponse(Long id, String nombre, String direccion, String distrito, String telefono, boolean activo) {
        static SedeResponse de(Sede s) {
            return new SedeResponse(s.getId(), s.getNombre(), s.getDireccion(), s.getDistrito(), s.getTelefono(), s.isActivo());
        }
    }

    public record ConsultorioRequest(@NotBlank @Size(max = 60) String nombre) { }

    public record ConsultorioResponse(Long id, Long sedeId, String nombre, boolean activo) {
        static ConsultorioResponse de(Consultorio c) {
            return new ConsultorioResponse(c.getId(), c.getSedeId(), c.getNombre(), c.isActivo());
        }
    }
}
