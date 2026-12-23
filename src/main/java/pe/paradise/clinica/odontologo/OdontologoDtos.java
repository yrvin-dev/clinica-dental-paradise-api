package pe.paradise.clinica.odontologo;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class OdontologoDtos {

    private OdontologoDtos() { }

    public record OdontologoRequest(
            @NotBlank @Email @Size(max = 150) String email,
            @NotBlank @Size(min = 10, max = 72, message = "la contraseña debe tener entre 10 y 72 caracteres") String password,
            @NotBlank @Size(max = 80) String nombres,
            @NotBlank @Size(max = 80) String apellidos,
            @NotBlank @Size(max = 20) String cop,
            @Size(max = 80) String especialidad,
            @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "usa un color hexadecimal, por ejemplo #5BC5F5") String colorAgenda) { }

    public record OdontologoResponse(Long id, String nombres, String apellidos, String cop, String especialidad, String colorAgenda) {
        static OdontologoResponse de(Odontologo o) {
            return new OdontologoResponse(o.getId(), o.getNombres(), o.getApellidos(), o.getCop(), o.getEspecialidad(), o.getColorAgenda());
        }
    }
}
