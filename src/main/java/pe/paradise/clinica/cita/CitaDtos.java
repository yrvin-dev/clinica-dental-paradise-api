package pe.paradise.clinica.cita;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;

import jakarta.validation.constraints.*;

public final class CitaDtos {

    private CitaDtos() { }

    /** "inicio" es la hora local de la clínica (America/Lima), por ejemplo 2027-01-15T10:00. */
    public record CitaRequest(
            @NotNull Long pacienteId,
            @NotNull Long odontologoId,
            @NotNull Long sedeId,
            @NotNull Long consultorioId,
            @NotNull LocalDateTime inicio,
            @NotNull @Min(value = 10, message = "mínimo 10 minutos") @Max(value = 240, message = "máximo 4 horas") Integer duracionMinutos,
            @Size(max = 200) String motivo) { }

    public record ReprogramarRequest(
            @NotNull LocalDateTime inicio,
            @NotNull @Min(value = 10, message = "mínimo 10 minutos") @Max(value = 240, message = "máximo 4 horas") Integer duracionMinutos) { }

    public record EstadoRequest(@NotNull EstadoCita estado) { }

    public record CitaResponse(
            Long id,
            Long pacienteId, String paciente,
            Long odontologoId, String odontologo,
            Long sedeId, String sede,
            Long consultorioId, String consultorio,
            OffsetDateTime inicio, OffsetDateTime fin,
            EstadoCita estado, String motivo) { }
}
