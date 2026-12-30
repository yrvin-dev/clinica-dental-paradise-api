package pe.paradise.clinica;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Catálogo de tratamientos: solo el ADMIN lo modifica; los demás roles lo consultan. */
class TratamientoApiTest extends ApiTestBase {

    String admin;

    @BeforeEach
    void datosBase() throws Exception {
        LimpiezaBd.limpiar(jdbc);
        admin = adminToken();
    }

    @Test
    void crearListarYEditar() throws Exception {
        long resina = crear("/api/tratamientos", "{\"nombre\":\"Resina simple\",\"precioBase\":120.5}", admin);
        crear("/api/tratamientos", "{\"nombre\":\"Endodoncia\",\"precioBase\":450,\"sesionesEstimadas\":3}", admin);

        get("/api/tratamientos", admin).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].nombre", contains("Endodoncia", "Resina simple")))
                .andExpect(jsonPath("$[0].sesionesEstimadas").value(3))
                .andExpect(jsonPath("$[1].sesionesEstimadas").value(1));   // sin indicarlas, es 1

        put("/api/tratamientos/" + resina, "{\"nombre\":\"Resina compuesta\",\"precioBase\":150,\"sesionesEstimadas\":2}", admin)
                .andExpect(status().isOk());
        get("/api/tratamientos/" + resina, admin).andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Resina compuesta"))
                .andExpect(jsonPath("$.precioBase").value(150.0))
                .andExpect(jsonPath("$.sesionesEstimadas").value(2));
    }

    @Test
    void desactivarLoSacaDeLaListaPeroNoLoBorra() throws Exception {
        long id = crear("/api/tratamientos", "{\"nombre\":\"Limpieza\",\"precioBase\":80}", admin);
        delete("/api/tratamientos/" + id, admin).andExpect(status().isNoContent());

        get("/api/tratamientos", admin).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        get("/api/tratamientos/" + id, admin).andExpect(status().isOk()).andExpect(jsonPath("$.activo").value(false));
    }

    @Test
    void nombreRepetidoResponde409() throws Exception {
        crear("/api/tratamientos", "{\"nombre\":\"Limpieza\",\"precioBase\":80}", admin);
        long otro = crear("/api/tratamientos", "{\"nombre\":\"Corona\",\"precioBase\":900}", admin);

        post("/api/tratamientos", "{\"nombre\":\"Limpieza\",\"precioBase\":90}", admin)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(startsWith("Ya existe un tratamiento con ese nombre")));
        put("/api/tratamientos/" + otro, "{\"nombre\":\"Limpieza\",\"precioBase\":90}", admin).andExpect(status().isConflict());
    }

    @Test
    void datosInvalidosResponden400ConElCampo() throws Exception {
        post("/api/tratamientos", "{\"nombre\":\" \",\"precioBase\":-1,\"sesionesEstimadas\":0}", admin)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos", allOf(hasKey("nombre"), hasKey("precioBase"), hasKey("sesionesEstimadas"))));
        post("/api/tratamientos", "{\"nombre\":\"Limpieza\",\"precioBase\":80.555}", admin)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos", hasKey("precioBase")));
        post("/api/tratamientos", "{\"nombre\":\"Limpieza\"}", admin)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos", hasKey("precioBase")));
    }

    @Test
    void inexistenteResponde404() throws Exception {
        get("/api/tratamientos/999", admin).andExpect(status().isNotFound());
        put("/api/tratamientos/999", "{\"nombre\":\"X\",\"precioBase\":1}", admin).andExpect(status().isNotFound());
        delete("/api/tratamientos/999", admin).andExpect(status().isNotFound());
    }

    @Test
    void soloElAdminModificaElCatalogo() throws Exception {
        long id = crear("/api/tratamientos", "{\"nombre\":\"Limpieza\",\"precioBase\":80}", admin);
        long sede = crear("/api/sedes", "{\"nombre\":\"Miraflores\",\"direccion\":\"Av. Larco 100\",\"distrito\":\"Miraflores\"}", admin);
        crear("/api/usuarios", "{\"email\":\"recepcion@paradise.pe\",\"password\":\"%s\",\"rol\":\"RECEPCION\",\"sedeIds\":[%d]}".formatted(CLAVE, sede), admin);
        crear("/api/odontologos", "{\"email\":\"lucia@paradise.pe\",\"password\":\"%s\",\"nombres\":\"Lucía\",\"apellidos\":\"Ramos\",\"cop\":\"COP-1\"}".formatted(CLAVE), admin);

        for (String email : new String[] {"recepcion@paradise.pe", "lucia@paradise.pe"}) {
            String token = login(email, CLAVE);
            String json = "{\"nombre\":\"Otro\",\"precioBase\":1}";
            get("/api/tratamientos", token).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
            get("/api/tratamientos/" + id, token).andExpect(status().isOk());
            post("/api/tratamientos", json, token).andExpect(status().isForbidden());
            put("/api/tratamientos/" + id, json, token).andExpect(status().isForbidden());
            delete("/api/tratamientos/" + id, token).andExpect(status().isForbidden());
        }
        get("/api/tratamientos", null).andExpect(status().isUnauthorized());
    }
}
