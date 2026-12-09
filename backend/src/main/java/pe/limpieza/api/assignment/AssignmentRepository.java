package pe.limpieza.api.assignment;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * El checklist de cada zona NO va en el entity graph: hacer JOIN FETCH de una lista (bag) cuando la
 * misma zona aparece en varias asignaciones duplica los ítems. Se carga por lotes (@BatchSize en Zone).
 */
public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

    @EntityGraph(attributePaths = {"zone", "worker"})
    List<Assignment> findByDateBetween(LocalDate from, LocalDate to);

    @EntityGraph(attributePaths = {"zone", "worker"})
    List<Assignment> findByDate(LocalDate date);

    @EntityGraph(attributePaths = {"zone", "worker"})
    List<Assignment> findByWorkerIdAndDate(Long workerId, LocalDate date);

    @EntityGraph(attributePaths = {"zone", "worker"})
    List<Assignment> findByWorkerIdAndDateBetween(Long workerId, LocalDate from, LocalDate to);

    /** Última fecha en que cada trabajador tuvo cada zona, antes de {@code before}. Filas: [workerId, zoneId, date]. */
    @Query("select a.worker.id, a.zone.id, max(a.date) from Assignment a "
            + "where a.worker is not null and a.date < :before group by a.worker.id, a.zone.id")
    List<Object[]> lastDatesBefore(@Param("before") LocalDate before);

    boolean existsByDateAndZoneId(LocalDate date, Long zoneId);

    boolean existsByZoneId(Long zoneId);

    /** Tarjetas con foto anteriores a {@code cutoff} (limpieza automática). */
    List<Assignment> findByDateBeforeAndPhotoUrlIsNotNull(LocalDate cutoff);

    @Query("select a.photoUrl from Assignment a where a.photoUrl is not null")
    List<String> findAllPhotoUrls();
}
