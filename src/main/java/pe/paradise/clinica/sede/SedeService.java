package pe.paradise.clinica.sede;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.paradise.clinica.comun.NoEncontradoException;
import pe.paradise.clinica.comun.ReglaNegocioException;
import pe.paradise.clinica.sede.SedeDtos.*;

@Service
@Transactional
public class SedeService {

    private final SedeRepository sedes;
    private final ConsultorioRepository consultorios;

    public SedeService(SedeRepository sedes, ConsultorioRepository consultorios) {
        this.sedes = sedes;
        this.consultorios = consultorios;
    }

    @Transactional(readOnly = true)
    public List<SedeResponse> listar() {
        return sedes.findByActivoTrueOrderByNombre().stream().map(SedeResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public SedeResponse obtener(long id) {
        return SedeResponse.de(buscar(id));
    }

    public SedeResponse crear(SedeRequest r) {
        return SedeResponse.de(sedes.saveAndFlush(new Sede(r.nombre(), r.direccion(), r.distrito(), r.telefono())));
    }

    public SedeResponse actualizar(long id, SedeRequest r) {
        Sede sede = buscar(id);
        sede.actualizar(r.nombre(), r.direccion(), r.distrito(), r.telefono());
        return SedeResponse.de(sedes.saveAndFlush(sede));
    }

    public void desactivar(long id) {
        buscar(id).desactivar();
    }

    @Transactional(readOnly = true)
    public List<ConsultorioResponse> consultorios(long sedeId) {
        buscar(sedeId);
        return consultorios.findBySedeIdAndActivoTrueOrderByNombre(sedeId).stream().map(ConsultorioResponse::de).toList();
    }

    public ConsultorioResponse crearConsultorio(long sedeId, ConsultorioRequest r) {
        Sede sede = buscar(sedeId);
        if (!sede.isActivo()) throw new ReglaNegocioException("La sede está desactivada.");
        return ConsultorioResponse.de(consultorios.saveAndFlush(new Consultorio(sedeId, r.nombre())));
    }

    /** Consultorio activo que pertenece a la sede indicada (lo usan las citas). */
    @Transactional(readOnly = true)
    public Consultorio consultorioActivoDeSede(long consultorioId, long sedeId) {
        Consultorio c = consultorios.findById(consultorioId)
                .orElseThrow(() -> new NoEncontradoException("No existe el consultorio " + consultorioId + "."));
        if (c.getSedeId() != sedeId) throw new ReglaNegocioException("El consultorio no pertenece a la sede indicada.");
        if (!c.isActivo()) throw new ReglaNegocioException("El consultorio está desactivado.");
        return c;
    }

    private Sede buscar(long id) {
        return sedes.findById(id).orElseThrow(() -> new NoEncontradoException("No existe la sede " + id + "."));
    }
}
