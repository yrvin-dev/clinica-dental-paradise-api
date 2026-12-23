# Clínica Dental Paradise · API

API REST para gestionar una clínica dental con varias sedes: pacientes, odontólogos, agenda de citas, tratamientos, presupuestos, pagos e historia clínica.

> Proyecto de portafolio en desarrollo.

## Stack

Java 21 · Spring Boot 4 · Spring Security · Spring Data JPA · PostgreSQL 17 · Flyway · JUnit 5 · Testcontainers · Docker

## Decisiones clave

- **Sin citas duplicadas, garantizado por la base de datos.** Dos restricciones `EXCLUDE USING gist` sobre rangos de tiempo (`tstzrange`) impiden que un odontólogo o un consultorio tengan dos citas que se crucen, aunque dos personas reserven en el mismo instante. Un test lanza 8 reservas simultáneas y comprueba que solo una gana.
- **Varias sedes.** El paciente es uno solo para toda la clínica; horarios, citas, presupuestos y pagos pertenecen a una sede, y la base de datos exige que el consultorio sea de la sede de la cita.
- **Datos de salud protegidos.** Alergias, antecedentes y notas clínicas se guardan cifrados, y hay una tabla de auditoría de accesos.
- **Nada se borra.** Las citas se cancelan y los registros se desactivan, para no perder la historia clínica.
- **El esquema lo manda Flyway** (`src/main/resources/db/migration`); Hibernate solo lo valida.

## Ejecutar en local

Requisitos: Java 21 y Docker en ejecución.

```bash
./mvnw spring-boot:run   # levanta PostgreSQL con compose.yaml y aplica las migraciones
./mvnw test              # tests contra un PostgreSQL real (Testcontainers)
```
