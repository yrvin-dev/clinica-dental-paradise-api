package pe.paradise.clinica.odontologo;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import io.swagger.v3.oas.annotations.tags.Tag;
import pe.paradise.clinica.odontologo.OdontologoDtos.*;

@Tag(name = "Odontólogos")
@RestController
@RequestMapping("/api/odontologos")
public class OdontologoController {

    private final OdontologoService servicio;

    public OdontologoController(OdontologoService servicio) { this.servicio = servicio; }

    @GetMapping
    public List<OdontologoResponse> listar() { return servicio.listar(); }

    @PostMapping
    public ResponseEntity<OdontologoResponse> crear(@Valid @RequestBody OdontologoRequest r) {
        OdontologoResponse creado = servicio.crear(r);
        return ResponseEntity.created(URI.create("/api/odontologos/" + creado.id())).body(creado);
    }
}
