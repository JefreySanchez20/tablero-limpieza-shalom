package pe.limpieza.api.assignment;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.limpieza.api.common.ApiException;
import pe.limpieza.api.common.TimeUtils;
import pe.limpieza.api.photo.PhotosDiscardedEvent;
import pe.limpieza.api.push.AssignedTodayEvent;
import pe.limpieza.api.user.User;
import pe.limpieza.api.user.WorkerService;
import pe.limpieza.api.zone.ChecklistItem;
import pe.limpieza.api.zone.Zone;
import pe.limpieza.api.zone.ZoneService;

@Service
public class AssignmentService {

    /** Orden dentro de una columna (día): position, luego zone.sortOrder, luego id. */
    public static final Comparator<Assignment> COLUMN_ORDER = Comparator
            .comparingInt(Assignment::getPosition)
            .thenComparingInt((Assignment a) -> a.getZone().getSortOrder())
            .thenComparing(Assignment::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    private final AssignmentRepository assignments;
    private final ZoneService zoneService;
    private final WorkerService workerService;
    private final Clock clock;
    private final ApplicationEventPublisher events;
    private final pe.limpieza.api.photo.PhotoStorage photoStorage;

    public AssignmentService(AssignmentRepository assignments, ZoneService zoneService, WorkerService workerService,
                             Clock clock, ApplicationEventPublisher events,
                             pe.limpieza.api.photo.PhotoStorage photoStorage) {
        this.assignments = assignments;
        this.zoneService = zoneService;
        this.workerService = workerService;
        this.clock = clock;
        this.events = events;
        this.photoStorage = photoStorage;
    }

    // ---------- Admin ----------

    @Transactional
    public AssignmentDto create(AssignmentRequests.Create req) {
        Zone zone = zoneService.find(req.zoneId());
        if (!zone.isActive()) {
            throw ApiException.validation("zoneId", "La zona está desactivada");
        }
        if (assignments.existsByDateAndZoneId(req.date(), zone.getId())) {
            throw ApiException.conflict("Esa zona ya está asignada ese día.");
        }
        Assignment a = new Assignment();
        a.setDate(req.date());
        a.setZone(zone);
        a.setWorker(req.workerId() == null ? null : activeWorker(req.workerId()));
        a.setPosition(nextPosition(req.date()));
        a.setStatus(AssignmentStatus.PENDING);
        a.setUpdatedAt(TimeUtils.now(clock));
        Assignment saved = assignments.saveAndFlush(a);
        notifyIfAssignedToday(saved, null, null);
        return AssignmentDto.from(saved);
    }

    @Transactional
    public AssignmentDto adminPatch(Long id, AssignmentRequests.AdminPatch req) {
        Assignment a = find(id);
        Long workerBefore = a.getWorker() == null ? null : a.getWorker().getId();
        LocalDate dateBefore = a.getDate();

        if (Boolean.TRUE.equals(req.clearWorker())) {
            a.setWorker(null);
        } else if (req.workerId() != null) {
            a.setWorker(activeWorker(req.workerId()));
        }

        boolean dateChanged = req.date() != null && !req.date().equals(a.getDate());
        if (dateChanged) {
            if (assignments.existsByDateAndZoneId(req.date(), a.getZone().getId())) {
                throw ApiException.conflict("Esa zona ya está asignada ese día.");
            }
            LocalDate oldDate = a.getDate();
            a.setDate(req.date());
            renumber(oldDate, a);
            if (req.position() == null) {
                a.setPosition(nextPosition(req.date()));
            }
        }
        if (req.position() != null) {
            moveInColumn(a, req.position());
        }

        if (req.status() != null) {
            applyStatus(a, req.status());
        }
        if (req.note() != null) {
            a.setNote(req.note().isBlank() ? null : req.note().trim());
        }
        a.setUpdatedAt(TimeUtils.now(clock));
        assignments.flush();
        notifyIfAssignedToday(a, workerBefore, dateBefore);
        return AssignmentDto.from(a);
    }

    /** Push "Te asignaron: Baños" si la tarjeta es de hoy y su trabajador o su fecha acaban de cambiar. */
    private void notifyIfAssignedToday(Assignment a, Long workerBefore, LocalDate dateBefore) {
        if (a.getWorker() == null || !a.getDate().equals(TimeUtils.today(clock))
                || a.getStatus() != AssignmentStatus.PENDING) {
            return;
        }
        boolean changed = !a.getWorker().getId().equals(workerBefore) || !a.getDate().equals(dateBefore);
        if (changed) {
            events.publishEvent(new AssignedTodayEvent(a.getWorker().getId(), a.getZone().getName()));
        }
    }

    @Transactional
    public void delete(Long id) {
        Assignment a = find(id);
        LocalDate date = a.getDate();
        PhotosDiscardedEvent discarded = PhotosDiscardedEvent.of(List.of(a));
        if (discarded != null) {
            events.publishEvent(discarded);
        }
        assignments.delete(a);
        assignments.flush();
        renumber(date, null);
    }

    // ---------- Trabajador ----------

    @Transactional(readOnly = true)
    public List<AssignmentDto> today(Long workerId) {
        return assignments.findByWorkerIdAndDate(workerId, TimeUtils.today(clock)).stream()
                .sorted(COLUMN_ORDER)
                .map(AssignmentDto::from)
                .toList();
    }

    @Transactional
    public AssignmentDto workerPatch(Long workerId, Long id, AssignmentRequests.WorkerPatch req) {
        Assignment a = findOwnToday(workerId, id);

        if (req.status() != null) {
            if (req.status() == AssignmentStatus.SKIPPED) {
                throw ApiException.validation("status", "Solo puedes marcar hecho o pendiente");
            }
            // La foto es obligatoria para marcar "hecho" (si las fotos están activas en el servidor).
            if (req.status() == AssignmentStatus.DONE && a.getStatus() != AssignmentStatus.DONE
                    && a.getPhotoUrl() == null && photoStorage.enabled()) {
                throw new ApiException(org.springframework.http.HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "Primero toma la foto de la zona limpia.", java.util.Map.of("photo", "Requerida"), null);
            }
            applyStatus(a, req.status());
        }
        if (req.checklistDone() != null) {
            Set<Long> valid = new HashSet<>();
            for (ChecklistItem item : a.getZone().getChecklist()) {
                valid.add(item.getId());
            }
            Set<Long> requested = new LinkedHashSet<>(req.checklistDone());
            if (!valid.containsAll(requested)) {
                throw ApiException.validation("checklistDone", "Hay ítems que no son de esta zona");
            }
            a.setChecklistDone(new ArrayList<>(requested));
        }
        if (req.note() != null) {
            a.setNote(req.note().isBlank() ? null : req.note().trim());
        }
        a.setUpdatedAt(TimeUtils.now(clock));
        assignments.flush();
        return AssignmentDto.from(a);
    }

    /** La tarea debe ser del trabajador y de hoy (Lima); si no, 403. */
    public Assignment findOwnToday(Long workerId, Long id) {
        Assignment a = assignments.findById(id).orElseThrow(() -> ApiException.notFound("La tarea no existe."));
        if (a.getWorker() == null || !a.getWorker().getId().equals(workerId)) {
            throw ApiException.forbidden("Esta tarea no es tuya.");
        }
        if (!a.getDate().equals(TimeUtils.today(clock))) {
            throw ApiException.forbidden("Solo puedes marcar las tareas de hoy.");
        }
        return a;
    }

    // ---------- Helpers ----------

    public Assignment find(Long id) {
        return assignments.findById(id).orElseThrow(() -> ApiException.notFound("La asignación no existe."));
    }

    private void applyStatus(Assignment a, AssignmentStatus status) {
        a.setStatus(status);
        a.setDoneAt(status == AssignmentStatus.DONE ? TimeUtils.now(clock) : null);
    }

    private User activeWorker(Long workerId) {
        User w = workerService.findWorker(workerId);
        if (!w.isActive()) {
            throw ApiException.validation("workerId", "El trabajador está desactivado");
        }
        return w;
    }

    private int nextPosition(LocalDate date) {
        return assignments.findByDate(date).stream().mapToInt(Assignment::getPosition).max().orElse(-1) + 1;
    }

    /** Mueve la tarjeta a {@code index} dentro de su columna y renumera la columna desde 0. */
    private void moveInColumn(Assignment target, int index) {
        List<Assignment> column = new ArrayList<>(assignments.findByDate(target.getDate()).stream()
                .filter(x -> !x.getId().equals(target.getId()))
                .sorted(COLUMN_ORDER)
                .toList());
        column.add(Math.min(index, column.size()), target);
        for (int i = 0; i < column.size(); i++) {
            column.get(i).setPosition(i);
        }
    }

    /** Renumera desde 0 la columna {@code date}, excluyendo {@code moved} (que ya salió de ella). */
    private void renumber(LocalDate date, Assignment moved) {
        List<Assignment> column = assignments.findByDate(date).stream()
                .filter(x -> moved == null || !x.getId().equals(moved.getId()))
                .sorted(COLUMN_ORDER)
                .toList();
        for (int i = 0; i < column.size(); i++) {
            column.get(i).setPosition(i);
        }
    }
}
