package pe.paradise.clinica.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI documentacion() {
        return new OpenAPI().info(new Info()
                .title("Clínica Dental Paradise · API")
                .version("0.1.0")
                .description("Gestión de sedes, consultorios, odontólogos, pacientes y citas sin cruces de horario."));
    }
}
