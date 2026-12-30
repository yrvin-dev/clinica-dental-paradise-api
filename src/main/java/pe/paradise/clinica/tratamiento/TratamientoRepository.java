package pe.paradise.clinica.tratamiento;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TratamientoRepository extends JpaRepository<Tratamiento, Long> {
    List<Tratamiento> findByActivoTrueOrderByNombre();
}
