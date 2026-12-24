package pe.paradise.clinica;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Horarios semanales, bloqueos (feriados, vacaciones) y cálculo de turnos libres. */
class AgendaApiTest extends ApiTestBase {

    static final String LUNES = "2030-03-04";

    String admin;
    long miraflores, surco, consultorio1, consultorio2, consultorioSurco, lucia, mario, paciente;

    @BeforeEach
    void datosBase() throws Exception {
        LimpiezaBd.limpiar(jdbc);
        admin = adminToken();
        miraflores = crear("/api/sedes", "{\"nombre\":\"Paradise Miraflores\",\"direccion\":\"Av. Larco 100\",\"distrito\":\"Miraflores\"}", admin);
        surco = crear("/api/sedes", "{\"nombre\":\"Paradise Surco\",\"direccion\":\"Av. Primavera 200\",\"distrito\":\"Santiago de Surco\"}", admin);
        consultorio1 = crear("/api/sedes/" + miraflores + "/consultorios", "{\"nombre\":\"Consultorio 1\"}", admin);
        consultorio2 = crear("/api/sedes/" + miraflores + "/consultorios", "{\"nombre\":\"Consultorio 2\"}", admin);
        consultorioSurco = crear("/api/sedes/" + surco + "/consultorios", "{\"nombre\":\"Consultorio 1\"}", admin);
        lucia = crear("/api/odontologos", """
                {"email":"lucia@paradise.pe","password":"%s","nombres":"Lucía","apellidos":"Ramos","cop":"COP-1"}""".formatted(CLAVE), admin);
        mario = crear("/api/odontologos", """
                {"email":"mario@paradise.pe","password":"%s","nombres":"Mario","apellidos":"Díaz","cop":"COP-2"}""".formatted(CLAVE), admin);
        paciente = crear("/api/pacientes", "{\"tipoDoc\":\"DNI\",\"numDoc\":\"45678912\",\"nombres\":\"Ana\",\"apellidos\":\"Pérez\"}", admin);
        horario(lucia, miraflores, consultorio1, 1, "09:00", "11:00");
    }

    @Test
    void losTurnosNoSePuedenCruzar() throws Exception {
        // Lucía no puede estar en Surco el lunes a las 10:00 si ya atiende en Miraflores de 9 a 11
        post("/api/odontologos/" + lucia + "/horarios", horarioJson(surco, consultorioSurco, 1, "10:00", "12:00"), admin)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El odontólogo ya tiene un turno que se cruza ese día."));
        // Mario no puede usar el Consultorio 1 mientras lo tiene Lucía
        post("/api/odontologos/" + mario + "/horarios", horarioJson(miraflores, consultorio1, 1, "10:30", "13:00"), admin)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El consultorio ya está asignado a otro turno que se cruza ese día."));
        // sí puede seguido, en otro consultorio u otro día
        horario(lucia, surco, consultorioSurco, 1, "11:00", "14:00");
        horario(mario, miraflores, consultorio2, 1, "09:00", "11:00");
        horario(mario, miraflores, consultorio1, 2, "09:00", "11:00");

        get("/api/odontologos/" + lucia + "/horarios", admin)
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].horaInicio").value("09:00:00"))
                .andExpect(jsonPath("$[1].sede").value("Paradise Surco"));

