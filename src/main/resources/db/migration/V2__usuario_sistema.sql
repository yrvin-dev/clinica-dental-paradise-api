-- Usuario técnico que figura como "creado_por" mientras no exista el login (se reemplaza por el usuario autenticado).
-- No puede iniciar sesión: está inactivo y su hash no es un BCrypt válido.
INSERT INTO usuario (email, password_hash, rol, activo)
VALUES ('sistema@paradise.local', '!', 'ADMIN', FALSE);
