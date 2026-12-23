package pe.paradise.clinica.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Reloj inyectable: en los tests se puede fijar la hora. */
@Configuration
public class RelojConfig {

    @Bean
    Clock reloj() { return Clock.systemUTC(); }
}
