package pe.limpieza.api.zone;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ZoneRepository extends JpaRepository<Zone, Long> {

    @EntityGraph(attributePaths = "checklist")
    List<Zone> findAllByOrderBySortOrderAscNameAsc();

    @EntityGraph(attributePaths = "checklist")
    List<Zone> findByActiveTrueOrderBySortOrderAscNameAsc();
}
