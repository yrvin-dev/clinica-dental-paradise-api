package pe.paradise.clinica.agenda;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import pe.paradise.clinica.agenda.AgendaDtos.*;

@Tag(name = "Horarios, bloqueos y disponibilidad")
@Validated
@RestController
@RequestMapping("/api")
public class AgendaController {

    private final HorarioService horarios;
    private final BloqueoService bloqueos;
    private final DisponibilidadService disponibilidad;

    public AgendaController(HorarioService horarios, BloqueoService bloqueos, DisponibilidadService disponibilidad) {
        this.horarios = horarios;
        this.bloqueos = bloqueos;
        this.disponibilidad = disponibilidad;
    }

    @GetMapping("/odontologos/{id}/horarios")
    public List<HorarioResponse> horarios(@PathVariable long id) { return horarios.deOdontologo(id); }

    @Operation(summary = "Agregar un turno semanal (solo ADMIN)", description = "409 si se cruza con otro turno del odontólogo o del consultorio.")
    @PostMapping("/odontologos/{id}/horarios")
    public ResponseEntity<HorarioResponse> crearHorario(@PathVariable long id, @Valid @RequestBody HorarioRequest r) {
        HorarioResponse creado = horarios.crear(id, r);
        return ResponseEntity.created(URI.create("/api/horarios/" + creado.id())).body(creado);
    }

    @DeleteMapping("/horarios/{id}")
    public ResponseEntity<Void> eliminarHorario(@PathVariable long id) {
        horarios.eliminar(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Turnos libres de un odontólogo en una sede y un día",
            description = "GET /api/odontologos/2/disponibilidad?sedeId=1&fecha=2027-01-15&duracionMinutos=30")
    @GetMapping("/odontologos/{id}/disponibilidad")
    public List<Turno> disponibilidad(@PathVariable long id, @RequestParam long sedeId,
                                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                                      @RequestParam(defaultValue = "30") @Min(10) @Max(240) int duracionMinutos) {
        return disponibilidad.turnosLibres(id, sedeId, fecha, duracionMinutos);
    }

    @GetMapping("/bloqueos")
    public List<BloqueoResponse> bloqueos(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return bloqueos.listar(desde, hasta);
    }

    @Operation(summary = "Bloquear agenda (solo ADMIN)", description = "Sin odontologoId bloquea a todos; sin sedeId, todas las sedes (feriados).")
    @PostMapping("/bloqueos")
    public ResponseEntity<BloqueoResponse> crearBloqueo(@Valid @RequestBody BloqueoRequest r) {
        BloqueoResponse creado = bloqueos.crear(r);
        return ResponseEntity.created(URI.create("/api/bloqueos/" + creado.id())).body(creado);
    }

    @DeleteMapping("/bloqueos/{id}")
    public ResponseEntity<Void> eliminarBloqueo(@PathVariable long id) {
        bloqueos.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
