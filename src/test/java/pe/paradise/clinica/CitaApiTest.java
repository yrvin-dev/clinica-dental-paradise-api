package pe.paradise.clinica;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** Prueba la API de citas de punta a punta, como ADMIN. Los permisos por rol y sede están en SeguridadApiTest. */
class CitaApiTest extends ApiTestBase {

    String admin;
    long sede, consultorio, odontologo, paciente;

    @BeforeEach
    void datosBase() throws Exception {
        LimpiezaBd.limpiar(jdbc);
        admin = adminToken();
        sede = crear("/api/sedes", """
                {"nombre":"Paradise Miraflores","direccion":"Av. Larco 100","distrito":"Miraflores","telefono":"01 4445555"}""", admin);
        consultorio = crear("/api/sedes/" + sede + "/consultorios", """
                {"nombre":"Consultorio 1"}""", admin);
        odontologo = crear("/api/odontologos", """
                {"email":"lucia@paradise.pe","password":"clave-segura-123","nombres":"Lucía","apellidos":"Ramos","cop":"COP-1001","especialidad":"Ortodoncia"}""", admin);
        // turno de lunes 08:00–20:00 (2030-03-04 es lunes)
        crear("/api/odontologos/" + odontologo + "/horarios", """
                {"sedeId":%d,"consultorioId":%d,"diaSemana":1,"horaInicio":"08:00","horaFin":"20:00"}""".formatted(sede, consultorio), admin);
        paciente = crear("/api/pacientes", """
                {"tipoDoc":"DNI","numDoc":"45678912","nombres":"Ana","apellidos":"Pérez","telefono":"987654321"}""", admin);
    }

    @Test
    void reservaUnaCitaYApareceEnLaAgendaDelDia() throws Exception {
        post("/api/citas", cita("2030-03-04T10:00", 30), admin)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/api/citas/")))
                .andExpect(jsonPath("$.estado").value("PROGRAMADA"))
                .andExpect(jsonPath("$.inicio").value("2030-03-04T10:00:00-05:00"))
                .andExpect(jsonPath("$.fin").value("2030-03-04T10:30:00-05:00"))
                .andExpect(jsonPath("$.paciente").value("Ana Pérez"));

        get("/api/citas?sedeId=" + sede + "&fecha=2030-03-04", admin)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].odontologo").value("Lucía Ramos"));

        get("/api/citas?sedeId=" + sede + "&fecha=2030-03-05", admin)
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void unHorarioOcupadoResponde409ConMensajeClaro() throws Exception {
        post("/api/citas", cita("2030-03-04T10:00", 30), admin).andExpect(status().isCreated());

        post("/api/citas", cita("2030-03-04T10:15", 30), admin)
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("El odontólogo ya tiene una cita en ese horario."));
    }

    @Test
    void cancelarLiberaElHorarioYUnEstadoFinalNoSePuedeCambiar() throws Exception {
        long id = id(post("/api/citas", cita("2030-03-04T10:00", 30), admin).andExpect(status().isCreated()));

        patch("/api/citas/" + id + "/estado", "{\"estado\":\"CANCELADA\"}", admin).andExpect(jsonPath("$.estado").value("CANCELADA"));
        post("/api/citas", cita("2030-03-04T10:00", 30), admin).andExpect(status().isCreated());

        patch("/api/citas/" + id + "/estado", "{\"estado\":\"CONFIRMADA\"}", admin)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Una cita CANCELADA no puede pasar a CONFIRMADA."));
    }

    @Test
    void reprogramarAUnHorarioOcupadoResponde409() throws Exception {
        post("/api/citas", cita("2030-03-04T10:00", 30), admin).andExpect(status().isCreated());
        long otra = id(post("/api/citas", cita("2030-03-04T11:00", 30), admin).andExpect(status().isCreated()));

        patch("/api/citas/" + otra + "/horario", "{\"inicio\":\"2030-03-04T10:20\",\"duracionMinutos\":30}", admin)
                .andExpect(status().isConflict());
        patch("/api/citas/" + otra + "/horario", "{\"inicio\":\"2030-03-04T12:00\",\"duracionMinutos\":45}", admin)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fin").value("2030-03-04T12:45:00-05:00"));
    }

    @Test
    void validaLosDatosDeLaCita() throws Exception {
        post("/api/citas", cita("2020-01-01T10:00", 30), admin)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("La cita debe ser en el futuro."));

        post("/api/citas", cita("2030-03-04T10:00", 5), admin)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.duracionMinutos").value("mínimo 10 minutos"));
    }

    @Test
    void noSePuedeAgendarEnUnConsultorioDeOtraSede() throws Exception {
        long otraSede = crear("/api/sedes", """
                {"nombre":"Paradise Surco","direccion":"Av. Primavera 200","distrito":"Santiago de Surco"}""", admin);
        long consultorioSurco = crear("/api/sedes/" + otraSede + "/consultorios", "{\"nombre\":\"Consultorio 1\"}", admin);

        post("/api/citas", """
                {"pacienteId":%d,"odontologoId":%d,"sedeId":%d,"consultorioId":%d,"inicio":"2030-03-04T10:00","duracionMinutos":30}"""
                .formatted(paciente, odontologo, sede, consultorioSurco), admin)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("El consultorio no pertenece a la sede indicada."));
    }

    @Test
    void pacientesConDocumentoRepetidoODniInvalidoSeRechazan() throws Exception {
        post("/api/pacientes", """
                {"tipoDoc":"DNI","numDoc":"45678912","nombres":"Otra","apellidos":"Persona"}""", admin)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya existe un paciente con ese documento."));

        post("/api/pacientes", """
                {"tipoDoc":"DNI","numDoc":"1234","nombres":"Otra","apellidos":"Persona"}""", admin)
                .andExpect(status().isBadRequest());

        get("/api/pacientes?q=pérez", admin)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void laDocumentacionSwaggerEstaDisponible() throws Exception {
        get("/v3/api-docs", null)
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

}