        post("/api/odontologos/" + mario + "/horarios", horarioJson(miraflores, consultorio2, 1, "12:00", "11:00"), admin)
                .andExpect(status().isBadRequest());
    }

    @Test
    void laCitaDebeCaerDentroDelTurnoDelOdontologoEnEsaSede() throws Exception {
        post("/api/citas", cita(lucia, miraflores, consultorio1, LUNES + "T09:00", 30), admin).andExpect(status().isCreated());
        post("/api/citas", cita(lucia, miraflores, consultorio1, LUNES + "T10:30", 30), admin).andExpect(status().isCreated());   // termina justo a las 11:00

        String fueraDeTurno = "El odontólogo no atiende en esa sede en ese horario.";
        post("/api/citas", cita(lucia, miraflores, consultorio1, LUNES + "T10:45", 30), admin)            // se pasa de las 11:00
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.detail").value(fueraDeTurno));
        post("/api/citas", cita(lucia, miraflores, consultorio1, "2030-03-05T09:00", 30), admin)         // martes: no atiende
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.detail").value(fueraDeTurno));
        post("/api/citas", cita(lucia, surco, consultorioSurco, LUNES + "T09:30", 30), admin)            // no atiende en Surco
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.detail").value(fueraDeTurno));
    }

    @Test
    void reprogramarFueraDelTurnoSeRechaza() throws Exception {
        long cita = id(post("/api/citas", cita(lucia, miraflores, consultorio1, LUNES + "T09:00", 30), admin));
        patch("/api/citas/" + cita + "/horario", "{\"inicio\":\"" + LUNES + "T15:00\",\"duracionMinutos\":30}", admin)
                .andExpect(status().isUnprocessableContent());
        patch("/api/citas/" + cita + "/horario", "{\"inicio\":\"" + LUNES + "T10:00\",\"duracionMinutos\":30}", admin)
                .andExpect(status().isOk());
    }

    @Test
    void unFeriadoBloqueaATodosYUnasVacacionesSoloAlOdontologo() throws Exception {
        horario(mario, miraflores, consultorio2, 1, "09:00", "11:00");
        post("/api/bloqueos", """
                {"odontologoId":%d,"inicio":"%sT00:00","fin":"%sT23:59","motivo":"Vacaciones"}""".formatted(lucia, LUNES, LUNES), admin)
                .andExpect(status().isCreated());

        post("/api/citas", cita(lucia, miraflores, consultorio1, LUNES + "T09:00", 30), admin)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Horario bloqueado: Vacaciones."));
        post("/api/citas", cita(mario, miraflores, consultorio2, LUNES + "T09:00", 30), admin).andExpect(status().isCreated());

        post("/api/bloqueos", """
                {"inicio":"%sT10:00","fin":"%sT12:00","motivo":"Feriado"}""".formatted(LUNES, LUNES), admin).andExpect(status().isCreated());
        post("/api/citas", cita(mario, miraflores, consultorio2, LUNES + "T10:00", 30), admin)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Horario bloqueado: Feriado."));

        get("/api/bloqueos?desde=" + LUNES + "&hasta=" + LUNES, admin).andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void laDisponibilidadDescuentaCitasYBloqueos() throws Exception {
        String url = "/api/odontologos/" + lucia + "/disponibilidad?sedeId=" + miraflores + "&fecha=" + LUNES + "&duracionMinutos=30";

        // turno 09:00–11:00 cada 15 minutos con citas de 30: 09:00, 09:15 … 10:30
        get(url, admin).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(7)))
                .andExpect(jsonPath("$[0].inicio").value(LUNES + "T09:00:00-05:00"))
                .andExpect(jsonPath("$[6].fin").value(LUNES + "T11:00:00-05:00"))
                .andExpect(jsonPath("$[0].consultorio").value("Consultorio 1"));

        post("/api/citas", cita(lucia, miraflores, consultorio1, LUNES + "T09:30", 30), admin).andExpect(status().isCreated());
        get(url, admin).andExpect(jsonPath("$[*].inicio", contains(
                LUNES + "T09:00:00-05:00", LUNES + "T10:00:00-05:00", LUNES + "T10:15:00-05:00", LUNES + "T10:30:00-05:00")));

        post("/api/bloqueos", """
                {"odontologoId":%d,"inicio":"%sT10:00","fin":"%sT10:30","motivo":"Capacitación"}""".formatted(lucia, LUNES, LUNES), admin);
        get(url, admin).andExpect(jsonPath("$[*].inicio", contains(LUNES + "T09:00:00-05:00", LUNES + "T10:30:00-05:00")));

        // otro día sin turno: lista vacía
        get("/api/odontologos/" + lucia + "/disponibilidad?sedeId=" + miraflores + "&fecha=2030-03-05", admin)
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void soloElAdminConfiguraHorariosYBloqueos() throws Exception {
        crear("/api/usuarios", """
                {"email":"recepcion@paradise.pe","password":"%s","rol":"RECEPCION","sedeIds":[%d]}""".formatted(CLAVE, surco), admin);
        String recepcionSurco = login("recepcion@paradise.pe", CLAVE);
        String tokenLucia = login("lucia@paradise.pe", CLAVE);

        post("/api/odontologos/" + lucia + "/horarios", horarioJson(miraflores, consultorio2, 3, "09:00", "11:00"), recepcionSurco)
                .andExpect(status().isForbidden());
        post("/api/bloqueos", "{\"inicio\":\"" + LUNES + "T10:00\",\"fin\":\"" + LUNES + "T12:00\",\"motivo\":\"X\"}", tokenLucia)
                .andExpect(status().isForbidden());

        String url = "/api/odontologos/" + lucia + "/disponibilidad?sedeId=" + miraflores + "&fecha=" + LUNES;
        get(url, recepcionSurco).andExpect(status().isForbidden());      // no es su sede
        get(url, tokenLucia).andExpect(status().isOk());                  // su propia disponibilidad
        get("/api/odontologos/" + mario + "/disponibilidad?sedeId=" + miraflores + "&fecha=" + LUNES, tokenLucia)
                .andExpect(status().isForbidden());
    }

    // ---------- ayudas ----------

    private void horario(long odontologo, long sede, long consultorio, int dia, String desde, String hasta) throws Exception {
        crear("/api/odontologos/" + odontologo + "/horarios", horarioJson(sede, consultorio, dia, desde, hasta), admin);
    }

    private static String horarioJson(long sede, long consultorio, int dia, String desde, String hasta) {
        return "{\"sedeId\":%d,\"consultorioId\":%d,\"diaSemana\":%d,\"horaInicio\":\"%s\",\"horaFin\":\"%s\"}"
                .formatted(sede, consultorio, dia, desde, hasta);
    }

    private String cita(long odontologo, long sede, long consultorio, String inicio, int minutos) {
        return "{\"pacienteId\":%d,\"odontologoId\":%d,\"sedeId\":%d,\"consultorioId\":%d,\"inicio\":\"%s\",\"duracionMinutos\":%d}"
                .formatted(paciente, odontologo, sede, consultorio, inicio, minutos);
    }
}
