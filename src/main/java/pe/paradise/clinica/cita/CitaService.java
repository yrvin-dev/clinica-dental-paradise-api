package pe.paradise.clinica.cita;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.paradise.clinica.agenda.ReglasAgenda;
import pe.paradise.clinica.cita.CitaDtos.*;
import pe.paradise.clinica.comun.NoEncontradoException;
import pe.paradise.clinica.comun.ReglaNegocioException;
import pe.paradise.clinica.comun.UsuarioActual;
import pe.paradise.clinica.odontologo.OdontologoService;
import pe.paradise.clinica.paciente.PacienteService;
import pe.paradise.clinica.sede.SedeService;

@Service
@Transactional
public class CitaService {

    private final CitaRepository citas;
    private final PacienteService pacientes;
    private final OdontologoService odontologos;
    private final SedeService sedes;
    private final UsuarioActual usuario;
    private final ReglasAgenda reglas;
    private final Clock reloj;
    private final ZoneId zona;

    public CitaService(CitaRepository citas, PacienteService pacientes, OdontologoService odontologos, SedeService sedes,
                       UsuarioActual usuario, ReglasAgenda reglas, Clock reloj, @Value("${app.zona-horaria}") String zona) {
        this.citas = citas;
        this.pacientes = pacientes;
        this.odontologos = odontologos;
        this.sedes = sedes;
        this.usuario = usuario;
        this.reglas = reglas;
        this.reloj = reloj;
        this.zona = ZoneId.of(zona);
    }

    public CitaResponse crear(CitaRequest r) {
        usuario.exigirSede(r.sedeId());
        pacientes.activo(r.pacienteId());
        odontologos.buscar(r.odontologoId());
        sedes.consultorioActivoDeSede(r.consultorioId(), r.sedeId());
        OffsetDateTime inicio = enFuturo(r.inicio());
        reglas.verificar(r.odontologoId(), r.sedeId(), inicio, inicio.plusMinutes(r.duracionMinutos()));
        // Si el horario choca, PostgreSQL rechaza el INSERT (EXCLUDE) y el manejador de errores responde 409
        long id = citas.insertar(r.pacienteId(), r.odontologoId(), r.sedeId(), r.consultorioId(),
                inicio, inicio.plusMinutes(r.duracionMinutos()), r.motivo(), usuario.id());
        return obtener(id);
    }

    public CitaResponse reprogramar(long id, ReprogramarRequest r) {
        CitaResponse actual = obtener(id);
        usuario.exigirSede(actual.sedeId());
        if (actual.estado().esFinal()) throw new ReglaNegocioException("No se puede reprogramar una cita " + actual.estado() + ".");
        OffsetDateTime inicio = enFuturo(r.inicio());
        reglas.verificar(actual.odontologoId(), actual.sedeId(), inicio, inicio.plusMinutes(r.duracionMinutos()));
        citas.cambiarHorario(id, inicio, inicio.plusMinutes(r.duracionMinutos()));
        return obtener(id);
    }

    public CitaResponse cambiarEstado(long id, EstadoCita nuevo) {
        CitaResponse actual = obtener(id);
        // el odontólogo solo registra cómo terminó su propia cita; recepción y admin hacen el resto
        if (usuario.esOdontologo() && nuevo != EstadoCita.ATENDIDA && nuevo != EstadoCita.NO_ASISTIO) {
            throw new AccessDeniedException("Como odontólogo solo puedes marcar una cita como ATENDIDA o NO_ASISTIO.");
        }
        if (!actual.estado().puedePasarA(nuevo)) {
            throw new ReglaNegocioException("Una cita " + actual.estado() + " no puede pasar a " + nuevo + ".");
        }
        citas.cambiarEstado(id, nuevo);
        return obtener(id);
    }

    /** Una cita solo la ve el admin, la recepción de su sede o el odontólogo que la atiende. */
    @Transactional(readOnly = true)
    public CitaResponse obtener(long id) {
        CitaResponse cita = citas.buscar(id).orElseThrow(() -> new NoEncontradoException("No existe la cita " + id + "."));
        if (usuario.esOdontologo()) {
            if (cita.odontologoId() != usuario.odontologoId()) throw new AccessDeniedException("Esa cita no es tuya.");
        } else {
            usuario.exigirSede(cita.sedeId());
        }
        return cita;
    }

    /** Agenda de un día en una sede (día según la hora de la clínica). */
    @Transactional(readOnly = true)
    public List<CitaResponse> agenda(long sedeId, LocalDate fecha, Long odontologoId) {
        sedes.obtener(sedeId);
        if (usuario.esOdontologo()) {
            odontologoId = usuario.odontologoId();   // el odontólogo solo ve su propia agenda, en cualquier sede
        } else {
            usuario.exigirSede(sedeId);
        }
        OffsetDateTime desde = fecha.atStartOfDay(zona).toOffsetDateTime();
        return citas.agenda(sedeId, odontologoId, desde, fecha.plusDays(1).atStartOfDay(zona).toOffsetDateTime());
    }

    private OffsetDateTime enFuturo(LocalDateTime local) {
        OffsetDateTime inicio = local.atZone(zona).toOffsetDateTime();
        if (!inicio.isAfter(OffsetDateTime.now(reloj))) throw new ReglaNegocioException("La cita debe ser en el futuro.");
        return inicio;
    }
}
