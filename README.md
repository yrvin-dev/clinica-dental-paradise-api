# Clínica Dental Paradise · API

API REST para gestionar una clínica dental con varias sedes: pacientes, odontólogos, agenda de citas, tratamientos, presupuestos, pagos e historia clínica.

> Proyecto de portafolio en desarrollo.

## Stack

Java 21 · Spring Boot 4 · Spring Security (JWT) · Spring Data JPA · PostgreSQL 17 · Flyway · JUnit 5 · Testcontainers · Docker

## Decisiones clave

- **Sin citas duplicadas, garantizado por la base de datos.** Dos restricciones `EXCLUDE USING gist` sobre rangos de tiempo (`tstzrange`) impiden que un odontólogo o un consultorio tengan dos citas que se crucen, aunque dos personas reserven en el mismo instante. Un test lanza 8 reservas simultáneas y comprueba que solo una gana.
- **Turnos y bloqueos.** Cada odontólogo tiene turnos semanales por sede y consultorio; la base de datos impide que se crucen (un tipo `timerange` propio con restricciones EXCLUDE). Una cita solo se acepta dentro del turno del odontólogo en esa sede y fuera de bloqueos (vacaciones de un odontólogo, o feriados para toda la clínica).
- **Turnos libres.** `GET /api/odontologos/{id}/disponibilidad` recorre sus turnos del día cada 15 minutos y descarta lo pasado, sus citas en cualquier sede, las citas del consultorio y los bloqueos.
- **Reservas simultáneas.** Con dos restricciones EXCLUDE en la misma tabla, dos reservas idénticas que llegan a la vez pueden bloquearse entre sí; PostgreSQL detecta el *deadlock* y cancela una. Solo pasa cuando las dos chocan, así que la API también lo responde como **409** ("Ese horario acaba de ser reservado por otra persona").
- **Varias sedes.** El paciente es uno solo para toda la clínica; horarios, citas, presupuestos y pagos pertenecen a una sede, y la base de datos exige que el consultorio sea de la sede de la cita.
- **Permisos por rol y por sede.** Login con JWT (HS256, 8 horas). El ADMIN ve todo; la recepción solo agenda y ve la agenda de sus sedes; el odontólogo solo ve sus propias citas y únicamente puede marcarlas como atendidas o no asistidas. Las sedes se leen de la base en cada petición, así un cambio del administrador rige sin pedir otro token.
- **Presupuestos que no cambian solos.** Cada ítem copia el precio del catálogo y el total se calcula siempre, nunca se guarda. Los ítems solo cambian en BORRADOR; aceptado o rechazado es definitivo. La base solo admite piezas dentales que existen en la numeración FDI.
- **Login seguro.** Contraseñas con BCrypt, el mismo mensaje para correo inexistente o clave incorrecta (y el mismo tiempo de respuesta, para no revelar qué correos existen) y cada inicio de sesión queda en la auditoría.
- **Datos de salud protegidos.** Alergias, antecedentes y notas clínicas se guardan cifrados, y hay una tabla de auditoría de accesos.
- **Nada se borra.** Las citas se cancelan y los registros se desactivan, para no perder la historia clínica.
- **El esquema lo manda Flyway** (`src/main/resources/db/migration`); Hibernate solo lo valida.

## Endpoints

Documentación interactiva en `/swagger-ui.html` con la app en marcha. Los errores siguen el formato RFC 9457 (`application/problem+json`) con mensajes en español.

| Recurso | Endpoints |
|---|---|
| Acceso | `POST /api/auth/login` (público), `GET /api/usuarios/yo`, `POST /api/usuarios`, `PUT /api/usuarios/{id}/sedes`, `DELETE /api/usuarios/{id}` (solo ADMIN) |
| Sedes y consultorios | `GET/POST /api/sedes`, `GET/PUT/DELETE /api/sedes/{id}`, `GET/POST /api/sedes/{id}/consultorios` |
| Odontólogos | `GET/POST /api/odontologos` (crea también su usuario, contraseña con BCrypt) |
| Pacientes | `GET /api/pacientes?q=` (paginado, por documento o nombre), `POST`, `GET/PUT/DELETE /api/pacientes/{id}` |
| Catálogo de tratamientos | `GET /api/tratamientos`, `GET /api/tratamientos/{id}`; `POST`, `PUT` y `DELETE` solo ADMIN |
| Presupuestos | `GET /api/presupuestos?pacienteId=`, `POST /api/presupuestos`, `GET /api/presupuestos/{id}`, `POST /api/presupuestos/{id}/items`, `DELETE /api/presupuestos/{id}/items/{itemId}`, `PATCH /api/presupuestos/{id}/estado` |
| Horarios y bloqueos | `GET/POST /api/odontologos/{id}/horarios`, `DELETE /api/horarios/{id}`, `GET /api/odontologos/{id}/disponibilidad?sedeId=&fecha=&duracionMinutos=`, `GET /api/bloqueos?desde=&hasta=`, `POST /api/bloqueos`, `DELETE /api/bloqueos/{id}` |
| Citas | `GET /api/citas?sedeId=&fecha=` (agenda del día), `POST /api/citas` (409 si el horario está ocupado), `PATCH /api/citas/{id}/horario`, `PATCH /api/citas/{id}/estado` |

"Eliminar" desactiva el registro. Las citas solo pasan por estados permitidos (PROGRAMADA → CONFIRMADA → ATENDIDA, o CANCELADA / NO_ASISTIO, que son finales).

## Ejecutar en local

Requisitos: Java 21 y Docker en ejecución.

```bash
# la primera vez, crea el administrador inicial (solo si no existe ningún ADMIN activo)
APP_ADMIN_EMAIL=admin@paradise.local APP_ADMIN_PASSWORD=una-clave-larga ./mvnw spring-boot:run
./mvnw spring-boot:run   # levanta PostgreSQL con compose.yaml y aplica las migraciones
./mvnw test              # tests contra un PostgreSQL real (Testcontainers)
```

## Variables de entorno

| Variable | Uso |
|---|---|
| `APP_JWT_SECRET` | Clave para firmar los tokens (32+ caracteres). Obligatoria en producción. |
| `APP_ENTORNO` | `produccion` impide arrancar con el secreto de desarrollo. |
| `APP_ADMIN_EMAIL`, `APP_ADMIN_PASSWORD` | Crean el primer administrador si no hay ninguno. |

