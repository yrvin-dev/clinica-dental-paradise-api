package pe.paradise.clinica.presupuesto;

import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.paradise.clinica.comun.NoEncontradoException;
import pe.paradise.clinica.comun.ReglaNegocioException;
import pe.paradise.clinica.comun.UsuarioActual;
import pe.paradise.clinica.odontologo.OdontologoService;
import pe.paradise.clinica.paciente.PacienteService;
import pe.paradise.clinica.presupuesto.PresupuestoDtos.*;
import pe.paradise.clinica.sede.SedeService;
import pe.paradise.clinica.tratamiento.TratamientoService;

@Service
@Transactional
public class PresupuestoService {

    private final PresupuestoRepository presupuestos;
    private final PacienteService pacientes;
    private final OdontologoService odontologos;
    private final SedeService sedes;
    private final TratamientoService tratamientos;
    private final UsuarioActual usuario;

    public PresupuestoService(PresupuestoRepository presupuestos, PacienteService pacientes, OdontologoService odontologos,
                              SedeService sedes, TratamientoService tratamientos, UsuarioActual usuario) {
        this.presupuestos = presupuestos;
        this.pacientes = pacientes;
        this.odontologos = odontologos;
        this.sedes = sedes;
        this.tratamientos = tratamientos;
        this.usuario = usuario;
    }

    public PresupuestoResponse crear(PresupuestoRequest r) {
        long odontologoId = odontologoDelPresupuesto(r.odontologoId());
        if (!usuario.esOdontologo()) usuario.exigirSede(r.sedeId());
        pacientes.activo(r.pacienteId());
        odontologos.buscar(odontologoId);
        if (!sedes.obtener(r.sedeId()).activo()) throw new ReglaNegocioException("La sede está desactivada.");
        if (!presupuestos.atiendeEnSede(odontologoId, r.sedeId())) {
            throw new ReglaNegocioException("El odontólogo no tiene turnos en esa sede.");
        }
        long id = presupuestos.insertar(r.pacienteId(), odontologoId, r.sedeId());
        r.items().forEach(i -> insertarItem(id, i));
        return obtener(id);
    }

    public PresupuestoResponse agregarItem(long id, ItemRequest r) {
        exigirBorrador(id);
        insertarItem(id, r);
        return obtener(id);
    }

    public PresupuestoResponse quitarItem(long id, long itemId) {
        exigirBorrador(id);
        if (!presupuestos.quitarItem(id, itemId)) {
            throw new NoEncontradoException("El presupuesto " + id + " no tiene el ítem " + itemId + ".");
        }
        return obtener(id);
    }

    public PresupuestoResponse cambiarEstado(long id, EstadoPresupuesto nuevo) {
        visible(id);
        EstadoPresupuesto actual = presupuestos.bloquear(id);
        if (!actual.puedePasarA(nuevo)) {
            throw new ReglaNegocioException("Un presupuesto " + actual + " no puede pasar a " + nuevo + ".");
        }
        if (nuevo == EstadoPresupuesto.ACEPTADO && presupuestos.items(id).isEmpty()) {
            throw new ReglaNegocioException("No se puede aceptar un presupuesto sin ítems.");
        }
        presupuestos.cambiarEstado(id, nuevo);
        return obtener(id);
    }

    @Transactional(readOnly = true)
    public PresupuestoResponse obtener(long id) {
        return PresupuestoResponse.de(visible(id), presupuestos.items(id));
    }

    /** Presupuestos de un paciente que el usuario puede ver, del más reciente al más antiguo. */
    @Transactional(readOnly = true)
    public List<PresupuestoResumen> dePaciente(long pacienteId) {
        pacientes.obtener(pacienteId);
        List<PresupuestoResumen> todos = presupuestos.dePaciente(pacienteId);
        if (usuario.esAdmin()) return todos;
        if (usuario.esOdontologo()) {
            long propio = usuario.odontologoId();
            return todos.stream().filter(p -> p.odontologoId() == propio).toList();
        }
        List<Long> misSedes = usuario.sedes();
        return todos.stream().filter(p -> misSedes.contains(p.sedeId())).toList();
    }

    /** Lo ve el admin, la recepción de su sede o el odontólogo que lo hizo. */
    private PresupuestoResumen visible(long id) {
        PresupuestoResumen p = presupuestos.buscar(id)
                .orElseThrow(() -> new NoEncontradoException("No existe el presupuesto " + id + "."));
        if (usuario.esOdontologo()) {
            if (p.odontologoId() != usuario.odontologoId()) throw new AccessDeniedException("Ese presupuesto no es tuyo.");
        } else {
            usuario.exigirSede(p.sedeId());
        }
        return p;
    }

    /** Bloquea el presupuesto, para que nadie lo acepte mientras se cambian sus ítems. */
    private void exigirBorrador(long id) {
        visible(id);
        EstadoPresupuesto estado = presupuestos.bloquear(id);
        if (estado != EstadoPresupuesto.BORRADOR) {
            throw new ReglaNegocioException("No se pueden cambiar los ítems de un presupuesto " + estado + ".");
        }
    }

    private void insertarItem(long presupuestoId, ItemRequest r) {
        // el precio se copia: si el catálogo cambia después, este presupuesto no
        presupuestos.insertarItem(presupuestoId, r.tratamientoId(), r.piezaDental(),
                tratamientos.activo(r.tratamientoId()).getPrecioBase());
    }

    private long odontologoDelPresupuesto(Long pedido) {
        if (usuario.esOdontologo()) {
            long propio = usuario.odontologoId();
            if (pedido != null && pedido != propio) {
                throw new AccessDeniedException("Solo puedes crear presupuestos a tu nombre.");
            }
            return propio;
        }
        if (pedido == null) throw new ReglaNegocioException("Indica el odontólogo del presupuesto.");
        return pedido;
    }
}
