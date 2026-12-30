package pe.paradise.clinica.tratamiento;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import io.swagger.v3.oas.annotations.tags.Tag;
import pe.paradise.clinica.tratamiento.TratamientoDtos.*;

@Tag(name = "Catálogo de tratamientos")
@RestController
@RequestMapping("/api/tratamientos")
public class TratamientoController {

    private final TratamientoService servicio;

    public TratamientoController(TratamientoService servicio) { this.servicio = servicio; }

    @GetMapping
    public List<TratamientoResponse> listar() { return servicio.listar(); }

    @GetMapping("/{id}")
    public TratamientoResponse obtener(@PathVariable long id) { return servicio.obtener(id); }

    @PostMapping
    public ResponseEntity<TratamientoResponse> crear(@Valid @RequestBody TratamientoRequest r) {
        TratamientoResponse creado = servicio.crear(r);
        return ResponseEntity.created(URI.create("/api/tratamientos/" + creado.id())).body(creado);
    }

    @PutMapping("/{id}")
    public TratamientoResponse actualizar(@PathVariable long id, @Valid @RequestBody TratamientoRequest r) { return servicio.actualizar(id, r); }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> desactivar(@PathVariable long id) {
        servicio.desactivar(id);
        return ResponseEntity.noContent().build();
    }
}
