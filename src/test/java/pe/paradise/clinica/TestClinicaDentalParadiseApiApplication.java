package pe.paradise.clinica;

import org.springframework.boot.SpringApplication;

public class TestClinicaDentalParadiseApiApplication {

	public static void main(String[] args) {
		SpringApplication.from(ClinicaDentalParadiseApiApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
