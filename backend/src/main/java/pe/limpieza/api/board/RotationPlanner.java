package pe.limpieza.api.board;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

/**
 * Reparto equitativo, sin dependencias de Spring ni de la BD (se testea con datos en memoria).
 *
 * <p>Para una zona elige, entre los trabajadores disponibles, al que tenga:
 * <ol>
 *   <li>menos zonas ese mismo día (así todos tienen algo cada día antes de que alguien reciba una segunda),</li>
 *   <li>menos puntos en la semana (suma de la dificultad de sus asignaciones, contando las nuevas),</li>
 *   <li>menos veces esa misma zona en la ventana de las últimas 4 semanas,</li>
 *   <li>la fecha más antigua en que hizo esa zona (nunca = primero),</li>
 *   <li>menor id.</li>
 * </ol>
 * Cada elección actualiza el estado, así que el orden en que se piden las zonas importa
 * (la rotación las pide por dificultad descendente).
 */
public final class RotationPlanner {

    /** Una asignación ya existente que cuenta para el estado inicial. */
    public record Past(Long workerId, Long zoneId, LocalDate date, int difficulty) {
    }

    private final Map<Long, Integer> weekPoints = new HashMap<>();
    private final Map<LocalDate, Map<Long, Integer>> dayCount = new HashMap<>();
    private final Map<Long, Map<Long, Integer>> recentCount = new HashMap<>();
    private final Map<Long, Map<Long, LocalDate>> lastDate = new HashMap<>();

    /**
     * @param weekStart    lunes de la semana que se planifica
     * @param recent       asignaciones con trabajador desde {@code weekStart - 28} hasta el domingo de la semana
     * @param lastDates    última fecha conocida por trabajador → zona antes de la ventana (puede estar vacío)
     */
    public RotationPlanner(LocalDate weekStart, Collection<Past> recent, Map<Long, Map<Long, LocalDate>> lastDates) {
        LocalDate weekEnd = weekStart.plusDays(6);
        lastDates.forEach((w, byZone) -> lastDate.put(w, new HashMap<>(byZone)));
        for (Past p : recent) {
            if (p.workerId() == null) {
                continue;
            }
            if (!p.date().isBefore(weekStart) && !p.date().isAfter(weekEnd)) {
                weekPoints.merge(p.workerId(), p.difficulty(), Integer::sum);
                countDay(p.date(), p.workerId());
            }
            record(p.workerId(), p.zoneId(), p.date());
        }
    }

    /** Elige al trabajador para {@code zoneId} en {@code date}; null si no hay disponibles. */
    public Long choose(Long zoneId, int difficulty, LocalDate date, Collection<Long> available) {
        Long chosen = available.stream()
                .min(Comparator
                        .comparingInt((Long w) -> dayCount.getOrDefault(date, Map.of()).getOrDefault(w, 0))
                        .thenComparingInt(w -> weekPoints.getOrDefault(w, 0))
                        .thenComparingInt(w -> count(w, zoneId))
                        .thenComparing(w -> last(w, zoneId), Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(Comparator.naturalOrder()))
                .orElse(null);
        if (chosen != null) {
            weekPoints.merge(chosen, difficulty, Integer::sum);
            countDay(date, chosen);
            record(chosen, zoneId, date);
        }
        return chosen;
    }

    public int points(Long workerId) {
        return weekPoints.getOrDefault(workerId, 0);
    }

    private void countDay(LocalDate date, Long workerId) {
        dayCount.computeIfAbsent(date, k -> new HashMap<>()).merge(workerId, 1, Integer::sum);
    }

    private void record(Long workerId, Long zoneId, LocalDate date) {
        recentCount.computeIfAbsent(workerId, k -> new HashMap<>()).merge(zoneId, 1, Integer::sum);
        lastDate.computeIfAbsent(workerId, k -> new HashMap<>())
                .merge(zoneId, date, (a, b) -> a.isAfter(b) ? a : b);
    }

    private int count(Long workerId, Long zoneId) {
        return recentCount.getOrDefault(workerId, Map.of()).getOrDefault(zoneId, 0);
    }

    private LocalDate last(Long workerId, Long zoneId) {
        return lastDate.getOrDefault(workerId, Map.of()).get(zoneId);
    }
}
