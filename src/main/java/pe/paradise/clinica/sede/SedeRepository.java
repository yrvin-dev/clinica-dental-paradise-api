package pe.paradise.clinica.sede;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SedeRepository extends JpaRepository<Sede, Long> {
    List<Sede> findByActivoTrueOrderByNombre();
}
