package pe.limpieza.api.board;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.limpieza.api.absence.Absence;
import pe.limpieza.api.absence.AbsenceRepository;
import pe.limpieza.api.assignment.Assignment;
import pe.limpieza.api.assignment.AssignmentRepository;
import pe.limpieza.api.assignment.AssignmentStatus;
import pe.limpieza.api.common.TimeUtils;
import pe.limpieza.api.photo.PhotosDiscardedEvent;
import pe.limpieza.api.user.Role;
import pe.limpieza.api.user.User;
import pe.limpieza.api.user.UserRepository;
import pe.limpieza.api.zone.Zone;
import pe.limpieza.api.zone.ZoneRepository;

@Service
public class RotationService {

    static final int HISTORY_DAYS = 28;

    /** Zonas más pesadas primero, luego por sortOrder. */
    static final Comparator<Zone> ZONE_ORDER = Comparator.comparingInt(Zone::getDifficulty).reversed()
            .thenComparingInt(Zone::getSortOrder)
            .thenComparing(Zone::getId);

    private final AssignmentRepository assignments;
    private final ZoneRepository zones;
    private final UserRepository users;
    private final AbsenceRepository absences;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public RotationService(AssignmentRepository assignments, ZoneRepository zones, UserRepository users,
                           AbsenceRepository absences, Clock clock,
                           ApplicationEventPublisher events) {
        this.assignments = assignments;
        this.zones = zones;
        this.users = users;
        this.absences = absences;
        this.clock = clock;
        this.events = events;
    }

    /**
     * Llena la semana según los días de cada zona activa. Con {@code overwrite=false} solo crea las que
     * faltan; con {@code overwrite=true} borra antes las PENDING (DONE y SKIPPED se respetan).
     */
    @Transactional
    public void generate(LocalDate weekStart, boolean overwrite) {
        TimeUtils.requireMonday(weekStart);
        LocalDate weekEnd = weekStart.plusDays(6);

        List<Assignment> week = new ArrayList<>(assignments.findByDateBetween(weekStart, weekEnd));
        if (overwrite) {
            List<Assignment> pending = week.stream().filter(a -> a.getStatus() == AssignmentStatus.PENDING).toList();
            PhotosDiscardedEvent discarded = PhotosDiscardedEvent.of(pending);
            if (discarded != null) {
                events.publishEvent(discarded);
            }
            assignments.deleteAll(pending);
            assignments.flush(); // antes de insertar: UNIQUE (date, zone_id)
            week.removeAll(pending);
        }

        List<Zone> activeZones = zones.findByActiveTrueOrderBySortOrderAscNameAsc().stream()
                .sorted(ZONE_ORDER).toList();
        List<Long> workerIds = activeWorkerIds();
        Map<LocalDate, Set<Long>> absent = absentByDate(weekStart, weekEnd);
        RotationPlanner planner = planner(weekStart, week);

        List<Assignment> created = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate d = weekStart.plusDays(i);
            int isoDay = d.getDayOfWeek().getValue();
            List<Assignment> ofDay = week.stream().filter(a -> a.getDate().equals(d)).toList();
            Set<Long> taken = ofDay.stream().map(a -> a.getZone().getId()).collect(Collectors.toSet());
            int nextPos = ofDay.stream().mapToInt(Assignment::getPosition).max().orElse(-1) + 1;
            List<Long> available = available(workerIds, absent.getOrDefault(d, Set.of()));

            for (Zone z : activeZones) {
                if (!z.getDaysOfWeek().contains(isoDay) || taken.contains(z.getId())) {
                    continue;
                }
                Long workerId = planner.choose(z.getId(), z.getDifficulty(), d, available);
                Assignment a = new Assignment();
                a.setDate(d);
                a.setZone(z);
                a.setWorker(workerId == null ? null : users.getReferenceById(workerId));
                a.setPosition(nextPos++);
                a.setStatus(AssignmentStatus.PENDING);
                a.setUpdatedAt(TimeUtils.now(clock));
                created.add(a);
            }
        }
        assignments.saveAll(created);
        assignments.flush();
    }

    /** Reparte {@code unassigned} (todas del mismo día) con la misma regla, solo para ese día. */
    @Transactional
    public void reassign(LocalDate date, List<Assignment> unassigned) {
        LocalDate weekStart = date.with(java.time.DayOfWeek.MONDAY);
        List<Assignment> week = assignments.findByDateBetween(weekStart, weekStart.plusDays(6));
        RotationPlanner planner = planner(weekStart, week);
        List<Long> available = available(activeWorkerIds(),
                absentByDate(date, date).getOrDefault(date, Set.of()));

        unassigned.stream()
                .sorted(Comparator.comparing(Assignment::getZone, ZONE_ORDER))
                .forEach(a -> {
                    Long workerId = planner.choose(a.getZone().getId(), a.getZone().getDifficulty(), date, available);
                    a.setWorker(workerId == null ? null : users.getReferenceById(workerId));
                    a.setUpdatedAt(TimeUtils.now(clock));
                });
        assignments.flush();
    }

    private RotationPlanner planner(LocalDate weekStart, List<Assignment> week) {
        List<Assignment> history = assignments.findByDateBetween(weekStart.minusDays(HISTORY_DAYS), weekStart.minusDays(1));
        List<RotationPlanner.Past> recent = Stream.concat(history.stream(), week.stream())
                .filter(a -> a.getWorker() != null)
                .map(a -> new RotationPlanner.Past(a.getWorker().getId(), a.getZone().getId(), a.getDate(),
                        a.getZone().getDifficulty()))
                .toList();
        Map<Long, Map<Long, LocalDate>> lastDates = new HashMap<>();
        for (Object[] row : assignments.lastDatesBefore(weekStart)) {
            lastDates.computeIfAbsent((Long) row[0], k -> new HashMap<>()).put((Long) row[1], (LocalDate) row[2]);
        }
        return new RotationPlanner(weekStart, recent, lastDates);
    }

    private List<Long> activeWorkerIds() {
        return users.findByRoleAndActiveTrueOrderByFullNameAsc(Role.WORKER).stream().map(User::getId).toList();
    }

    private Map<LocalDate, Set<Long>> absentByDate(LocalDate from, LocalDate to) {
        Map<LocalDate, Set<Long>> map = new HashMap<>();
        for (Absence ab : absences.findByDateBetweenOrderByDateAscIdAsc(from, to)) {
            map.computeIfAbsent(ab.getDate(), k -> new HashSet<>()).add(ab.getWorker().getId());
        }
        return map;
    }

    private static List<Long> available(List<Long> workerIds, Set<Long> absent) {
        return workerIds.stream().filter(id -> !absent.contains(id)).toList();
    }
}
