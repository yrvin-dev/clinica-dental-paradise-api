package pe.paradise.clinica.agenda;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.paradise.clinica.agenda.AgendaDtos.Turno;
import pe.paradise.clinica.comun.UsuarioActual;
import pe.paradise.clinica.odontologo.OdontologoService;
import pe.paradise.clinica.sede.SedeService;

/**
 * Turnos libres de un odontólogo en una sede y un día: recorre sus horarios cada 15 minutos y descarta
 * lo pasado y lo que choca con sus citas (en cualquier sede), con citas del consultorio o con bloqueos.
 */
@Service
@Transactional(readOnly = true)
public class DisponibilidadService {

    private static final int PASO_MINUTOS = 15;

    private record Horario(long consultorioId, String consultorio, LocalTime horaInicio, LocalTime horaFin) { }
    private record Ocupado(Long odontologoId, Long consultorioId, Long sedeId, OffsetDateTime inicio, OffsetDateTime fin) {
        boolean seCruza(OffsetDateTime desde, OffsetDateTime hasta) { return inicio.isBefore(hasta) && fin.isAfter(desde); }
    }

    private final JdbcClient jdbc;
    private final OdontologoService odontologos;
    private final SedeService sedes;
    private final UsuarioActual usuario;
    private final Clock reloj;
    private final ZoneId zona;

    public DisponibilidadService(JdbcClient jdbc, OdontologoService odontologos, SedeService sedes, UsuarioActual usuario,
                                 Clock reloj, @Value("${app.zona-horaria}") String zona) {
        this.jdbc = jdbc;
        this.odontologos = odontologos;
        this.sedes = sedes;
        this.usuario = usuario;
        this.reloj = reloj;
        this.zona = ZoneId.of(zona);
    }

    public List<Turno> turnosLibres(long odontologoId, long sedeId, LocalDate fecha, int duracionMinutos) {
        odontologos.buscar(odontologoId);
        sedes.obtener(sedeId);
        if (usuario.esOdontologo()) {
            if (usuario.odontologoId() != odontologoId) throw new AccessDeniedException("Solo puedes ver tu propia disponibilidad.");
        } else {
            usuario.exigirSede(sedeId);
        }

        List<Horario> horarios = jdbc.sql("""
                SELECT h.consultorio_id, k.nombre AS consultorio, h.hora_inicio, h.hora_fin
                FROM horario_odontologo h JOIN consultorio k ON k.id = h.consultorio_id
                WHERE h.odontologo_id = ? AND h.sede_id = ? AND h.dia_semana = ? AND k.activo
                ORDER BY h.hora_inicio
                """)
                .params(odontologoId, sedeId, fecha.getDayOfWeek().getValue())
                .query(Horario.class).list();
        if (horarios.isEmpty()) return List.of();

        OffsetDateTime inicioDia = fecha.atStartOfDay(zona).toOffsetDateTime();
        OffsetDateTime finDia = fecha.plusDays(1).atStartOfDay(zona).toOffsetDateTime();
        List<Ocupado> ocupados = new ArrayList<>(jdbc.sql("""
                SELECT odontologo_id, consultorio_id, sede_id, lower(rango) AS inicio, upper(rango) AS fin FROM cita
                WHERE estado NOT IN ('CANCELADA', 'NO_ASISTIO') AND rango && tstzrange(?, ?, '[)')
                  AND (odontologo_id = ? OR consultorio_id IN (SELECT consultorio_id FROM horario_odontologo WHERE odontologo_id = ?))
                """)
                .params(inicioDia, finDia, odontologoId, odontologoId).query(Ocupado.class).list());
        // los bloqueos que aplican cuentan como ocupado para todo (odontologoId y consultorioId nulos)
        ocupados.addAll(jdbc.sql("""
                SELECT NULL::bigint AS odontologo_id, NULL::bigint AS consultorio_id, sede_id, lower(rango) AS inicio, upper(rango) AS fin
                FROM bloqueo_agenda
                WHERE rango && tstzrange(?, ?, '[)') AND (odontologo_id IS NULL OR odontologo_id = ?) AND (sede_id IS NULL OR sede_id = ?)
                """)
                .params(inicioDia, finDia, odontologoId, sedeId).query(Ocupado.class).list());

        OffsetDateTime ahora = OffsetDateTime.now(reloj);
        List<Turno> libres = new ArrayList<>();
        for (Horario h : horarios) {
            OffsetDateTime finTurno = fecha.atTime(h.horaFin()).atZone(zona).toOffsetDateTime();
            for (OffsetDateTime t = fecha.atTime(h.horaInicio()).atZone(zona).toOffsetDateTime();
                 !t.plusMinutes(duracionMinutos).isAfter(finTurno);
                 t = t.plusMinutes(PASO_MINUTOS)) {
                OffsetDateTime desde = t, hasta = t.plusMinutes(duracionMinutos);
                boolean choca = ocupados.stream().anyMatch(o -> o.seCruza(desde, hasta) && (
                        o.odontologoId() == null                                  // bloqueo
                        || o.odontologoId() == odontologoId                       // el odontólogo ya tiene cita
                        || o.consultorioId() == h.consultorioId()));              // el consultorio está ocupado
                if (desde.isAfter(ahora) && !choca) libres.add(new Turno(desde, hasta, h.consultorioId(), h.consultorio()));
            }
        }
        return libres;
    }
}
