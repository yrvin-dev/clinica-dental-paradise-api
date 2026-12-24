package pe.paradise.clinica;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Login JWT y permisos por rol (ADMIN, RECEPCION, ODONTOLOGO) y por sede. */
class SeguridadApiTest extends ApiTestBase {

    String admin, recepcionMiraflores, lucia;
    long miraflores, surco, consultorioMiraflores, consultorioSurco, odontologaLucia, odontologoMario, paciente;

    @BeforeEach
    void datosBase() throws Exception {
        LimpiezaBd.limpiar(jdbc);
        admin = adminToken();
        miraflores = crear("/api/sedes", """
                {"nombre":"Paradise Miraflores","direccion":"Av. Larco 100","distrito":"Miraflores"}""", admin);
        surco = crear("/api/sedes", """
                {"nombre":"Paradise Surco","direccion":"Av. Primavera 200","distrito":"Santiago de Surco"}""", admin);
        consultorioMiraflores = crear("/api/sedes/" + miraflores + "/consultorios", "{\"nombre\":\"Consultorio 1\"}", admin);
        consultorioSurco = crear("/api/sedes/" + surco + "/consultorios", "{\"nombre\":\"Consultorio 1\"}", admin);
        odontologaLucia = crear("/api/odontologos", """
                {"email":"lucia@paradise.pe","password":"%s","nombres":"Lucía","apellidos":"Ramos","cop":"COP-1"}""".formatted(CLAVE), admin);
        odontologoMario = crear("/api/odontologos", """
                {"email":"mario@paradise.pe","password":"%s","nombres":"Mario","apellidos":"Díaz","cop":"COP-2"}""".formatted(CLAVE), admin);
        crear("/api/odontologos/" + odontologaLucia + "/horarios", """
                {"sedeId":%d,"consultorioId":%d,"diaSemana":1,"horaInicio":"08:00","horaFin":"20:00"}""".formatted(miraflores, consultorioMiraflores), admin);
        crear("/api/odontologos/" + odontologoMario + "/horarios", """
                {"sedeId":%d,"consultorioId":%d,"diaSemana":1,"horaInicio":"08:00","horaFin":"20:00"}""".formatted(surco, consultorioSurco), admin);
        paciente = crear("/api/pacientes", """
                {"tipoDoc":"DNI","numDoc":"45678912","nombres":"Ana","apellidos":"Pérez"}""", admin);
        crear("/api/usuarios", """
                {"email":"recepcion.miraflores@paradise.pe","password":"%s","rol":"RECEPCION","sedeIds":[%d]}""".formatted(CLAVE, miraflores), admin);
        recepcionMiraflores = login("recepcion.miraflores@paradise.pe", CLAVE);
        lucia = login("lucia@paradise.pe", CLAVE);
    }

    @Test
    void sinTokenLaApiResponde401YLoPublicoSigueAbierto() throws Exception {
        get("/api/pacientes", null).andExpect(status().isUnauthorized());
        get("/api/citas?sedeId=" + miraflores + "&fecha=2030-03-04", null).andExpect(status().isUnauthorized());
        get("/api/pacientes", "token.falso.123").andExpect(status().isUnauthorized());
        get("/actuator/health", null).andExpect(status().isOk());
        get("/v3/api-docs", null).andExpect(status().isOk());
    }

