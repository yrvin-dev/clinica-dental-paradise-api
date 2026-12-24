package pe.paradise.clinica.agenda;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;

import jakarta.validation.constraints.*;

public final class AgendaDtos {

    private AgendaDtos() { }

    /** Turno semanal: diaSemana 1 = lunes … 7 = domingo. */
    public record HorarioRequest(
            @NotNull Long sedeId,
            @NotNull Long consultorioId,
            @NotNull @Min(value = 1, message = "1 = lunes … 7 = domingo") @Max(value = 7, message = "1 = lunes … 7 = domingo") Integer diaSemana,
            @NotNull LocalTime horaInicio,
            @NotNull LocalTime horaFin) {

        @AssertTrue(message = "la hora de fin debe ser posterior a la de inicio")
        public boolean isRangoValido() {
            return horaInicio == null || horaFin == null || horaInicio.isBefore(horaFin);
        }
    }

    public record HorarioResponse(Long id, Long odontologoId, Long sedeId, String sede, Long consultorioId, String consultorio,
                                  int diaSemana, LocalTime horaInicio, LocalTime horaFin) { }

    /**
     * Sin odontologoId bloquea a todos; sin sedeId bloquea todas las sedes (por ejemplo, un feriado).
     * Las fechas son hora local de la clínica.
     */
    public record BloqueoRequest(
            Long odontologoId,
            Long sedeId,
            @NotNull LocalDateTime inicio,
            @NotNull LocalDateTime fin,
            @NotBlank @Size(max = 150) String motivo) {

        @AssertTrue(message = "el fin debe ser posterior al inicio")
        public boolean isRangoValido() {
            return inicio == null || fin == null || inicio.isBefore(fin);
        }
    }

    public record BloqueoResponse(Long id, Long odontologoId, Long sedeId, OffsetDateTime inicio, OffsetDateTime fin, String motivo) { }

    public record Turno(OffsetDateTime inicio, OffsetDateTime fin, Long consultorioId, String consultorio) { }
}
