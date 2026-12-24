-- Horarios semanales sin cruces: un odontólogo no puede tener dos turnos que se crucen el mismo día
-- (aunque sean en sedes distintas) y un consultorio no puede estar asignado a dos turnos a la vez.
-- PostgreSQL no trae un rango de horas del día, así que se crea uno sobre el tipo TIME.

CREATE TYPE timerange AS RANGE (subtype = time);

ALTER TABLE horario_odontologo ADD CONSTRAINT horario_odontologo_sin_cruce
    EXCLUDE USING gist (odontologo_id WITH =, dia_semana WITH =, timerange(hora_inicio, hora_fin) WITH &&);

ALTER TABLE horario_odontologo ADD CONSTRAINT horario_consultorio_sin_cruce
    EXCLUDE USING gist (consultorio_id WITH =, dia_semana WITH =, timerange(hora_inicio, hora_fin) WITH &&);

CREATE INDEX bloqueo_agenda_rango_idx ON bloqueo_agenda USING gist (rango);
