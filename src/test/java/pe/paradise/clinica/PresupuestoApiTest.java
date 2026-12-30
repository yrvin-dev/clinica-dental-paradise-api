package pe.paradise.clinica;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/** Presupuestos: ítems con precio copiado, piezas FDI, estados y permisos por sede y por dueño. */
class PresupuestoApiTest extends ApiTestBase {

    String admin, recepcionMiraflores, lucia;
    long miraflores, surco, odontologaLucia, odontologoMario, paciente, resina, limpieza;

    @BeforeEach
    void datosBase() throws Exception {
        LimpiezaBd.limpiar(jdbc);
        admin = adminToken();
        miraflores = crear("/api/sedes", "{\"nombre\":\"Miraflores\",\"direccion\":\"Av. Larco 100\",\"distrito\":\"Miraflores\"}", admin);
        surco = crear("/api/sedes", "{\"nombre\":\"Surco\",\"direccion\":\"Av. Primavera 200\",\"distrito\":\"Surco\"}", admin);
        odontologaLucia = odontologo("lucia@paradise.pe", "COP-1", miraflores);
        odontologoMario = odontologo("mario@paradise.pe", "COP-2", surco);
        paciente = crear("/api/pacientes", "{\"tipoDoc\":\"DNI\",\"numDoc\":\"45678912\",\"nombres\":\"Ana\",\"apellidos\":\"Pérez\"}", admin);
        resina = crear("/api/tratamientos", "{\"nombre\":\"Resina\",\"precioBase\":120.50}", admin);
        limpieza = crear("/api/tratamientos", "{\"nombre\":\"Limpieza\",\"precioBase\":80}", admin);
        crear("/api/usuarios", "{\"email\":\"recepcion@paradise.pe\",\"password\":\"%s\",\"rol\":\"RECEPCION\",\"sedeIds\":[%d]}".formatted(CLAVE, miraflores), admin);
        recepcionMiraflores = login("recepcion@paradise.pe", CLAVE);
        lucia = login("lucia@paradise.pe", CLAVE);
    }

