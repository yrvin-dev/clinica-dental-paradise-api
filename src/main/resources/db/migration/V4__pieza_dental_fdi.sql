-- La regla de V1 (entre 11 y 85) aceptaba piezas que no existen, como 19, 40 o 56.
-- Numeración FDI: adultos 11–18, 21–28, 31–38, 41–48; dientes de leche 51–55, 61–65, 71–75, 81–85.

ALTER TABLE presupuesto_item DROP CONSTRAINT presupuesto_item_pieza_dental_check;

ALTER TABLE presupuesto_item ADD CONSTRAINT presupuesto_item_pieza_fdi CHECK (
    (pieza_dental / 10 BETWEEN 1 AND 4 AND pieza_dental % 10 BETWEEN 1 AND 8)
    OR (pieza_dental / 10 BETWEEN 5 AND 8 AND pieza_dental % 10 BETWEEN 1 AND 5));

CREATE INDEX presupuesto_paciente_idx ON presupuesto (paciente_id);
CREATE INDEX presupuesto_item_presupuesto_idx ON presupuesto_item (presupuesto_id);
