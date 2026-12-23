-- Clínica Dental Paradise: esquema inicial
-- Fechas con zona horaria (timestamptz); se muestran en America/Lima.
-- Nada se borra físicamente: se usan estados y la columna "activo".

CREATE EXTENSION IF NOT EXISTS btree_gist;

-- =========================================================
-- Sedes y consultorios
-- =========================================================
CREATE TABLE sede (
    id          BIGSERIAL PRIMARY KEY,
    nombre      VARCHAR(100) NOT NULL UNIQUE,
    direccion   VARCHAR(200) NOT NULL,
    distrito    VARCHAR(80)  NOT NULL,
    telefono    VARCHAR(20),
    activo      BOOLEAN      NOT NULL DEFAULT TRUE,
    creado_en   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE consultorio (
    id          BIGSERIAL PRIMARY KEY,
    sede_id     BIGINT       NOT NULL REFERENCES sede (id),
    nombre      VARCHAR(60)  NOT NULL,
    activo      BOOLEAN      NOT NULL DEFAULT TRUE,
    UNIQUE (sede_id, nombre),
    UNIQUE (id, sede_id)          -- permite exigir que un consultorio pertenezca a la sede de la cita
);

-- =========================================================
-- Usuarios y odontólogos
-- =========================================================
CREATE TABLE usuario (
    id             BIGSERIAL PRIMARY KEY,
    email          VARCHAR(150) NOT NULL UNIQUE,
    password_hash  VARCHAR(100) NOT NULL,
    rol            VARCHAR(20)  NOT NULL CHECK (rol IN ('ADMIN', 'RECEPCION', 'ODONTOLOGO')),
    activo         BOOLEAN      NOT NULL DEFAULT TRUE,
    creado_en      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- En qué sedes trabaja cada usuario (el ADMIN ve todas)
CREATE TABLE usuario_sede (
    usuario_id  BIGINT NOT NULL REFERENCES usuario (id),
    sede_id     BIGINT NOT NULL REFERENCES sede (id),
    PRIMARY KEY (usuario_id, sede_id)
);

CREATE TABLE odontologo (
    id            BIGSERIAL PRIMARY KEY,
    usuario_id    BIGINT       NOT NULL UNIQUE REFERENCES usuario (id),
    nombres       VARCHAR(80)  NOT NULL,
    apellidos     VARCHAR(80)  NOT NULL,
    cop           VARCHAR(20)  NOT NULL UNIQUE,   -- número del Colegio Odontológico del Perú
    especialidad  VARCHAR(80),
    color_agenda  CHAR(7)      NOT NULL DEFAULT '#5BC5F5' CHECK (color_agenda ~ '^#[0-9A-Fa-f]{6}$')
);

-- =========================================================
-- Pacientes (uno solo para todas las sedes)
-- =========================================================
CREATE TABLE paciente (
    id                BIGSERIAL PRIMARY KEY,
    tipo_doc          VARCHAR(3)   NOT NULL CHECK (tipo_doc IN ('DNI', 'CE', 'PAS')),
    num_doc           VARCHAR(15)  NOT NULL,
    nombres           VARCHAR(80)  NOT NULL,
    apellidos         VARCHAR(80)  NOT NULL,
    fecha_nacimiento  DATE,
    telefono          VARCHAR(20),
    email             VARCHAR(150),
    alergias_cifrado     TEXT,     -- datos de salud: se guardan cifrados (AES-256-GCM) desde la aplicación
    antecedentes_cifrado TEXT,
    activo            BOOLEAN      NOT NULL DEFAULT TRUE,
    creado_en         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (tipo_doc, num_doc)
);

-- =========================================================
-- Agenda
-- =========================================================
CREATE TABLE horario_odontologo (
    id              BIGSERIAL PRIMARY KEY,
    odontologo_id   BIGINT   NOT NULL REFERENCES odontologo (id),
    sede_id         BIGINT   NOT NULL,
    consultorio_id  BIGINT   NOT NULL,
    dia_semana      SMALLINT NOT NULL CHECK (dia_semana BETWEEN 1 AND 7),   -- 1 = lunes (ISO)
    hora_inicio     TIME     NOT NULL,
    hora_fin        TIME     NOT NULL,
    CHECK (hora_inicio < hora_fin),
    FOREIGN KEY (consultorio_id, sede_id) REFERENCES consultorio (id, sede_id)
);

-- Vacaciones, feriados, mantenimiento. sede_id NULL = bloquea todas las sedes.
CREATE TABLE bloqueo_agenda (
    id             BIGSERIAL PRIMARY KEY,
    odontologo_id  BIGINT       REFERENCES odontologo (id),   -- NULL = toda la sede (o toda la clínica)
    sede_id        BIGINT       REFERENCES sede (id),
    rango          TSTZRANGE    NOT NULL CHECK (NOT isempty(rango)),
    motivo         VARCHAR(150) NOT NULL
);

CREATE TABLE cita (
    id              BIGSERIAL PRIMARY KEY,
    paciente_id     BIGINT       NOT NULL REFERENCES paciente (id),
    odontologo_id   BIGINT       NOT NULL REFERENCES odontologo (id),
    sede_id         BIGINT       NOT NULL,
    consultorio_id  BIGINT       NOT NULL,
    rango           TSTZRANGE    NOT NULL CHECK (NOT isempty(rango) AND lower_inc(rango) AND NOT upper_inc(rango)),
    estado          VARCHAR(15)  NOT NULL DEFAULT 'PROGRAMADA'
                    CHECK (estado IN ('PROGRAMADA', 'CONFIRMADA', 'ATENDIDA', 'CANCELADA', 'NO_ASISTIO')),
    motivo          VARCHAR(200),
    creado_por      BIGINT       NOT NULL REFERENCES usuario (id),
    creado_en       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    FOREIGN KEY (consultorio_id, sede_id) REFERENCES consultorio (id, sede_id),

    -- Un odontólogo no puede estar en dos citas a la vez, aunque sean en sedes distintas
    CONSTRAINT cita_odontologo_sin_cruce
        EXCLUDE USING gist (odontologo_id WITH =, rango WITH &&)
        WHERE (estado NOT IN ('CANCELADA', 'NO_ASISTIO')),

    -- Un consultorio no puede tener dos pacientes a la vez
    CONSTRAINT cita_consultorio_sin_cruce
        EXCLUDE USING gist (consultorio_id WITH =, rango WITH &&)
        WHERE (estado NOT IN ('CANCELADA', 'NO_ASISTIO'))
);

CREATE INDEX cita_paciente_idx ON cita (paciente_id);
CREATE INDEX cita_sede_rango_idx ON cita USING gist (sede_id, rango);

-- =========================================================
-- Tratamientos, presupuestos y pagos
-- =========================================================
CREATE TABLE tratamiento_catalogo (
    id                  BIGSERIAL PRIMARY KEY,
    nombre              VARCHAR(100)  NOT NULL UNIQUE,
    precio_base         NUMERIC(10,2) NOT NULL CHECK (precio_base >= 0),
    sesiones_estimadas  SMALLINT      NOT NULL DEFAULT 1 CHECK (sesiones_estimadas > 0),
    activo              BOOLEAN       NOT NULL DEFAULT TRUE
);

CREATE TABLE presupuesto (
    id             BIGSERIAL PRIMARY KEY,
    paciente_id    BIGINT       NOT NULL REFERENCES paciente (id),
    odontologo_id  BIGINT       NOT NULL REFERENCES odontologo (id),
    sede_id        BIGINT       NOT NULL REFERENCES sede (id),
    estado         VARCHAR(10)  NOT NULL DEFAULT 'BORRADOR' CHECK (estado IN ('BORRADOR', 'ACEPTADO', 'RECHAZADO')),
    creado_en      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
-- El total no se guarda: es la suma de sus ítems (así nunca se desincroniza).

CREATE TABLE presupuesto_item (
    id                   BIGSERIAL PRIMARY KEY,
    presupuesto_id       BIGINT        NOT NULL REFERENCES presupuesto (id),
    tratamiento_id       BIGINT        NOT NULL REFERENCES tratamiento_catalogo (id),
    pieza_dental         SMALLINT      CHECK (pieza_dental BETWEEN 11 AND 85),   -- numeración FDI (incluye dientes de leche 51–85)
    precio               NUMERIC(10,2) NOT NULL CHECK (precio >= 0),
    sesiones_realizadas  SMALLINT      NOT NULL DEFAULT 0 CHECK (sesiones_realizadas >= 0)
);

CREATE TABLE pago (
    id              BIGSERIAL PRIMARY KEY,
    presupuesto_id  BIGINT        NOT NULL REFERENCES presupuesto (id),
    sede_id         BIGINT        NOT NULL REFERENCES sede (id),
    monto           NUMERIC(10,2) NOT NULL CHECK (monto > 0),
    metodo          VARCHAR(15)   NOT NULL CHECK (metodo IN ('EFECTIVO', 'YAPE', 'PLIN', 'TARJETA', 'TRANSFERENCIA')),
    pagado_en       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    registrado_por  BIGINT        NOT NULL REFERENCES usuario (id)
);
-- El saldo del paciente se calcula: ítems de presupuestos ACEPTADOS - pagos.

-- =========================================================
-- Historia clínica, recordatorios y auditoría
-- =========================================================
CREATE TABLE evolucion_clinica (
    id             BIGSERIAL PRIMARY KEY,
    cita_id        BIGINT      NOT NULL REFERENCES cita (id),
    odontologo_id  BIGINT      NOT NULL REFERENCES odontologo (id),
    nota_cifrada   TEXT        NOT NULL,
    creado_en      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE recordatorio (
    id               BIGSERIAL PRIMARY KEY,
    cita_id          BIGINT      NOT NULL REFERENCES cita (id),
    canal            VARCHAR(10) NOT NULL CHECK (canal IN ('EMAIL', 'WHATSAPP')),
    programado_para  TIMESTAMPTZ NOT NULL,
    enviado_en       TIMESTAMPTZ,
    estado           VARCHAR(10) NOT NULL DEFAULT 'PENDIENTE' CHECK (estado IN ('PENDIENTE', 'ENVIADO', 'FALLIDO', 'CANCELADO'))
);

CREATE INDEX recordatorio_pendiente_idx ON recordatorio (programado_para) WHERE estado = 'PENDIENTE';

CREATE TABLE auditoria (
    id          BIGSERIAL PRIMARY KEY,
    usuario_id  BIGINT      REFERENCES usuario (id),
    accion      VARCHAR(10) NOT NULL CHECK (accion IN ('VER', 'CREAR', 'EDITAR', 'ELIMINAR', 'LOGIN')),
    entidad     VARCHAR(40) NOT NULL,
    entidad_id  BIGINT,
    ip          INET,
    fecha       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX auditoria_entidad_idx ON auditoria (entidad, entidad_id);
