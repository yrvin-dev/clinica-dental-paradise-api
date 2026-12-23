package pe.paradise.clinica.paciente;

import java.net.URI;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import io.swagger.v3.oas.annotations.tags.Tag;
import pe.paradise.clinica.paciente.PacienteDtos.*;

@Tag(name = "Pacientes")
@RestController
@RequestMapping("/api/pacientes")
public class PacienteController {

    private final PacienteService servicio;

    public PacienteController(PacienteService servicio) { this.servicio = servicio; }

    /** Búsqueda paginada por documento o nombre: GET /api/pacientes?q=perez&page=0&size=20 */
    @GetMapping
    public Page<PacienteResponse> buscar(@RequestParam(required = false) String q, @PageableDefault(size = 20) Pageable pagina) {
        return servicio.buscar(q, pagina);
    }

    @GetMapping("/{id}")
    public PacienteResponse obtener(@PathVariable long id) { return servicio.obtener(id); }

    @PostMapping
    public ResponseEntity<PacienteResponse> crear(@Valid @RequestBody PacienteRequest r) {
        PacienteResponse creado = servicio.crear(r);
        return ResponseEntity.created(URI.create("/api/pacientes/" + creado.id())).body(creado);
    }

    @PutMapping("/{id}")
    public PacienteResponse actualizar(@PathVariable long id, @Valid @RequestBody PacienteRequest r) { return servicio.actualizar(id, r); }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> desactivar(@PathVariable long id) {
        servicio.desactivar(id);
        return ResponseEntity.noContent().build();
    }
}
