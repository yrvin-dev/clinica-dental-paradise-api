package pe.paradise.clinica.agenda;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.paradise.clinica.agenda.AgendaDtos.*;
import pe.paradise.clinica.comun.NoEncontradoException;
import pe.paradise.clinica.odontologo.OdontologoService;
import pe.paradise.clinica.sede.SedeService;

@Service
@Transactional
public class HorarioService {

    private static final String SELECT = """
            SELECT h.id, h.odontologo_id, h.sede_id, s.nombre AS sede, h.consultorio_id, k.nombre AS consultorio,
                   h.dia_semana, h.hora_inicio, h.hora_fin
            FROM horario_odontologo h
            JOIN sede s ON s.id = h.sede_id
            JOIN consultorio k ON k.id = h.consultorio_id
            """;

    private final JdbcClient jdbc;
    private final OdontologoService odontologos;
    private final SedeService sedes;

    public HorarioService(JdbcClient jdbc, OdontologoService odontologos, SedeService sedes) {
        this.jdbc = jdbc;
        this.odontologos = odontologos;
        this.sedes = sedes;
    }

    @Transactional(readOnly = true)
    public List<HorarioResponse> deOdontologo(long odontologoId) {
        odontologos.buscar(odontologoId);
        return jdbc.sql(SELECT + " WHERE h.odontologo_id = ? ORDER BY h.dia_semana, h.hora_inicio")
                .param(odontologoId).query(HorarioResponse.class).list();
    }

    /** Si se cruza con otro turno del odontólogo o del consultorio, PostgreSQL lo rechaza (V3) y se responde 409. */
    public HorarioResponse crear(long odontologoId, HorarioRequest r) {
        odontologos.buscar(odontologoId);
        sedes.consultorioActivoDeSede(r.consultorioId(), r.sedeId());
        long id = jdbc.sql("""
                INSERT INTO horario_odontologo (odontologo_id, sede_id, consultorio_id, dia_semana, hora_inicio, hora_fin)
                VALUES (?, ?, ?, ?, ?, ?) RETURNING id
                """)
                .params(odontologoId, r.sedeId(), r.consultorioId(), r.diaSemana(), r.horaInicio(), r.horaFin())
                .query(Long.class).single();
        return jdbc.sql(SELECT + " WHERE h.id = ?").param(id).query(HorarioResponse.class).single();
    }

    public void eliminar(long id) {
        if (jdbc.sql("DELETE FROM horario_odontologo WHERE id = ?").param(id).update() == 0) {
            throw new NoEncontradoException("No existe el horario " + id + ".");
        }
    }
}
