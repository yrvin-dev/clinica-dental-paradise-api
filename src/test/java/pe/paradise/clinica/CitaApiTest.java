package pe.paradise.clinica;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

/** Prueba la API de punta a punta (HTTP → servicio → PostgreSQL real). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CitaApiTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    long sede, consultorio, odontologo, paciente;

    @BeforeEach
    void datosBase() throws Exception {
        LimpiezaBd.limpiar(jdbc);
        sede = crear("/api/sedes", """
                {"nombre":"Paradise Miraflores","direccion":"Av. Larco 100","distrito":"Miraflores","telefono":"01 4445555"}""");
        consultorio = crear("/api/sedes/" + sede + "/consultorios", """
                {"nombre":"Consultorio 1"}""");
        odontologo = crear("/api/odontologos", """
                {"email":"lucia@paradise.pe","password":"clave-segura-123","nombres":"Lucía","apellidos":"Ramos","cop":"COP-1001","especialidad":"Ortodoncia"}""");
        paciente = crear("/api/pacientes", """
                {"tipoDoc":"DNI","numDoc":"45678912","nombres":"Ana","apellidos":"Pérez","telefono":"987654321"}""");
    }

    @Test
    void reservaUnaCitaYApareceEnLaAgendaDelDia() throws Exception {
        post("/api/citas", cita("2030-03-04T10:00", 30))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/api/citas/")))
                .andExpect(jsonPath("$.estado").value("PROGRAMADA"))
                .andExpect(jsonPath("$.inicio").value("2030-03-04T10:00:00-05:00"))
                .andExpect(jsonPath("$.fin").value("2030-03-04T10:30:00-05:00"))
                .andExpect(jsonPath("$.paciente").value("Ana Pérez"));

        mvc.perform(get("/api/citas").param("sedeId", "" + sede).param("fecha", "2030-03-04"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].odontologo").value("Lucía Ramos"));

        mvc.perform(get("/api/citas").param("sedeId", "" + sede).param("fecha", "2030-03-05"))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void unHorarioOcupadoResponde409ConMensajeClaro() throws Exception {
        post("/api/citas", cita("2030-03-04T10:00", 30)).andExpect(status().isCreated());

        post("/api/citas", cita("2030-03-04T10:15", 30))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("El odontólogo ya tiene una cita en ese horario."));
    }

    @Test
    void cancelarLiberaElHorarioYUnEstadoFinalNoSePuedeCambiar() throws Exception {
        long id = id(post("/api/citas", cita("2030-03-04T10:00", 30)).andExpect(status().isCreated()));

        patch("/api/citas/" + id + "/estado", "{\"estado\":\"CANCELADA\"}").andExpect(jsonPath("$.estado").value("CANCELADA"));
        post("/api/citas", cita("2030-03-04T10:00", 30)).andExpect(status().isCreated());

        patch("/api/citas/" + id + "/estado", "{\"estado\":\"CONFIRMADA\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Una cita CANCELADA no puede pasar a CONFIRMADA."));
    }

    @Test
    void reprogramarAUnHorarioOcupadoResponde409() throws Exception {
        post("/api/citas", cita("2030-03-04T10:00", 30)).andExpect(status().isCreated());
        long otra = id(post("/api/citas", cita("2030-03-04T11:00", 30)).andExpect(status().isCreated()));

        patch("/api/citas/" + otra + "/horario", "{\"inicio\":\"2030-03-04T10:20\",\"duracionMinutos\":30}")
                .andExpect(status().isConflict());
        patch("/api/citas/" + otra + "/horario", "{\"inicio\":\"2030-03-04T12:00\",\"duracionMinutos\":45}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fin").value("2030-03-04T12:45:00-05:00"));
    }

    @Test
    void validaLosDatosDeLaCita() throws Exception {
        post("/api/citas", cita("2020-01-01T10:00", 30))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("La cita debe ser en el futuro."));

        post("/api/citas", cita("2030-03-04T10:00", 5))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.duracionMinutos").value("mínimo 10 minutos"));
    }

    @Test
    void noSePuedeAgendarEnUnConsultorioDeOtraSede() throws Exception {
        long otraSede = crear("/api/sedes", """
                {"nombre":"Paradise Surco","direccion":"Av. Primavera 200","distrito":"Santiago de Surco"}""");
        long consultorioSurco = crear("/api/sedes/" + otraSede + "/consultorios", "{\"nombre\":\"Consultorio 1\"}");

        post("/api/citas", """
                {"pacienteId":%d,"odontologoId":%d,"sedeId":%d,"consultorioId":%d,"inicio":"2030-03-04T10:00","duracionMinutos":30}"""
                .formatted(paciente, odontologo, sede, consultorioSurco))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("El consultorio no pertenece a la sede indicada."));
    }

    @Test
    void pacientesConDocumentoRepetidoODniInvalidoSeRechazan() throws Exception {
        post("/api/pacientes", """
                {"tipoDoc":"DNI","numDoc":"45678912","nombres":"Otra","apellidos":"Persona"}""")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya existe un paciente con ese documento."));

        post("/api/pacientes", """
                {"tipoDoc":"DNI","numDoc":"1234","nombres":"Otra","apellidos":"Persona"}""")
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/pacientes").param("q", "pérez"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void laDocumentacionSwaggerEstaDisponible() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Clínica Dental Paradise · API"))
                .andExpect(jsonPath("$.paths['/api/citas']").exists());
    }

    // ---------- ayudas ----------

    private String cita(String inicio, int minutos) {
        return """
                {"pacienteId":%d,"odontologoId":%d,"sedeId":%d,"consultorioId":%d,"inicio":"%s","duracionMinutos":%d,"motivo":"Control"}"""
                .formatted(paciente, odontologo, sede, consultorio, inicio, minutos);
    }

    private ResultActions post(String url, String json) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(url)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions patch(String url, String json) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(url)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long crear(String url, String json) throws Exception {
        return id(post(url, json).andExpect(status().isCreated()));
    }

    private static long id(ResultActions r) throws Exception {
        return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }
}
