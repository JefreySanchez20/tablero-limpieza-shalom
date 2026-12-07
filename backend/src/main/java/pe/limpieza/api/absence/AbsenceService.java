package pe.limpieza.api.absence;

import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.limpieza.api.assignment.Assignment;
import pe.limpieza.api.assignment.AssignmentRepository;
import pe.limpieza.api.assignment.AssignmentStatus;
import pe.limpieza.api.board.RotationService;
import pe.limpieza.api.common.ApiException;
import pe.limpieza.api.user.User;
import pe.limpieza.api.user.WorkerService;

@Service
public class AbsenceService {

    private final AbsenceRepository absences;
    private final AssignmentRepository assignments;
    private final WorkerService workerService;
    private final RotationService rotation;

    public AbsenceService(AbsenceRepository absences, AssignmentRepository assignments, WorkerService workerService,
                          RotationService rotation) {
        this.absences = absences;
        this.assignments = assignments;
        this.workerService = workerService;
        this.rotation = rotation;
    }

    @Transactional(readOnly = true)
    public List<AbsenceDto> list(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw ApiException.validation("to", "Debe ser igual o posterior a 'from'");
        }
        return absences.findByDateBetweenOrderByDateAscIdAsc(from, to).stream().map(AbsenceDto::from).toList();
    }

    /**
     * Registra la ausencia. Sus asignaciones PENDING de ese día quedan sin asignar y, si
     * {@code reassign} es true, se reparten con la misma regla de la rotación (solo ese día).
     */
    @Transactional
    public AbsenceDto create(AbsenceRequest req) {
        User worker = workerService.findWorker(req.workerId());
        if (absences.existsByWorkerIdAndDate(worker.getId(), req.date())) {
            throw ApiException.conflict("Ese trabajador ya tiene una ausencia ese día.");
        }
        Absence a = new Absence();
        a.setWorker(worker);
        a.setDate(req.date());
        a.setReason(req.reason() == null || req.reason().isBlank() ? null : req.reason().trim());
        absences.saveAndFlush(a);

        List<Assignment> freed = assignments.findByWorkerIdAndDate(worker.getId(), req.date()).stream()
                .filter(x -> x.getStatus() == AssignmentStatus.PENDING)
                .toList();
        freed.forEach(x -> x.setWorker(null));
        assignments.flush();
        if (Boolean.TRUE.equals(req.reassign()) && !freed.isEmpty()) {
            rotation.reassign(req.date(), freed);
        }
        return AbsenceDto.from(a);
    }

    @Transactional
    public void delete(Long id) {
        Absence a = absences.findById(id).orElseThrow(() -> ApiException.notFound("La ausencia no existe."));
        absences.delete(a);
    }
}
