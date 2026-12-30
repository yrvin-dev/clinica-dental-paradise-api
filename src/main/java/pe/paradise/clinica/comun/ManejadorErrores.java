package pe.paradise.clinica.comun;

import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;

import pe.paradise.clinica.auth.CredencialesInvalidasException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Convierte los errores en respuestas RFC 9457 (application/problem+json) con mensajes en español. */
@RestControllerAdvice
public class ManejadorErrores {

    /** Restricciones de la base de datos que tienen un mensaje propio para el usuario. */
    private static final Map<String, String> RESTRICCIONES = Map.ofEntries(
            Map.entry("cita_odontologo_sin_cruce", "El odontólogo ya tiene una cita en ese horario."),
            Map.entry("cita_consultorio_sin_cruce", "El consultorio ya está ocupado en ese horario."),
            Map.entry("paciente_tipo_doc_num_doc_key", "Ya existe un paciente con ese documento."),
            Map.entry("sede_nombre_key", "Ya existe una sede con ese nombre."),
            Map.entry("consultorio_sede_id_nombre_key", "Esa sede ya tiene un consultorio con ese nombre."),
            Map.entry("usuario_email_key", "Ya existe un usuario con ese correo."),
            Map.entry("odontologo_cop_key", "Ya existe un odontólogo con ese número COP."),
            Map.entry("tratamiento_catalogo_nombre_key", "Ya existe un tratamiento con ese nombre (puede estar desactivado)."),
            Map.entry("cita_consultorio_id_sede_id_fkey", "El consultorio no pertenece a la sede indicada."),
            Map.entry("usuario_sede_sede_id_fkey", "Alguna de las sedes indicadas no existe."),
            Map.entry("horario_odontologo_sin_cruce", "El odontólogo ya tiene un turno que se cruza ese día."),
            Map.entry("horario_consultorio_sin_cruce", "El consultorio ya está asignado a otro turno que se cruza ese día."));

    @ExceptionHandler(NoEncontradoException.class)
    ProblemDetail noEncontrado(NoEncontradoException e) {
        return problema(HttpStatus.NOT_FOUND, "No encontrado", e.getMessage());
    }

    @ExceptionHandler(CredencialesInvalidasException.class)
    ProblemDetail credenciales(CredencialesInvalidasException e) {
        return problema(HttpStatus.UNAUTHORIZED, "No autorizado", e.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail accesoDenegado(AccessDeniedException e) {
        return problema(HttpStatus.FORBIDDEN, "Acceso denegado", e.getMessage());
    }

    @ExceptionHandler(ReglaNegocioException.class)
    ProblemDetail reglaNegocio(ReglaNegocioException e) {
        return problema(HttpStatus.UNPROCESSABLE_CONTENT, "Regla de negocio", e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validacion(MethodArgumentNotValidException e) {
        ProblemDetail p = problema(HttpStatus.BAD_REQUEST, "Datos inválidos", "Revisa los campos marcados.");
        p.setProperty("campos", e.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.toMap(f -> f.getField(), f -> String.valueOf(f.getDefaultMessage()), (a, b) -> a)));
        return p;
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail integridad(DataIntegrityViolationException e) {
        String detalle = String.valueOf(NestedExceptionUtils.getMostSpecificCause(e).getMessage());
        return RESTRICCIONES.entrySet().stream()
                .filter(r -> detalle.contains(r.getKey()))
                .findFirst()
                .map(r -> problema(HttpStatus.CONFLICT, "Conflicto", r.getValue()))
                .orElseGet(() -> problema(HttpStatus.CONFLICT, "Conflicto", "La operación choca con datos existentes."));
    }

    /**
     * Con dos restricciones EXCLUDE en la misma tabla, dos reservas simultáneas del mismo horario pueden
     * bloquearse entre sí: PostgreSQL detecta el deadlock y cancela una. Solo ocurre si ambas chocan,
     * así que para el usuario significa lo mismo que un horario ocupado.
     */
    @ExceptionHandler(PessimisticLockingFailureException.class)
    ProblemDetail bloqueo(PessimisticLockingFailureException e) {
        return problema(HttpStatus.CONFLICT, "Conflicto", "Ese horario acaba de ser reservado por otra persona. Elige otro horario.");
    }

    private static ProblemDetail problema(HttpStatus estado, String titulo, String detalle) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(estado, detalle);
        p.setTitle(titulo);
        return p;
    }
}
