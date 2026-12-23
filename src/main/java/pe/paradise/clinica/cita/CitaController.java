package pe.paradise.clinica.cita;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import pe.paradise.clinica.cita.CitaDtos.*;

@Tag(name = "Citas")
@RestController
@RequestMapping("/api/citas")
public class CitaController {

    private final CitaService servicio;

    public CitaController(CitaService servicio) { this.servicio = servicio; }

    @Operation(summary = "Agenda del día de una sede", description = "GET /api/citas?sedeId=1&fecha=2027-01-15[&odontologoId=2]")
    @GetMapping
    public List<CitaResponse> agenda(@RequestParam long sedeId,
                                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                                     @RequestParam(required = false) Long odontologoId) {
        return servicio.agenda(sedeId, fecha, odontologoId);
    }

    @GetMapping("/{id}")
    public CitaResponse obtener(@PathVariable long id) { return servicio.obtener(id); }

    @Operation(summary = "Reservar una cita", description = "Responde 409 si el odontólogo o el consultorio ya están ocupados en ese horario.")
    @PostMapping
    public ResponseEntity<CitaResponse> crear(@Valid @RequestBody CitaRequest r) {
        CitaResponse creada = servicio.crear(r);
        return ResponseEntity.created(URI.create("/api/citas/" + creada.id())).body(creada);
    }

    @PatchMapping("/{id}/horario")
    public CitaResponse reprogramar(@PathVariable long id, @Valid @RequestBody ReprogramarRequest r) { return servicio.reprogramar(id, r); }

    @PatchMapping("/{id}/estado")
    public CitaResponse cambiarEstado(@PathVariable long id, @Valid @RequestBody EstadoRequest r) { return servicio.cambiarEstado(id, r.estado()); }
}
