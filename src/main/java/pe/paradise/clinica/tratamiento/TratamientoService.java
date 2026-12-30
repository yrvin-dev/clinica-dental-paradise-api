package pe.paradise.clinica.tratamiento;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.paradise.clinica.comun.NoEncontradoException;
import pe.paradise.clinica.comun.ReglaNegocioException;
import pe.paradise.clinica.tratamiento.TratamientoDtos.*;

@Service
@Transactional
public class TratamientoService {

    private final TratamientoRepository tratamientos;

    public TratamientoService(TratamientoRepository tratamientos) { this.tratamientos = tratamientos; }

    @Transactional(readOnly = true)
    public List<TratamientoResponse> listar() {
        return tratamientos.findByActivoTrueOrderByNombre().stream().map(TratamientoResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public TratamientoResponse obtener(long id) { return TratamientoResponse.de(buscar(id)); }

    public TratamientoResponse crear(TratamientoRequest r) {
        return TratamientoResponse.de(tratamientos.saveAndFlush(
                new Tratamiento(r.nombre(), r.precioBase(), r.sesionesEstimadas())));
    }

    public TratamientoResponse actualizar(long id, TratamientoRequest r) {
        Tratamiento t = buscar(id);
        t.actualizar(r.nombre(), r.precioBase(), r.sesionesEstimadas());
        return TratamientoResponse.de(tratamientos.saveAndFlush(t));
    }

    public void desactivar(long id) { buscar(id).desactivar(); }

    /** Tratamiento que se puede presupuestar. */
    @Transactional(readOnly = true)
    public Tratamiento activo(long id) {
        Tratamiento t = buscar(id);
        if (!t.isActivo()) throw new ReglaNegocioException("El tratamiento " + t.getNombre() + " está desactivado.");
        return t;
    }

    private Tratamiento buscar(long id) {
        return tratamientos.findById(id).orElseThrow(() -> new NoEncontradoException("No existe el tratamiento " + id + "."));
    }
}
