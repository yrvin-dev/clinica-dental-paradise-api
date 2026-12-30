# CLAUDE.md

Guía para Claude Code (claude.ai/code) al trabajar en este repositorio.

## Qué es

API REST de gestión para "Clínica Dental Paradise", una clínica dental ficticia con varias sedes. Es un proyecto de portafolio de Yrvin Arana para mostrar backend: Java 21, Spring Boot 4.2, Spring Security con JWT, Spring Data JPA, JdbcClient, PostgreSQL 17, Flyway, JUnit 5, Testcontainers y Springdoc (Swagger). El código, los mensajes de error y la documentación están en español.

## Comandos

Requisitos: Java 21 y **Docker Desktop abierto**, con la integración WSL activada. Los tests y la app necesitan Docker.

```bash
./mvnw test                      # todos los tests, contra PostgreSQL real (Testcontainers)
./mvnw test -Dtest=AgendaApiTest # una clase de test
APP_ADMIN_EMAIL=admin@paradise.local APP_ADMIN_PASSWORD=una-clave-larga ./mvnw spring-boot:run
```

`spring-boot:run` levanta PostgreSQL con `compose.yaml` (volumen `paradise-data`) y aplica las migraciones. Swagger queda en `http://localhost:8080/swagger-ui.html`. Para detener la app, mata el proceso `java` por su PID: `pgrep -f` con el nombre de la clase también encuentra la shell que lanzó el comando.

## Arquitectura

- **Paquetes por funcionalidad** en `pe.paradise.clinica`: `sede` (sedes y consultorios), `odontologo`, `paciente`, `tratamiento` (catálogo), `presupuesto`, `cita`, `agenda` (horarios, bloqueos, disponibilidad, `ReglasAgenda`), `auth` (login, usuarios, admin inicial), `comun` (errores, `UsuarioActual`) y `config` (seguridad, JWT, OpenAPI, reloj).
- **El esquema lo manda Flyway** (`src/main/resources/db/migration`, `V1`…`V4`). Hibernate está en `ddl-auto=validate`. Nunca edites una migración ya subida: crea una nueva `V<n>__descripcion.sql`.
- **JPA para entidades simples** (Sede, Consultorio, Odontologo, Paciente, Tratamiento). **`JdbcClient` con SQL directo** para citas, horarios, bloqueos, usuarios y disponibilidad, porque usan rangos (`tstzrange`, `timerange`) que JPA no maneja bien, y para presupuestos, por sus totales calculados y el bloqueo de filas.
- **Las reglas de no cruce las garantiza PostgreSQL** con restricciones `EXCLUDE USING gist`:
  - cita por odontólogo y por consultorio (V1)
  - turno semanal por odontólogo y por consultorio, con el tipo propio `timerange` (V3)
  
  El servicio no consulta antes: inserta y `ManejadorErrores` traduce el nombre de la restricción a un 409 en español (mapa `RESTRICCIONES`). Una restricción nueva necesita su mensaje en ese mapa.
- **Deadlocks:** con dos EXCLUDE en la misma tabla, dos reservas simultáneas idénticas pueden bloquearse entre sí. `PessimisticLockingFailureException` también se responde 409. El test `dosReservasSimultaneasDelMismoHorario_soloUnaGana` lo cubre.
- **Errores** en RFC 9457 (`ProblemDetail`):
  - 400: validación, con el mapa `campos`
  - 401: login fallido
  - 403: rol o sede sin acceso
  - 404: no encontrado
  - 409: choque con datos existentes
  - 422: regla de negocio (`ReglaNegocioException`)
- **Seguridad en dos capas:**
  - por rol en la URL, en `SeguridadConfig`
  - por sede y por dueño en los servicios, con `UsuarioActual`: `exigirSede()` deja pasar al ADMIN y a quien tenga la sede en `usuario_sede`; `odontologoId()` limita al odontólogo a lo suyo
  
  Las sedes se leen de la base en cada petición, no del token.
- **JWT HS256** firmado con `APP_JWT_SECRET`, de 32 o más bytes. Con `APP_ENTORNO=produccion`, la app no arranca si usa el secreto de desarrollo. El claim `rol` se convierte en `ROLE_<rol>`. El primer ADMIN se crea al arrancar con `APP_ADMIN_EMAIL` y `APP_ADMIN_PASSWORD` (`AdminInicial`). La migración V2 crea un usuario técnico inactivo `sistema@paradise.local` que ya no se usa; no lo borres, porque los tests lo conservan.
- **Fechas:** se guardan como `timestamptz` y la API recibe hora local de la clínica (`LocalDateTime`, `app.zona-horaria=America/Lima`). Responde con `OffsetDateTime` en -05:00. Usa el bean `Clock` para "ahora".
- **Nada se borra físicamente** (columna `activo` o estado `CANCELADA`), salvo horarios y bloqueos, que son configuración, y los ítems de un presupuesto en BORRADOR.
- **Una cita** debe caer dentro de un turno del odontólogo en esa sede y fuera de bloqueos (`ReglasAgenda`). Los estados siguen `EstadoCita.puedePasarA`.
- **Un presupuesto** copia el precio del catálogo en cada ítem, y su total se calcula. El odontólogo debe tener un turno en la sede. Todo cambio bloquea antes la fila (`PresupuestoRepository.bloquear`, `FOR UPDATE`) y revisa el estado ya bloqueado. La pieza FDI se valida en `@PiezaFdi` y en la restricción de V4: cambia las dos juntas.

## Tests

- **`EsquemaCitasTest`:** restricciones de la base con SQL directo.
- **`ApiTestBase`:** base de los tests de API: MockMvc, login real y helpers `get`, `post`, `put`, `patch`, `delete` y `crear` con token.
- **`CitaApiTest`, `SeguridadApiTest`, `AgendaApiTest`, `TratamientoApiTest` y `PresupuestoApiTest`:** heredan de `ApiTestBase`.
- **Limpieza:** cada test limpia con `LimpiezaBd.limpiar(jdbc)`.
- **Fechas de prueba:** usan el lunes `2030-03-04` y necesitan un turno de lunes para el odontólogo.
- **Peticiones con tildes:** en MockMvc escribe la URL con la tilde tal cual (`?q=pérez`). No la codifiques a mano, porque se codifica dos veces.

## Pendientes (roadmap)

1. Pagos (el catálogo y los presupuestos ya están): abonos sobre presupuestos aceptados, anulación con motivo y saldo calculado (nunca guardado).
2. Cifrado AES-256-GCM de alergias, antecedentes y notas clínicas, con auditoría de lecturas.
3. Recordatorios de cita con `@Scheduled`, usando la tabla `recordatorio`.
4. Límite de intentos de login, y revocar los tokens de usuarios desactivados.
5. Despliegue en Railway con Swagger público y CI en GitHub Actions.
6. Caso de estudio en el portafolio (repo `yrvin-dev/portafolio`).
