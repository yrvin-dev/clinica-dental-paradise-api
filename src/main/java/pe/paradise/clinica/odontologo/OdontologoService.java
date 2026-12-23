package pe.paradise.clinica.odontologo;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.paradise.clinica.comun.NoEncontradoException;
import pe.paradise.clinica.odontologo.OdontologoDtos.*;

@Service
@Transactional
public class OdontologoService {

    private final OdontologoRepository odontologos;
    private final JdbcClient jdbc;
    private final PasswordEncoder encoder;

    public OdontologoService(OdontologoRepository odontologos, JdbcClient jdbc, PasswordEncoder encoder) {
        this.odontologos = odontologos;
        this.jdbc = jdbc;
        this.encoder = encoder;
    }

    @Transactional(readOnly = true)
    public List<OdontologoResponse> listar() {
        return odontologos.findAllByOrderByApellidosAscNombresAsc().stream().map(OdontologoResponse::de).toList();
    }

    /** Crea el usuario (rol ODONTOLOGO, contraseña con BCrypt) y su ficha en una sola transacción. */
    public OdontologoResponse crear(OdontologoRequest r) {
        long usuarioId = jdbc.sql("INSERT INTO usuario (email, password_hash, rol) VALUES (?, ?, 'ODONTOLOGO') RETURNING id")
                .params(r.email().toLowerCase().trim(), encoder.encode(r.password()))
                .query(Long.class).single();
        String color = r.colorAgenda() == null ? "#5BC5F5" : r.colorAgenda();
        return OdontologoResponse.de(odontologos.saveAndFlush(
                new Odontologo(usuarioId, r.nombres(), r.apellidos(), r.cop(), r.especialidad(), color)));
    }

    @Transactional(readOnly = true)
    public Odontologo buscar(long id) {
        return odontologos.findById(id).orElseThrow(() -> new NoEncontradoException("No existe el odontólogo " + id + "."));
    }
}
