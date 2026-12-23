package pe.paradise.clinica.paciente;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.paradise.clinica.comun.NoEncontradoException;
import pe.paradise.clinica.comun.ReglaNegocioException;
import pe.paradise.clinica.paciente.PacienteDtos.*;

@Service
@Transactional
public class PacienteService {

    private final PacienteRepository pacientes;

    public PacienteService(PacienteRepository pacientes) { this.pacientes = pacientes; }

    @Transactional(readOnly = true)
    public Page<PacienteResponse> buscar(String texto, Pageable pagina) {
        String filtro = (texto == null || texto.isBlank()) ? null : texto.trim();
        return pacientes.buscar(filtro, pagina).map(PacienteResponse::de);
    }

    @Transactional(readOnly = true)
    public PacienteResponse obtener(long id) { return PacienteResponse.de(buscar(id)); }

    public PacienteResponse crear(PacienteRequest r) {
        return PacienteResponse.de(pacientes.saveAndFlush(new Paciente(r.tipoDoc(), r.numDoc().toUpperCase(),
                r.nombres(), r.apellidos(), r.fechaNacimiento(), r.telefono(), r.email())));
    }

    /** El documento no se cambia: identifica al paciente en toda su historia. */
    public PacienteResponse actualizar(long id, PacienteRequest r) {
        Paciente p = buscar(id);
        if (!p.getTipoDoc().equals(r.tipoDoc()) || !p.getNumDoc().equalsIgnoreCase(r.numDoc())) {
            throw new ReglaNegocioException("El documento del paciente no se puede cambiar.");
        }
        p.actualizar(r.nombres(), r.apellidos(), r.fechaNacimiento(), r.telefono(), r.email());
        return PacienteResponse.de(pacientes.saveAndFlush(p));
    }

    public void desactivar(long id) { buscar(id).desactivar(); }

    @Transactional(readOnly = true)
    public Paciente activo(long id) {
        Paciente p = buscar(id);
        if (!p.isActivo()) throw new ReglaNegocioException("El paciente está desactivado.");
        return p;
    }

    private Paciente buscar(long id) {
        return pacientes.findById(id).orElseThrow(() -> new NoEncontradoException("No existe el paciente " + id + "."));
    }
}
