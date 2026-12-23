package pe.paradise.clinica.paciente;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PacienteRepository extends JpaRepository<Paciente, Long> {

    /** Busca por documento exacto o por nombre/apellido (sin distinguir mayúsculas). */
    @Query("""
            SELECT p FROM Paciente p
            WHERE p.activo = true
              AND (:texto IS NULL
                   OR p.numDoc = :texto
                   OR lower(concat(p.nombres, ' ', p.apellidos)) LIKE lower(concat('%', :texto, '%')))
            ORDER BY p.apellidos, p.nombres
            """)
    Page<Paciente> buscar(String texto, Pageable pagina);
}
