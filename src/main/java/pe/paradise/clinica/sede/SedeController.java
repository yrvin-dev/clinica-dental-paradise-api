package pe.paradise.clinica.sede;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import io.swagger.v3.oas.annotations.tags.Tag;
import pe.paradise.clinica.sede.SedeDtos.*;

@Tag(name = "Sedes y consultorios")
@RestController
@RequestMapping("/api/sedes")
public class SedeController {

    private final SedeService servicio;

    public SedeController(SedeService servicio) { this.servicio = servicio; }

    @GetMapping
    public List<SedeResponse> listar() { return servicio.listar(); }

    @GetMapping("/{id}")
    public SedeResponse obtener(@PathVariable long id) { return servicio.obtener(id); }

    @PostMapping
    public ResponseEntity<SedeResponse> crear(@Valid @RequestBody SedeRequest r) {
        SedeResponse creada = servicio.crear(r);
        return ResponseEntity.created(URI.create("/api/sedes/" + creada.id())).body(creada);
    }

    @PutMapping("/{id}")
    public SedeResponse actualizar(@PathVariable long id, @Valid @RequestBody SedeRequest r) { return servicio.actualizar(id, r); }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> desactivar(@PathVariable long id) {
        servicio.desactivar(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/consultorios")
    public List<ConsultorioResponse> consultorios(@PathVariable long id) { return servicio.consultorios(id); }

    @PostMapping("/{id}/consultorios")
    public ResponseEntity<ConsultorioResponse> crearConsultorio(@PathVariable long id, @Valid @RequestBody ConsultorioRequest r) {
        ConsultorioResponse creado = servicio.crearConsultorio(id, r);
        return ResponseEntity.created(URI.create("/api/sedes/" + id + "/consultorios/" + creado.id())).body(creado);
    }
}
