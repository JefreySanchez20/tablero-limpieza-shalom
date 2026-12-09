package pe.limpieza.api.board;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.limpieza.api.absence.Absence;
import pe.limpieza.api.absence.AbsenceDto;
import pe.limpieza.api.absence.AbsenceRepository;
import pe.limpieza.api.assignment.Assignment;
import pe.limpieza.api.assignment.AssignmentDto;
import pe.limpieza.api.assignment.AssignmentRepository;
import pe.limpieza.api.assignment.AssignmentService;
import pe.limpieza.api.assignment.AssignmentStatus;
import pe.limpieza.api.common.ApiException;
import pe.limpieza.api.common.TimeUtils;
import pe.limpieza.api.photo.PhotosDiscardedEvent;

@Service
public class BoardService {

    private final AssignmentRepository assignments;
    private final AbsenceRepository absences;
    private final RotationService rotation;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public BoardService(AssignmentRepository assignments, AbsenceRepository absences, RotationService rotation,
                        Clock clock,
                        ApplicationEventPublisher events) {
        this.assignments = assignments;
        this.absences = absences;
        this.rotation = rotation;
        this.clock = clock;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public BoardDto getBoard(LocalDate weekStart) {
        TimeUtils.requireMonday(weekStart);
        LocalDate weekEnd = weekStart.plusDays(6);
        return build(weekStart, assignments.findByDateBetween(weekStart, weekEnd),
                absences.findByDateBetweenOrderByDateAscIdAsc(weekStart, weekEnd));
    }

    /** "Mi semana" del trabajador: solo sus asignaciones y sus propias ausencias. */
    @Transactional(readOnly = true)
    public BoardDto workerWeek(Long workerId, LocalDate weekStart) {
        LocalDate ws = weekStart == null ? TimeUtils.currentWeekStart(clock) : weekStart;
        TimeUtils.requireMonday(ws);
        LocalDate we = ws.plusDays(6);
        return build(ws, assignments.findByWorkerIdAndDateBetween(workerId, ws, we),
                absences.findByWorkerIdAndDateBetweenOrderByDateAsc(workerId, ws, we));
    }

    @Transactional
    public BoardDto generate(LocalDate weekStart, boolean overwrite) {
        rotation.generate(weekStart, overwrite);
        return getBoard(weekStart);
    }

    /**
     * Copia la semana {@code from} en {@code to} (mismo día de la semana, zona, trabajador y position), todo
     * en PENDING. Omite las que ya existen en el destino y las de zonas inactivas; si el trabajador está
     * inactivo o ausente ese día, la tarjeta queda sin asignar.
     */
    @Transactional
    public BoardDto duplicate(LocalDate from, LocalDate to) {
        TimeUtils.requireMonday(from);
        TimeUtils.requireMonday(to);
        if (from.equals(to)) {
            throw ApiException.validation("toWeekStart", "Debe ser otra semana");
        }
        long shift = ChronoUnit.DAYS.between(from, to);
        LocalDate toEnd = to.plusDays(6);

        Set<String> existing = assignments.findByDateBetween(to, toEnd).stream()
                .map(a -> key(a.getDate(), a.getZone().getId()))
                .collect(Collectors.toCollection(HashSet::new));
        Set<String> absent = absences.findByDateBetweenOrderByDateAscIdAsc(to, toEnd).stream()
                .map(ab -> key(ab.getDate(), ab.getWorker().getId()))
                .collect(Collectors.toSet());

        List<Assignment> created = new ArrayList<>();
        for (Assignment src : assignments.findByDateBetween(from, from.plusDays(6))) {
            LocalDate date = src.getDate().plusDays(shift);
            if (!src.getZone().isActive() || !existing.add(key(date, src.getZone().getId()))) {
                continue;
            }
            Assignment a = new Assignment();
            a.setDate(date);
            a.setZone(src.getZone());
            var w = src.getWorker();
            boolean keepWorker = w != null && w.isActive() && !absent.contains(key(date, w.getId()));
            a.setWorker(keepWorker ? w : null);
            a.setPosition(src.getPosition());
            a.setStatus(AssignmentStatus.PENDING);
            a.setUpdatedAt(TimeUtils.now(clock));
            created.add(a);
        }
        assignments.saveAll(created);
        assignments.flush();
        return getBoard(to);
    }

    /** Borra solo las PENDING de la semana. */
    @Transactional
    public void clear(LocalDate weekStart) {
        TimeUtils.requireMonday(weekStart);
        List<Assignment> pending = assignments.findByDateBetween(weekStart, weekStart.plusDays(6)).stream()
                .filter(a -> a.getStatus() == AssignmentStatus.PENDING)
                .toList();
        PhotosDiscardedEvent discarded = PhotosDiscardedEvent.of(pending);
        if (discarded != null) {
            events.publishEvent(discarded);
        }
        assignments.deleteAll(pending);
    }

    private BoardDto build(LocalDate weekStart, List<Assignment> list, List<Absence> abs) {
        Map<LocalDate, List<Assignment>> byDate = list.stream().collect(Collectors.groupingBy(Assignment::getDate));
        List<BoardDto.Day> days = new ArrayList<>(7);
        for (int i = 0; i < 7; i++) {
            LocalDate d = weekStart.plusDays(i);
            List<AssignmentDto> dayList = byDate.getOrDefault(d, List.of()).stream()
                    .sorted(AssignmentService.COLUMN_ORDER)
                    .map(AssignmentDto::from)
                    .toList();
            days.add(new BoardDto.Day(d, dayList));
        }
        return new BoardDto(weekStart, days, abs.stream().map(AbsenceDto::from).toList());
    }

    private static String key(LocalDate date, Long id) {
        return date + "#" + id;
    }
}
