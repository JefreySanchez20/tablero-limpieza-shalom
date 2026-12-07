package pe.limpieza.api.absence;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AbsenceRepository extends JpaRepository<Absence, Long> {

    @EntityGraph(attributePaths = "worker")
    List<Absence> findByDateBetweenOrderByDateAscIdAsc(LocalDate from, LocalDate to);

    @EntityGraph(attributePaths = "worker")
    List<Absence> findByWorkerIdAndDateBetweenOrderByDateAsc(Long workerId, LocalDate from, LocalDate to);

    boolean existsByWorkerIdAndDate(Long workerId, LocalDate date);
}
