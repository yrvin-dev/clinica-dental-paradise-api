package pe.paradise.clinica.presupuesto;

public enum EstadoPresupuesto {
    BORRADOR, ACEPTADO, RECHAZADO;

    /** Solo un borrador cambia de estado. ACEPTADO y RECHAZADO son finales. */
    public boolean puedePasarA(EstadoPresupuesto nuevo) { return this == BORRADOR && nuevo != BORRADOR; }
}
