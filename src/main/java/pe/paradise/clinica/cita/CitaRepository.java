package pe.paradise.clinica.cita;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import pe.paradise.clinica.cita.CitaDtos.CitaResponse;

/**
 * Citas con SQL directo: el horario es un tstzrange de PostgreSQL y las restricciones
 * EXCLUDE de la migración V1 son las que impiden los cruces, incluso con reservas simultáneas.
 */
@Repository
public class CitaRepository {

    private static final String SELECT = """
            SELECT c.id, c.estado, c.motivo, lower(c.rango) AS inicio, upper(c.rango) AS fin,
                   p.id AS paciente_id, p.nombres || ' ' || p.apellidos AS paciente,
                   o.id AS odontologo_id, o.nombres || ' ' || o.apellidos AS odontologo,
                   s.id AS sede_id, s.nombre AS sede,
                   k.id AS consultorio_id, k.nombre AS consultorio
            FROM cita c
            JOIN paciente p ON p.id = c.paciente_id
            JOIN odontologo o ON o.id = c.odontologo_id
            JOIN sede s ON s.id = c.sede_id
            JOIN consultorio k ON k.id = c.consultorio_id
            """;

    private final JdbcClient jdbc;
    private final ZoneId zona;

    public CitaRepository(JdbcClient jdbc, @Value("${app.zona-horaria}") String zona) {
        this.jdbc = jdbc;
        this.zona = ZoneId.of(zona);
    }

    public long insertar(long pacienteId, long odontologoId, long sedeId, long consultorioId,
                         OffsetDateTime inicio, OffsetDateTime fin, String motivo, long creadoPor) {
        return jdbc.sql("""
                INSERT INTO cita (paciente_id, odontologo_id, sede_id, consultorio_id, rango, motivo, creado_por)
                VALUES (?, ?, ?, ?, tstzrange(?, ?, '[)'), ?, ?) RETURNING id
                """)
                .params(pacienteId, odontologoId, sedeId, consultorioId, inicio, fin, motivo, creadoPor)
                .query(Long.class).single();
    }

    public void cambiarHorario(long id, OffsetDateTime inicio, OffsetDateTime fin) {
        jdbc.sql("UPDATE cita SET rango = tstzrange(?, ?, '[)') WHERE id = ?").params(inicio, fin, id).update();
    }

    public void cambiarEstado(long id, EstadoCita estado) {
        jdbc.sql("UPDATE cita SET estado = ? WHERE id = ?").params(estado.name(), id).update();
    }

    public Optional<CitaResponse> buscar(long id) {
        return jdbc.sql(SELECT + " WHERE c.id = ?").param(id).query(this::mapear).optional();
    }

    /** Citas de una sede que se cruzan con el intervalo [desde, hasta), opcionalmente de un odontólogo. */
    public List<CitaResponse> agenda(long sedeId, Long odontologoId, OffsetDateTime desde, OffsetDateTime hasta) {
        return jdbc.sql(SELECT + """
                 WHERE c.sede_id = :sede
                   AND c.rango && tstzrange(:desde, :hasta, '[)')
                   AND (CAST(:odontologo AS BIGINT) IS NULL OR c.odontologo_id = :odontologo)
                 ORDER BY lower(c.rango), o.apellidos
                """)
                .param("sede", sedeId).param("desde", desde).param("hasta", hasta).param("odontologo", odontologoId)
                .query(this::mapear).list();
    }

    private CitaResponse mapear(ResultSet rs, int fila) throws SQLException {
        return new CitaResponse(
                rs.getLong("id"),
                rs.getLong("paciente_id"), rs.getString("paciente"),
                rs.getLong("odontologo_id"), rs.getString("odontologo"),
                rs.getLong("sede_id"), rs.getString("sede"),
                rs.getLong("consultorio_id"), rs.getString("consultorio"),
                enZona(rs.getObject("inicio", OffsetDateTime.class)),
                enZona(rs.getObject("fin", OffsetDateTime.class)),
                EstadoCita.valueOf(rs.getString("estado")),
                rs.getString("motivo"));
    }

    private OffsetDateTime enZona(OffsetDateTime t) {
        return t.atZoneSameInstant(zona).toOffsetDateTime();
    }
}
