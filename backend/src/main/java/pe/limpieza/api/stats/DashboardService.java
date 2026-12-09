package pe.limpieza.api.stats;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.limpieza.api.absence.Absence;
import pe.limpieza.api.absence.AbsenceRepository;
import pe.limpieza.api.assignment.Assignment;
import pe.limpieza.api.assignment.AssignmentRepository;
import pe.limpieza.api.assignment.AssignmentStatus;
import pe.limpieza.api.common.ApiException;
import pe.limpieza.api.common.TimeUtils;
import pe.limpieza.api.user.Role;
import pe.limpieza.api.user.User;
import pe.limpieza.api.user.UserRepository;

@Service
public class DashboardService {

    static final int TREND_WEEKS = 8;
    static final int MAX_DAYS = 92;
    static final int TOP_ZONES = 5;

    private final AssignmentRepository assignments;
    private final AbsenceRepository absences;
    private final UserRepository users;
    private final Clock clock;

    public DashboardService(AssignmentRepository assignments, AbsenceRepository absences, UserRepository users,
                            Clock clock) {
        this.assignments = assignments;
        this.absences = absences;
        this.users = users;
        this.clock = clock;
    }

    /**
     * Mismas reglas que {@link StatsService}: {@code pct = hechas / (asignadas − pendientes de días futuros)}.
     * Trabajadores: solo los activos (los totales suman lo de ellos). Zonas: todas las tarjetas del periodo.
     * La tendencia son las 8 semanas que terminan en la semana de {@code to} (o la actual, si {@code to} es futuro).
     */
    @Transactional(readOnly = true)
    public DashboardDto get(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw ApiException.validation("to", "Debe ser igual o posterior a from");
        }
        if (ChronoUnit.DAYS.between(from, to) >= MAX_DAYS) {
            throw ApiException.validation("to", "El periodo no puede pasar de " + MAX_DAYS + " días");
        }
        LocalDate today = TimeUtils.today(clock);
        // La tendencia termina en la semana de `to`, o en la actual si `to` es futuro (no mostrar semanas vacías).
        LocalDate trendEnd = to.isAfter(today) ? today : to;
        LocalDate lastWeek = trendEnd.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
        LocalDate trendStart = lastWeek.minusWeeks(TREND_WEEKS - 1);
        LocalDate queryFrom = from.isBefore(trendStart) ? from : trendStart;
        LocalDate queryTo = to.isAfter(lastWeek.plusDays(6)) ? to : lastWeek.plusDays(6);

        List<Assignment> all = assignments.findByDateBetween(queryFrom, queryTo);
        Predicate<Assignment> inPeriod = a -> !a.getDate().isBefore(from) && !a.getDate().isAfter(to);
        List<Assignment> period = all.stream().filter(inPeriod).toList();

        List<User> active = users.findByRoleAndActiveTrueOrderByFullNameAsc(Role.WORKER);
        Set<Long> activeIds = active.stream().map(User::getId).collect(Collectors.toSet());
        Map<Long, List<Assignment>> periodByWorker = byWorker(period);
        Map<Long, List<Assignment>> allByWorker = byWorker(all);
        Map<Long, Long> absenceDays = absences.findByDateBetweenOrderByDateAscIdAsc(from, to).stream()
                .collect(Collectors.groupingBy(a -> a.getWorker().getId(), Collectors.counting()));

        List<DashboardDto.WorkerStats> workers = active.stream().map(u -> {
            List<Assignment> list = periodByWorker.getOrDefault(u.getId(), List.of());
            return new DashboardDto.WorkerStats(u.getId(), u.getFullName(), u.getColor(), list.size(),
                    count(list, AssignmentStatus.DONE), count(list, AssignmentStatus.SKIPPED),
                    count(list, AssignmentStatus.PENDING), pct(list, today), photoPct(list), avgDoneTime(list),
                    absenceDays.getOrDefault(u.getId(), 0L).intValue(),
                    trend(allByWorker.getOrDefault(u.getId(), List.of()), trendStart, today));
        }).toList();

        List<Assignment> team = period.stream()
                .filter(a -> a.getWorker() != null && activeIds.contains(a.getWorker().getId())).toList();
        List<Assignment> teamAll = all.stream()
                .filter(a -> a.getWorker() != null && activeIds.contains(a.getWorker().getId())).toList();
        int teamAbsences = absenceDays.entrySet().stream().filter(e -> activeIds.contains(e.getKey()))
                .mapToInt(e -> e.getValue().intValue()).sum();
        DashboardDto.Totals totals = new DashboardDto.Totals(team.size(), count(team, AssignmentStatus.DONE),
                count(team, AssignmentStatus.SKIPPED), count(team, AssignmentStatus.PENDING), pct(team, today),
                photoPct(team), avgDoneTime(team), teamAbsences);

