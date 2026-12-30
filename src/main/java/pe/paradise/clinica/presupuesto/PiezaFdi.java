package pe.paradise.clinica.presupuesto;

import java.lang.annotation.*;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

/** Pieza dental en numeración FDI (la misma regla que la restricción de la migración V4). Acepta null. */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = PiezaFdi.Validador.class)
public @interface PiezaFdi {

    String message() default "pieza dental inválida: usa la numeración FDI (11–48 adultos, 51–85 dientes de leche)";
    Class<?>[] groups() default { };
    Class<? extends Payload>[] payload() default { };

    class Validador implements ConstraintValidator<PiezaFdi, Integer> {
        @Override
        public boolean isValid(Integer pieza, ConstraintValidatorContext contexto) {
            if (pieza == null) return true;
            int cuadrante = pieza / 10, diente = pieza % 10;
            return diente >= 1 && (cuadrante >= 1 && cuadrante <= 4 && diente <= 8
                    || cuadrante >= 5 && cuadrante <= 8 && diente <= 5);
        }
    }
}
