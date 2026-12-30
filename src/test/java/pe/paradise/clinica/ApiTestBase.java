package pe.paradise.clinica;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

/** Base de los tests de API: HTTP real (MockMvc) → servicios → PostgreSQL real, con login JWT de verdad. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
abstract class ApiTestBase {

    static final String CLAVE = "clave-segura-123";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;

    /** Crea un ADMIN directo en la base (el primero no se puede crear por la API) y devuelve su token. */
    String adminToken() throws Exception {
        jdbc.update("INSERT INTO usuario (email, password_hash, rol) VALUES ('admin@paradise.pe', ?, 'ADMIN')", encoder.encode(CLAVE));
        return login("admin@paradise.pe", CLAVE);
    }

    String login(String email, String clave) throws Exception {
        String body = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, clave)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    ResultActions get(String url, String token) throws Exception {
        return mvc.perform(conToken(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(url), token));
    }

    ResultActions post(String url, String json, String token) throws Exception {
        return mvc.perform(conToken(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(url), token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    ResultActions put(String url, String json, String token) throws Exception {
        return mvc.perform(conToken(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(url), token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    ResultActions patch(String url, String json, String token) throws Exception {
        return mvc.perform(conToken(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(url), token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    ResultActions delete(String url, String token) throws Exception {
        return mvc.perform(conToken(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(url), token));
    }

    long crear(String url, String json, String token) throws Exception {
        return id(post(url, json, token).andExpect(status().isCreated()));
    }

    static long id(ResultActions r) throws Exception {
        return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    private static MockHttpServletRequestBuilder conToken(MockHttpServletRequestBuilder b, String token) {
        return token == null ? b : b.header("Authorization", "Bearer " + token);
    }
}