        return new DashboardDto(from, to, totals, trend(teamAll, trendStart, today), workers, zones(period, today));
    }

    private static List<DashboardDto.ZoneMiss> zones(List<Assignment> period, LocalDate today) {
        Map<Long, List<Assignment>> byZone = period.stream()
                .collect(Collectors.groupingBy(a -> a.getZone().getId(), LinkedHashMap::new, Collectors.toList()));
        List<DashboardDto.ZoneMiss> out = new ArrayList<>();
        for (List<Assignment> list : byZone.values()) {
            int missed = (int) list.stream().filter(a -> missed(a, today)).count();
            if (missed > 0) {
                out.add(new DashboardDto.ZoneMiss(list.get(0).getZone().getId(), list.get(0).getZone().getName(),
                        list.size(), missed, (int) Math.round(missed * 100.0 / list.size())));
            }
        }
        out.sort(Comparator.comparingInt(DashboardDto.ZoneMiss::missed).reversed()
                .thenComparing(Comparator.comparingInt((DashboardDto.ZoneMiss z) -> z.missPct()).reversed())
                .thenComparing(DashboardDto.ZoneMiss::name));
        return out.size() > TOP_ZONES ? out.subList(0, TOP_ZONES) : out;
    }

    private static boolean missed(Assignment a, LocalDate today) {
        return a.getStatus() == AssignmentStatus.SKIPPED
                || (a.getStatus() == AssignmentStatus.PENDING && a.getDate().isBefore(today));
    }

    private static List<DashboardDto.WeekPoint> trend(List<Assignment> list, LocalDate trendStart, LocalDate today) {
        List<DashboardDto.WeekPoint> out = new ArrayList<>(TREND_WEEKS);
        for (int i = 0; i < TREND_WEEKS; i++) {
            LocalDate ws = trendStart.plusWeeks(i);
            LocalDate we = ws.plusDays(6);
            List<Assignment> week = list.stream()
                    .filter(a -> !a.getDate().isBefore(ws) && !a.getDate().isAfter(we)).toList();
            out.add(new DashboardDto.WeekPoint(ws, pct(week, today)));
        }
        return out;
    }

    static Integer pct(List<Assignment> list, LocalDate today) {
        long futurePending = list.stream()
                .filter(a -> a.getStatus() == AssignmentStatus.PENDING && a.getDate().isAfter(today)).count();
        long divisor = list.size() - futurePending;
        return divisor == 0 ? null : (int) Math.round(count(list, AssignmentStatus.DONE) * 100.0 / divisor);
    }

    /** De lo hecho, cuánto tiene foto (las borradas por antigüedad cuentan: sí la tuvieron). */
    static Integer photoPct(List<Assignment> list) {
        List<Assignment> done = list.stream().filter(a -> a.getStatus() == AssignmentStatus.DONE).toList();
        if (done.isEmpty()) {
            return null;
        }
        long withPhoto = done.stream().filter(a -> a.getPhotoUrl() != null || a.isPhotoExpired()).count();
        return (int) Math.round(withPhoto * 100.0 / done.size());
    }

    /** Hora promedio (Lima) en que se marcó como hecho. */
    static String avgDoneTime(List<Assignment> list) {
        OptionalDouble avg = list.stream()
                .filter(a -> a.getStatus() == AssignmentStatus.DONE && a.getDoneAt() != null)
                .mapToInt(a -> {
                    var t = a.getDoneAt().atZoneSameInstant(TimeUtils.LIMA).toLocalTime();
                    return t.getHour() * 60 + t.getMinute();
                })
                .average();
        if (avg.isEmpty()) {
            return null;
        }
        int m = (int) Math.round(avg.getAsDouble());
        return "%02d:%02d".formatted(m / 60, m % 60);
    }

    private static Map<Long, List<Assignment>> byWorker(List<Assignment> list) {
        return list.stream().filter(a -> a.getWorker() != null)
                .collect(Collectors.groupingBy(a -> a.getWorker().getId()));
    }

    private static int count(List<Assignment> list, AssignmentStatus status) {
        return (int) list.stream().filter(a -> a.getStatus() == status).count();
    }
}
