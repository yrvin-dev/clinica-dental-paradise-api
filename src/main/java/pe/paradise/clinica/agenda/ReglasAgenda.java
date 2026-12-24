package pe.paradise.clinica.agenda;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import pe.paradise.clinica.comun.ReglaNegocioException;

/** Reglas que debe cumplir una cita antes de guardarse: dentro del turno del odontólogo y fuera de bloqueos. */
@Component
public class ReglasAgenda {

    private final JdbcClient jdbc;
    private final ZoneId zona;

    public ReglasAgenda(JdbcClient jdbc, @Value("${app.zona-horaria}") String zona) {
        this.jdbc = jdbc;
        this.zona = ZoneId.of(zona);
    }

    public void verificar(long odontologoId, long sedeId, OffsetDateTime inicio, OffsetDateTime fin) {
        ZonedDateTime desde = inicio.atZoneSameInstant(zona);
        ZonedDateTime hasta = fin.atZoneSameInstant(zona);

        boolean enTurno = desde.toLocalDate().equals(hasta.toLocalDate()) && jdbc.sql("""
                SELECT EXISTS (
                    SELECT 1 FROM horario_odontologo
                    WHERE odontologo_id = ? AND sede_id = ? AND dia_semana = ?
                      AND hora_inicio <= ? AND hora_fin >= ?)
                """)
                .params(odontologoId, sedeId, desde.getDayOfWeek().getValue(), desde.toLocalTime(), hasta.toLocalTime())
                .query(Boolean.class).single();
        if (!enTurno) throw new ReglaNegocioException("El odontólogo no atiende en esa sede en ese horario.");

        jdbc.sql("""
                SELECT motivo FROM bloqueo_agenda
                WHERE rango && tstzrange(?, ?, '[)')
                  AND (odontologo_id IS NULL OR odontologo_id = ?)
                  AND (sede_id IS NULL OR sede_id = ?)
                ORDER BY lower(rango) LIMIT 1
                """)
                .params(inicio, fin, odontologoId, sedeId)
                .query(String.class).optional()
                .ifPresent(motivo -> { throw new ReglaNegocioException("Horario bloqueado: " + motivo + "."); });
    }
}
