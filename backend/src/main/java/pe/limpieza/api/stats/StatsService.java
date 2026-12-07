package pe.limpieza.api.stats;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.limpieza.api.assignment.Assignment;
import pe.limpieza.api.assignment.AssignmentRepository;
import pe.limpieza.api.assignment.AssignmentStatus;
import pe.limpieza.api.common.TimeUtils;
import pe.limpieza.api.user.Role;
import pe.limpieza.api.user.UserRepository;

@Service
public class StatsService {

    private final AssignmentRepository assignments;
    private final UserRepository users;
    private final Clock clock;

    public StatsService(AssignmentRepository assignments, UserRepository users, Clock clock) {
        this.assignments = assignments;
        this.users = users;
        this.clock = clock;
    }

    /**
     * Por trabajador activo: {@code pct = done / (assigned - pendientes de días futuros)}, redondeado.
     * Así, lo que todavía no toca no baja el porcentaje. Divisor 0 → null.
     */
    @Transactional(readOnly = true)
    public List<StatsRow> week(LocalDate weekStart) {
        TimeUtils.requireMonday(weekStart);
        LocalDate today = TimeUtils.today(clock);
        Map<Long, List<Assignment>> byWorker = assignments.findByDateBetween(weekStart, weekStart.plusDays(6)).stream()
                .filter(a -> a.getWorker() != null)
                .collect(Collectors.groupingBy(a -> a.getWorker().getId()));

        return users.findByRoleAndActiveTrueOrderByFullNameAsc(Role.WORKER).stream().map(u -> {
            List<Assignment> list = byWorker.getOrDefault(u.getId(), List.of());
            int done = count(list, AssignmentStatus.DONE);
            int skipped = count(list, AssignmentStatus.SKIPPED);
            int pending = count(list, AssignmentStatus.PENDING);
            long futurePending = list.stream()
                    .filter(a -> a.getStatus() == AssignmentStatus.PENDING && a.getDate().isAfter(today))
                    .count();
            long divisor = list.size() - futurePending;
            Integer pct = divisor == 0 ? null : (int) Math.round(done * 100.0 / divisor);
            return new StatsRow(u.getId(), u.getFullName(), list.size(), done, skipped, pending, pct);
        }).toList();
    }

    private static int count(List<Assignment> list, AssignmentStatus status) {
        return (int) list.stream().filter(a -> a.getStatus() == status).count();
    }
}