    @Test
    void crearConItemsCalculaElTotal() throws Exception {
        post("/api/presupuestos", conItems(odontologaLucia, miraflores), recepcionMiraflores)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("BORRADOR"))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].piezaDental").value(16))
                .andExpect(jsonPath("$.items[1].piezaDental").value(nullValue()))
                .andExpect(jsonPath("$.total").value(200.5));
    }

    @Test
    void agregarYQuitarItemsActualizaElTotal() throws Exception {
        long id = crear("/api/presupuestos", vacio(odontologaLucia, miraflores), admin);
        get("/api/presupuestos/" + id, admin).andExpect(jsonPath("$.total").value(0.0));
        post("/api/presupuestos/" + id + "/items", item(resina, "55"), admin)
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(120.5));
        post("/api/presupuestos/" + id + "/items", item(limpieza, "null"), admin).andExpect(jsonPath("$.total").value(200.5));

        long primero = primerItem(id);
        long otro = crear("/api/presupuestos", vacio(odontologaLucia, miraflores), admin);
        delete("/api/presupuestos/" + otro + "/items/" + primero, admin).andExpect(status().isNotFound());   // es de otro presupuesto
        delete("/api/presupuestos/" + id + "/items/" + primero, admin)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(1))).andExpect(jsonPath("$.total").value(80.0));
    }

    @Test
    void cambiarElCatalogoNoCambiaPresupuestosHechos() throws Exception {
        long id = crear("/api/presupuestos", conItems(odontologaLucia, miraflores), admin);
        put("/api/tratamientos/" + resina, "{\"nombre\":\"Resina\",\"precioBase\":999}", admin).andExpect(status().isOk());
        get("/api/presupuestos/" + id, admin).andExpect(jsonPath("$.total").value(200.5));
    }

    @Test
    void unTratamientoDesactivadoNoSePresupuestaYNoQuedaNadaAMedias() throws Exception {
        delete("/api/tratamientos/" + limpieza, admin).andExpect(status().isNoContent());
        post("/api/presupuestos", conItems(odontologaLucia, miraflores), admin)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("El tratamiento Limpieza está desactivado."));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM presupuesto", Integer.class)).isZero();
    }

    @Test
    void piezaInexistenteResponde400() throws Exception {
        long id = crear("/api/presupuestos", vacio(odontologaLucia, miraflores), admin);
        for (String pieza : new String[] {"19", "40", "56", "0", "-11", "91"}) {
            post("/api/presupuestos/" + id + "/items", item(resina, pieza), admin)
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos", hasKey("piezaDental")));
        }
    }

    @Test
    void laBaseSoloAceptaLas52PiezasFdi() throws Exception {
        long id = crear("/api/presupuestos", vacio(odontologaLucia, miraflores), admin);
        String sql = "INSERT INTO presupuesto_item (presupuesto_id, tratamiento_id, pieza_dental, precio) VALUES (?, ?, ?, 1)";
        Set<Integer> validas = IntStream.of(1, 2, 3, 4, 5, 6, 7, 8).boxed()
                .flatMap(c -> IntStream.rangeClosed(1, c <= 4 ? 8 : 5).mapToObj(d -> c * 10 + d)).collect(Collectors.toSet());
        assertThat(validas).hasSize(52);
        for (int pieza = 0; pieza <= 99; pieza++) {
            int p = pieza;
            if (validas.contains(p)) jdbc.update(sql, id, resina, p);
            else assertThatThrownBy(() -> jdbc.update(sql, id, resina, p)).as("pieza " + p)
                    .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("presupuesto_item_pieza_fdi");
        }
    }

    @Test
    void unPresupuestoAceptadoYaNoCambia() throws Exception {
        long id = crear("/api/presupuestos", conItems(odontologaLucia, miraflores), admin);
        estado(id, "ACEPTADO", recepcionMiraflores).andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("ACEPTADO"));

        post("/api/presupuestos/" + id + "/items", item(resina, "11"), admin).andExpect(status().isUnprocessableContent());
        delete("/api/presupuestos/" + id + "/items/" + primerItem(id), admin).andExpect(status().isUnprocessableContent());
        estado(id, "RECHAZADO", admin).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Un presupuesto ACEPTADO no puede pasar a RECHAZADO."));
        estado(id, "BORRADOR", admin).andExpect(status().isUnprocessableContent());
    }

    @Test
    void unPresupuestoVacioSeRechazaPeroNoSeAcepta() throws Exception {
        long id = crear("/api/presupuestos", vacio(odontologaLucia, miraflores), admin);
        estado(id, "ACEPTADO", admin).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("No se puede aceptar un presupuesto sin ítems."));
        estado(id, "RECHAZADO", admin).andExpect(status().isOk());
    }

    @Test
    void cadaRolVeSoloLoSuyo() throws Exception {
        long deLucia = crear("/api/presupuestos", conItems(odontologaLucia, miraflores), admin);
        long deMario = crear("/api/presupuestos", conItems(odontologoMario, surco), admin);
        String lista = "/api/presupuestos?pacienteId=" + paciente;

        get(lista, admin).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
        for (String token : new String[] {recepcionMiraflores, lucia}) {
            get(lista, token).andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].id").value(deLucia));
            get("/api/presupuestos/" + deLucia, token).andExpect(status().isOk());
            get("/api/presupuestos/" + deMario, token).andExpect(status().isForbidden());
            post("/api/presupuestos/" + deMario + "/items", item(resina, "11"), token).andExpect(status().isForbidden());
            delete("/api/presupuestos/" + deMario + "/items/" + primerItem(deMario), token).andExpect(status().isForbidden());
            estado(deMario, "ACEPTADO", token).andExpect(status().isForbidden());
        }
        get(lista, null).andExpect(status().isUnauthorized());
    }

    @Test
    void quienPuedeCrearYDonde() throws Exception {
        post("/api/presupuestos", "{\"pacienteId\":%d,\"sedeId\":%d}".formatted(paciente, miraflores), lucia)
                .andExpect(status().isCreated()).andExpect(jsonPath("$.odontologoId").value(odontologaLucia));
        post("/api/presupuestos", vacio(odontologoMario, surco), lucia).andExpect(status().isForbidden());
        post("/api/presupuestos", vacio(odontologoMario, surco), recepcionMiraflores).andExpect(status().isForbidden());
        post("/api/presupuestos", vacio(odontologaLucia, surco), admin).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("El odontólogo no tiene turnos en esa sede."));
        post("/api/presupuestos", "{\"pacienteId\":%d,\"sedeId\":%d}".formatted(paciente, miraflores), admin)
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void inexistenteResponde404() throws Exception {
        get("/api/presupuestos/999", admin).andExpect(status().isNotFound());
        get("/api/presupuestos?pacienteId=999", admin).andExpect(status().isNotFound());
        estado(999, "ACEPTADO", admin).andExpect(status().isNotFound());
        long id = crear("/api/presupuestos", vacio(odontologaLucia, miraflores), admin);
        post("/api/presupuestos/" + id + "/items", item(999, "11"), admin).andExpect(status().isNotFound());
    }

    private long odontologo(String email, String cop, long sede) throws Exception {
        long id = crear("/api/odontologos", "{\"email\":\"%s\",\"password\":\"%s\",\"nombres\":\"Nombre\",\"apellidos\":\"%s\",\"cop\":\"%s\"}"
                .formatted(email, CLAVE, cop, cop), admin);
        long consultorio = crear("/api/sedes/" + sede + "/consultorios", "{\"nombre\":\"Consultorio 1\"}", admin);
        crear("/api/odontologos/" + id + "/horarios", "{\"sedeId\":%d,\"consultorioId\":%d,\"diaSemana\":1,\"horaInicio\":\"08:00\",\"horaFin\":\"20:00\"}"
                .formatted(sede, consultorio), admin);
        return id;
    }

    private String vacio(long odontologo, long sede) {
        return "{\"pacienteId\":%d,\"odontologoId\":%d,\"sedeId\":%d}".formatted(paciente, odontologo, sede);
    }

    private String conItems(long odontologo, long sede) {
        return "{\"pacienteId\":%d,\"odontologoId\":%d,\"sedeId\":%d,\"items\":[%s,%s]}"
                .formatted(paciente, odontologo, sede, item(resina, "16"), item(limpieza, "null"));
    }

    private static String item(long tratamiento, String pieza) {
        return "{\"tratamientoId\":%d,\"piezaDental\":%s}".formatted(tratamiento, pieza);
    }

    private long primerItem(long presupuesto) {
        return jdbc.queryForObject("SELECT min(id) FROM presupuesto_item WHERE presupuesto_id = ?", Long.class, presupuesto);
    }

    private org.springframework.test.web.servlet.ResultActions estado(long id, String estado, String token) throws Exception {
        return patch("/api/presupuestos/" + id + "/estado", "{\"estado\":\"" + estado + "\"}", token);
    }
}
