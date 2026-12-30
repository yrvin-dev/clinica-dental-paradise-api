package pe.paradise.clinica.presupuesto;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import pe.paradise.clinica.presupuesto.PresupuestoDtos.*;

@Tag(name = "Presupuestos")
@RestController
@RequestMapping("/api/presupuestos")
public class PresupuestoController {

    private final PresupuestoService servicio;

    public PresupuestoController(PresupuestoService servicio) { this.servicio = servicio; }

    @Operation(summary = "Presupuestos de un paciente", description = "Solo devuelve los que el usuario puede ver, sin sus ítems.")
    @GetMapping
    public List<PresupuestoResumen> dePaciente(@RequestParam long pacienteId) { return servicio.dePaciente(pacienteId); }

    @GetMapping("/{id}")
    public PresupuestoResponse obtener(@PathVariable long id) { return servicio.obtener(id); }

    @Operation(summary = "Crear un presupuesto en BORRADOR", description = "El precio de cada ítem se copia del catálogo.")
    @PostMapping
    public ResponseEntity<PresupuestoResponse> crear(@Valid @RequestBody PresupuestoRequest r) {
        PresupuestoResponse creado = servicio.crear(r);
        return ResponseEntity.created(URI.create("/api/presupuestos/" + creado.id())).body(creado);
    }

    @Operation(summary = "Agregar un ítem", description = "Solo en BORRADOR. Devuelve el presupuesto con su nuevo total.")
    @PostMapping("/{id}/items")
    public PresupuestoResponse agregarItem(@PathVariable long id, @Valid @RequestBody ItemRequest r) { return servicio.agregarItem(id, r); }

    @Operation(summary = "Quitar un ítem", description = "Solo en BORRADOR. Devuelve el presupuesto con su nuevo total.")
    @DeleteMapping("/{id}/items/{itemId}")
    public PresupuestoResponse quitarItem(@PathVariable long id, @PathVariable long itemId) { return servicio.quitarItem(id, itemId); }

    @Operation(summary = "Aceptar o rechazar", description = "BORRADOR → ACEPTADO o RECHAZADO; ambos son finales.")
    @PatchMapping("/{id}/estado")
    public PresupuestoResponse cambiarEstado(@PathVariable long id, @Valid @RequestBody EstadoRequest r) { return servicio.cambiarEstado(id, r.estado()); }
}