    @Test
    void loginConClaveIncorrectaOUsuarioDesactivadoResponde401() throws Exception {
        post("/api/auth/login", "{\"email\":\"lucia@paradise.pe\",\"password\":\"otra-clave-mal\"}", null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Correo o contraseña incorrectos."));
        post("/api/auth/login", "{\"email\":\"nadie@paradise.pe\",\"password\":\"" + CLAVE + "\"}", null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Correo o contraseña incorrectos."));   // mismo mensaje: no revela si el correo existe

        long usuarioLucia = jdbc.queryForObject("SELECT usuario_id FROM odontologo WHERE id = ?", Long.class, odontologaLucia);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/usuarios/" + usuarioLucia)
                .header("Authorization", "Bearer " + admin)).andExpect(status().isNoContent());
        post("/api/auth/login", "{\"email\":\"lucia@paradise.pe\",\"password\":\"" + CLAVE + "\"}", null)
                .andExpect(status().isUnauthorized());
    }

    @Test
    void elLoginQuedaRegistradoEnLaAuditoria() throws Exception {
        Integer logins = jdbc.queryForObject("SELECT count(*) FROM auditoria WHERE accion = 'LOGIN'", Integer.class);
        org.assertj.core.api.Assertions.assertThat(logins).isEqualTo(3);   // admin, recepción y Lucía en datosBase
    }

    @Test
    void laRecepcionSoloAgendaYVeLaAgendaDeSusSedes() throws Exception {
        post("/api/citas", cita(odontologaLucia, miraflores, consultorioMiraflores, "10:00"), recepcionMiraflores)
                .andExpect(status().isCreated());

        post("/api/citas", cita(odontologoMario, surco, consultorioSurco, "10:00"), recepcionMiraflores)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("No tienes acceso a esa sede."));
        get("/api/citas?sedeId=" + surco + "&fecha=2030-03-04", recepcionMiraflores).andExpect(status().isForbidden());
        get("/api/citas?sedeId=" + miraflores + "&fecha=2030-03-04", recepcionMiraflores)
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));

        // el admin puede ampliarle las sedes y rige al instante, sin pedir otro token
        long usuario = jdbc.queryForObject("SELECT id FROM usuario WHERE email = 'recepcion.miraflores@paradise.pe'", Long.class);
        put("/api/usuarios/" + usuario + "/sedes", "{\"sedeIds\":[%d,%d]}".formatted(miraflores, surco), admin)
                .andExpect(status().isOk()).andExpect(jsonPath("$.sedeIds", hasSize(2)));
        post("/api/citas", cita(odontologoMario, surco, consultorioSurco, "10:00"), recepcionMiraflores)
                .andExpect(status().isCreated());
    }

    @Test
    void laRecepcionNoAdministraSedesNiUsuarios() throws Exception {
        post("/api/sedes", "{\"nombre\":\"X\",\"direccion\":\"Y\",\"distrito\":\"Z\"}", recepcionMiraflores).andExpect(status().isForbidden());
        post("/api/usuarios", "{\"email\":\"x@paradise.pe\",\"password\":\"%s\",\"rol\":\"ADMIN\"}".formatted(CLAVE), recepcionMiraflores)
                .andExpect(status().isForbidden());
        get("/api/sedes", recepcionMiraflores).andExpect(status().isOk());
    }

    @Test
    void elOdontologoSoloVeYMarcaSusPropiasCitas() throws Exception {
        long suya = id(post("/api/citas", cita(odontologaLucia, miraflores, consultorioMiraflores, "10:00"), admin));
        long ajena = id(post("/api/citas", cita(odontologoMario, surco, consultorioSurco, "10:00"), admin));

        // su agenda solo trae sus citas, aunque pida la de otro odontólogo
        get("/api/citas?sedeId=" + miraflores + "&fecha=2030-03-04&odontologoId=" + odontologoMario, lucia)
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].id").value(suya));
        get("/api/citas/" + ajena, lucia).andExpect(status().isForbidden());

        patch("/api/citas/" + suya + "/estado", "{\"estado\":\"ATENDIDA\"}", lucia)
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("ATENDIDA"));
        patch("/api/citas/" + ajena + "/estado", "{\"estado\":\"ATENDIDA\"}", lucia).andExpect(status().isForbidden());
        patch("/api/citas/" + ajena + "/estado", "{\"estado\":\"CANCELADA\"}", lucia).andExpect(status().isForbidden());

        post("/api/citas", cita(odontologaLucia, miraflores, consultorioMiraflores, "12:00"), lucia).andExpect(status().isForbidden());
        post("/api/pacientes", "{\"tipoDoc\":\"DNI\",\"numDoc\":\"11112222\",\"nombres\":\"A\",\"apellidos\":\"B\"}", lucia)
                .andExpect(status().isForbidden());
    }

    @Test
    void laCitaGuardaQuienLaCreo() throws Exception {
        long cita = id(post("/api/citas", cita(odontologaLucia, miraflores, consultorioMiraflores, "10:00"), recepcionMiraflores));
        String email = jdbc.queryForObject("SELECT u.email FROM cita c JOIN usuario u ON u.id = c.creado_por WHERE c.id = ?", String.class, cita);
        org.assertj.core.api.Assertions.assertThat(email).isEqualTo("recepcion.miraflores@paradise.pe");
    }

    @Test
    void miPerfil() throws Exception {
        get("/api/usuarios/yo", recepcionMiraflores)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("RECEPCION"))
                .andExpect(jsonPath("$.sedeIds[0]").value(miraflores));
    }

    private String cita(long odontologo, long sede, long consultorio, String hora) {
        return """
                {"pacienteId":%d,"odontologoId":%d,"sedeId":%d,"consultorioId":%d,"inicio":"2030-03-04T%s","duracionMinutos":30}"""
                .formatted(paciente, odontologo, sede, consultorio, hora);
    }
}
