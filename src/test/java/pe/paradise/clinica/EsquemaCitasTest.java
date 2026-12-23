package pe.paradise.clinica;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Prueba las reglas que la base de datos garantiza por sí sola
 * (migración V1) contra un PostgreSQL real levantado con Testcontainers.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class EsquemaCitasTest {

    @Autowired
    JdbcTemplate jdbc;

    long sedeMiraflores, sedeSurco, consultorio1, consultorio2, consultorioSurco;
    long odontologoA, odontologoB, paciente, recepcion;

    @BeforeEach
    void datosBase() {
        LimpiezaBd.limpiar(jdbc);
        sedeMiraflores = id("INSERT INTO sede (nombre, direccion, distrito) VALUES ('Paradise Miraflores', 'Av. Larco 100', 'Miraflores') RETURNING id");
        sedeSurco = id("INSERT INTO sede (nombre, direccion, distrito) VALUES ('Paradise Surco', 'Av. Primavera 200', 'Santiago de Surco') RETURNING id");
        consultorio1 = id("INSERT INTO consultorio (sede_id, nombre) VALUES (?, 'Consultorio 1') RETURNING id", sedeMiraflores);
        consultorio2 = id("INSERT INTO consultorio (sede_id, nombre) VALUES (?, 'Consultorio 2') RETURNING id", sedeMiraflores);
        consultorioSurco = id("INSERT INTO consultorio (sede_id, nombre) VALUES (?, 'Consultorio 1') RETURNING id", sedeSurco);
        recepcion = id("INSERT INTO usuario (email, password_hash, rol) VALUES ('recepcion@paradise.pe', 'x', 'RECEPCION') RETURNING id");
        odontologoA = odontologo("a@paradise.pe", "COP-1");
        odontologoB = odontologo("b@paradise.pe", "COP-2");
        paciente = id("INSERT INTO paciente (tipo_doc, num_doc, nombres, apellidos) VALUES ('DNI', '12345678', 'Ana', 'Pérez') RETURNING id");
    }

    @Test
    void unOdontologoNoPuedeTenerDosCitasQueSeCrucen_aunqueSeaEnOtraSede() {
        cita(odontologoA, sedeMiraflores, consultorio1, "10:00", "10:30");

        assertThatThrownBy(() -> cita(odontologoA, sedeSurco, consultorioSurco, "10:15", "10:45"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("cita_odontologo_sin_cruce");
    }

    @Test
    void unConsultorioNoPuedeTenerDosCitasQueSeCrucen() {
        cita(odontologoA, sedeMiraflores, consultorio1, "10:00", "10:30");

        assertThatThrownBy(() -> cita(odontologoB, sedeMiraflores, consultorio1, "10:20", "11:00"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("cita_consultorio_sin_cruce");
    }

    @Test
    void citasSeguidasYEnConsultoriosDistintosSiSePermiten() {
        cita(odontologoA, sedeMiraflores, consultorio1, "10:00", "10:30");
        cita(odontologoA, sedeMiraflores, consultorio1, "10:30", "11:00");   // empieza justo cuando termina la otra
        cita(odontologoB, sedeMiraflores, consultorio2, "10:00", "10:30");   // misma hora, otro odontólogo y consultorio

        assertThat(jdbc.queryForObject("SELECT count(*) FROM cita", Long.class)).isEqualTo(3);
    }

    @Test
    void unaCitaCanceladaLiberaElHorario() {
        long cancelada = cita(odontologoA, sedeMiraflores, consultorio1, "10:00", "10:30");
        jdbc.update("UPDATE cita SET estado = 'CANCELADA' WHERE id = ?", cancelada);

        cita(odontologoA, sedeMiraflores, consultorio1, "10:00", "10:30");
    }

    @Test
    void elConsultorioDebePertenecerALaSedeDeLaCita() {
        assertThatThrownBy(() -> cita(odontologoA, sedeMiraflores, consultorioSurco, "10:00", "10:30"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void dosReservasSimultaneasDelMismoHorario_soloUnaGana() throws Exception {
        int intentos = 8;
        ExecutorService pool = Executors.newFixedThreadPool(intentos);
        CountDownLatch salida = new CountDownLatch(1);
        List<Future<Boolean>> resultados = new ArrayList<>();
        for (int i = 0; i < intentos; i++) {
            Callable<Boolean> reserva = () -> {
                salida.await();
                try {
                    cita(odontologoA, sedeMiraflores, consultorio1, "10:00", "10:30");
                    return true;
                } catch (DataIntegrityViolationException | PessimisticLockingFailureException e) {
                    // pierde por la restricción EXCLUDE o porque PostgreSQL cortó un deadlock entre dos reservas
                    return false;
                }
            };
            resultados.add(pool.submit(reserva));
        }
        salida.countDown();   // todas salen a la vez

        int exitosas = 0;
        for (Future<Boolean> r : resultados) if (r.get()) exitosas++;
        pool.shutdown();

        assertThat(exitosas).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cita", Long.class)).isEqualTo(1);
    }

    // ---------- ayudas ----------

    private long id(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }

    private long odontologo(String email, String cop) {
        long usuario = id("INSERT INTO usuario (email, password_hash, rol) VALUES (?, 'x', 'ODONTOLOGO') RETURNING id", email);
        return id("INSERT INTO odontologo (usuario_id, nombres, apellidos, cop) VALUES (?, 'Dr.', ?, ?) RETURNING id", usuario, cop, cop);
    }

    private long cita(long odontologo, long sede, long consultorio, String desde, String hasta) {
        return id("""
                INSERT INTO cita (paciente_id, odontologo_id, sede_id, consultorio_id, rango, creado_por)
                VALUES (?, ?, ?, ?, tstzrange(?::timestamptz, ?::timestamptz, '[)'), ?) RETURNING id
                """, paciente, odontologo, sede, consultorio,
                "2027-01-15 " + desde + " America/Lima", "2027-01-15 " + hasta + " America/Lima", recepcion);
    }
}
