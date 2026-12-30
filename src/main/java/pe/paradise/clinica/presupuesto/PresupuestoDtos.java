package pe.paradise.clinica.presupuesto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class PresupuestoDtos {

    private PresupuestoDtos() { }

    /** "odontologoId" es obligatorio para ADMIN y RECEPCION; un odontólogo siempre crea los suyos. */
    public record PresupuestoRequest(
            @NotNull Long pacienteId,
            Long odontologoId,
            @NotNull Long sedeId,
            @Size(max = 100, message = "máximo 100 ítems") List<@NotNull @Valid ItemRequest> items) {

        public PresupuestoRequest {
            if (items == null) items = List.of();
        }
    }

    /** El precio no se envía: se copia del catálogo. "piezaDental" es opcional (una limpieza no lleva pieza). */
    public record ItemRequest(@NotNull Long tratamientoId, @PiezaFdi Integer piezaDental) { }

    public record EstadoRequest(@NotNull EstadoPresupuesto estado) { }

    public record ItemResponse(Long id, Long tratamientoId, String tratamiento, Integer piezaDental, BigDecimal precio) { }

    public record PresupuestoResumen(
            Long id,
            Long pacienteId, String paciente,
            Long odontologoId, String odontologo,
            Long sedeId, String sede,
            EstadoPresupuesto estado, OffsetDateTime creadoEn, BigDecimal total) { }

    public record PresupuestoResponse(
            Long id,
            Long pacienteId, String paciente,
            Long odontologoId, String odontologo,
            Long sedeId, String sede,
            EstadoPresupuesto estado, OffsetDateTime creadoEn, BigDecimal total,
            List<ItemResponse> items) {

        static PresupuestoResponse de(PresupuestoResumen p, List<ItemResponse> items) {
            return new PresupuestoResponse(p.id(), p.pacienteId(), p.paciente(), p.odontologoId(), p.odontologo(),
                    p.sedeId(), p.sede(), p.estado(), p.creadoEn(), p.total(), items);
        }
    }
}
