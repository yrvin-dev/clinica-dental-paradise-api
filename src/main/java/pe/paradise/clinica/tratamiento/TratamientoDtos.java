package pe.paradise.clinica.tratamiento;

import java.math.BigDecimal;

import jakarta.validation.constraints.*;

public final class TratamientoDtos {

    private TratamientoDtos() { }

    /** Si no se indican sesiones, se asume 1. */
    public record TratamientoRequest(
            @NotBlank @Size(max = 100) String nombre,
            @NotNull @PositiveOrZero(message = "el precio no puede ser negativo")
            @Digits(integer = 8, fraction = 2, message = "precio inválido: máximo 8 enteros y 2 decimales") BigDecimal precioBase,
            @Min(value = 1, message = "debe tener al menos 1 sesión")
            @Max(value = 100, message = "no puede superar las 100 sesiones") Integer sesionesEstimadas) {

        public TratamientoRequest {
            if (sesionesEstimadas == null) sesionesEstimadas = 1;
        }
    }

    public record TratamientoResponse(Long id, String nombre, BigDecimal precioBase, int sesionesEstimadas, boolean activo) {
        static TratamientoResponse de(Tratamiento t) {
            return new TratamientoResponse(t.getId(), t.getNombre(), t.getPrecioBase(), t.getSesionesEstimadas(), t.isActivo());
        }
    }
}
