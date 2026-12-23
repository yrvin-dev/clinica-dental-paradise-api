package pe.paradise.clinica.sede;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsultorioRepository extends JpaRepository<Consultorio, Long> {
    List<Consultorio> findBySedeIdAndActivoTrueOrderByNombre(Long sedeId);
}
