package pe.paradise.clinica.presupuesto;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import pe.paradise.clinica.presupuesto.PresupuestoDtos.*;

/** El total nunca se guarda: siempre es la suma de los ítems. */
@Repository
public class PresupuestoRepository {

    private static final String SELECT = """
            SELECT b.id, b.estado, b.creado_en,
                   p.id AS paciente_id, p.nombres || ' ' || p.apellidos AS paciente,
                   o.id AS odontologo_id, o.nombres || ' ' || o.apellidos AS odontologo,
                   s.id AS sede_id, s.nombre AS sede,
                   (SELECT coalesce(sum(i.precio), 0.00) FROM presupuesto_item i WHERE i.presupuesto_id = b.id) AS total
            FROM presupuesto b
            JOIN paciente p ON p.id = b.paciente_id
            JOIN odontologo o ON o.id = b.odontologo_id
            JOIN sede s ON s.id = b.sede_id
            """;

    private final JdbcClient jdbc;
    private final ZoneId zona;

    public PresupuestoRepository(JdbcClient jdbc, @Value("${app.zona-horaria}") String zona) {
        this.jdbc = jdbc;
        this.zona = ZoneId.of(zona);
    }

    public long insertar(long pacienteId, long odontologoId, long sedeId) {
        return jdbc.sql("INSERT INTO presupuesto (paciente_id, odontologo_id, sede_id) VALUES (?, ?, ?) RETURNING id")
                .params(pacienteId, odontologoId, sedeId).query(Long.class).single();
    }

    public void insertarItem(long presupuestoId, long tratamientoId, Integer pieza, BigDecimal precio) {
        jdbc.sql("""
                INSERT INTO presupuesto_item (presupuesto_id, tratamiento_id, pieza_dental, precio)
                VALUES (:presupuesto, :tratamiento, CAST(:pieza AS SMALLINT), :precio)
                """)
                .param("presupuesto", presupuestoId).param("tratamiento", tratamientoId)
                .param("pieza", pieza).param("precio", precio).update();
    }

    public boolean quitarItem(long presupuestoId, long itemId) {
        return jdbc.sql("DELETE FROM presupuesto_item WHERE id = ? AND presupuesto_id = ?")
                .params(itemId, presupuestoId).update() > 0;
    }

    /** Bloquea la fila hasta el fin de la transacción y devuelve el estado vigente. */
    public EstadoPresupuesto bloquear(long id) {
        return EstadoPresupuesto.valueOf(jdbc.sql("SELECT estado FROM presupuesto WHERE id = ? FOR UPDATE")
                .param(id).query(String.class).single());
    }

    public void cambiarEstado(long id, EstadoPresupuesto estado) {
        jdbc.sql("UPDATE presupuesto SET estado = ? WHERE id = ?").params(estado.name(), id).update();
    }

    public Optional<PresupuestoResumen> buscar(long id) {
        return jdbc.sql(SELECT + " WHERE b.id = ?").param(id).query(this::mapear).optional();
    }

    public List<PresupuestoResumen> dePaciente(long pacienteId) {
        return jdbc.sql(SELECT + " WHERE b.paciente_id = ? ORDER BY b.id DESC").param(pacienteId).query(this::mapear).list();
    }

    public List<ItemResponse> items(long presupuestoId) {
        return jdbc.sql("""
                SELECT i.id, i.tratamiento_id, t.nombre, i.pieza_dental, i.precio
                FROM presupuesto_item i JOIN tratamiento_catalogo t ON t.id = i.tratamiento_id
                WHERE i.presupuesto_id = ? ORDER BY i.id
                """)
                .param(presupuestoId)
                .query((rs, fila) -> new ItemResponse(rs.getLong("id"), rs.getLong("tratamiento_id"), rs.getString("nombre"),
                        rs.getObject("pieza_dental", Integer.class), rs.getBigDecimal("precio")))
                .list();
    }

    /** ¿El odontólogo tiene algún turno semanal en la sede? */
    public boolean atiendeEnSede(long odontologoId, long sedeId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM horario_odontologo WHERE odontologo_id = ? AND sede_id = ?)")
                .params(odontologoId, sedeId).query(Boolean.class).single();
    }

    private PresupuestoResumen mapear(ResultSet rs, int fila) throws SQLException {
        return new PresupuestoResumen(
                rs.getLong("id"),
                rs.getLong("paciente_id"), rs.getString("paciente"),
                rs.getLong("odontologo_id"), rs.getString("odontologo"),
                rs.getLong("sede_id"), rs.getString("sede"),
                EstadoPresupuesto.valueOf(rs.getString("estado")),
                rs.getObject("creado_en", OffsetDateTime.class).atZoneSameInstant(zona).toOffsetDateTime(),
                rs.getBigDecimal("total"));
    }
}
