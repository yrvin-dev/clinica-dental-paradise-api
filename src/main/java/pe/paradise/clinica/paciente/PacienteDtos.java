package pe.paradise.clinica.paciente;

import java.time.LocalDate;

import jakarta.validation.constraints.*;

public final class PacienteDtos {

    private PacienteDtos() { }

    public record PacienteRequest(
            @NotNull @Pattern(regexp = "DNI|CE|PAS", message = "usa DNI, CE o PAS") String tipoDoc,
            @NotBlank @Pattern(regexp = "^[0-9A-Za-z]{6,15}$", message = "documento inválido") String numDoc,
            @NotBlank @Size(max = 80) String nombres,
            @NotBlank @Size(max = 80) String apellidos,
            @Past LocalDate fechaNacimiento,
            @Pattern(regexp = "^[0-9+ ]{6,20}$", message = "teléfono inválido") String telefono,
            @Email @Size(max = 150) String email) {

        @AssertTrue(message = "el DNI debe tener 8 dígitos")
        public boolean isDniValido() {
            return !"DNI".equals(tipoDoc) || numDoc == null || numDoc.matches("\\d{8}");
        }
    }

    public record PacienteResponse(Long id, String tipoDoc, String numDoc, String nombres, String apellidos,
                                   LocalDate fechaNacimiento, String telefono, String email) {
        static PacienteResponse de(Paciente p) {
            return new PacienteResponse(p.getId(), p.getTipoDoc(), p.getNumDoc(), p.getNombres(), p.getApellidos(),
                    p.getFechaNacimiento(), p.getTelefono(), p.getEmail());
        }
    }
}
