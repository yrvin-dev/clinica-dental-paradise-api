package pe.paradise.clinica.agenda;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.paradise.clinica.agenda.AgendaDtos.*;
import pe.paradise.clinica.comun.NoEncontradoException;
import pe.paradise.clinica.odontologo.OdontologoService;
import pe.paradise.clinica.sede.SedeService;

@Service
@Transactional
public class BloqueoService {

    private final JdbcClient jdbc;
    private final OdontologoService odontologos;
    private final SedeService sedes;
    private final ZoneId zona;

    public BloqueoService(JdbcClient jdbc, OdontologoService odontologos, SedeService sedes,
                          @Value("${app.zona-horaria}") String zona) {
        this.jdbc = jdbc;
        this.odontologos = odontologos;
        this.sedes = sedes;
        this.zona = ZoneId.of(zona);
    }

    public BloqueoResponse crear(BloqueoRequest r) {
        if (r.odontologoId() != null) odontologos.buscar(r.odontologoId());
        if (r.sedeId() != null) sedes.obtener(r.sedeId());
        long id = jdbc.sql("""
                INSERT INTO bloqueo_agenda (odontologo_id, sede_id, rango, motivo)
                VALUES (?, ?, tstzrange(?, ?, '[)'), ?) RETURNING id
                """)
                .params(r.odontologoId(), r.sedeId(), r.inicio().atZone(zona).toOffsetDateTime(),
                        r.fin().atZone(zona).toOffsetDateTime(), r.motivo())
                .query(Long.class).single();
        return buscar(id);
    }

    /** Bloqueos que tocan el periodo [desde, hasta] (fechas locales, ambas incluidas). */
    @Transactional(readOnly = true)
    public List<BloqueoResponse> listar(LocalDate desde, LocalDate hasta) {
        return jdbc.sql("""
                SELECT id, odontologo_id, sede_id, lower(rango) AS inicio, upper(rango) AS fin, motivo
                FROM bloqueo_agenda WHERE rango && tstzrange(?, ?, '[)') ORDER BY lower(rango)
                """)
                .params(desde.atStartOfDay(zona).toOffsetDateTime(), hasta.plusDays(1).atStartOfDay(zona).toOffsetDateTime())
                .query(this::mapear).list();
    }

    public void eliminar(long id) {
        if (jdbc.sql("DELETE FROM bloqueo_agenda WHERE id = ?").param(id).update() == 0) {
            throw new NoEncontradoException("No existe el bloqueo " + id + ".");
        }
    }

    private BloqueoResponse buscar(long id) {
        return jdbc.sql("SELECT id, odontologo_id, sede_id, lower(rango) AS inicio, upper(rango) AS fin, motivo FROM bloqueo_agenda WHERE id = ?")
                .param(id).query(this::mapear).single();
    }

    private BloqueoResponse mapear(ResultSet rs, int fila) throws SQLException {
        return new BloqueoResponse(rs.getLong("id"),
                (Long) rs.getObject("odontologo_id"), (Long) rs.getObject("sede_id"),
                rs.getObject("inicio", OffsetDateTime.class).atZoneSameInstant(zona).toOffsetDateTime(),
                rs.getObject("fin", OffsetDateTime.class).atZoneSameInstant(zona).toOffsetDateTime(),
                rs.getString("motivo"));
    }
}
