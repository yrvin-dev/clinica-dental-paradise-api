package pe.paradise.clinica.cita;

import java.util.Set;

public enum EstadoCita {
    PROGRAMADA, CONFIRMADA, ATENDIDA, CANCELADA, NO_ASISTIO;

    /** Cambios de estado permitidos. ATENDIDA, CANCELADA y NO_ASISTIO son finales. */
    public boolean puedePasarA(EstadoCita nuevo) {
        return switch (this) {
            case PROGRAMADA -> Set.of(CONFIRMADA, ATENDIDA, CANCELADA, NO_ASISTIO).contains(nuevo);
            case CONFIRMADA -> Set.of(ATENDIDA, CANCELADA, NO_ASISTIO).contains(nuevo);
            default -> false;
        };
    }

    public boolean esFinal() { return this == ATENDIDA || this == CANCELADA || this == NO_ASISTIO; }
}
