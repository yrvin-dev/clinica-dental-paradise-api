package pe.paradise.clinica.odontologo;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OdontologoRepository extends JpaRepository<Odontologo, Long> {
    List<Odontologo> findAllByOrderByApellidosAscNombresAsc();
}
