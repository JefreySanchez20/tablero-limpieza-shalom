package pe.limpieza.api.board;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RotationPlannerTest {

    private static final LocalDate MON = LocalDate.of(2026, 12, 7);
    private static final List<Long> FOUR = List.of(1L, 2L, 3L, 4L);

    /** zona → dificultad */
    private static final Map<Long, Integer> ZONES = Map.of(10L, 3, 11L, 3, 12L, 2, 13L, 1);

    @Test
    void spreadsPointsEvenlyOverTheWeek() {
        RotationPlanner p = new RotationPlanner(MON, List.of(), Map.of());
        Map<Long, Integer> totals = new HashMap<>();
        for (int d = 0; d < 7; d++) {
            for (Long zone : List.of(10L, 11L, 12L, 13L)) { // ya vienen por dificultad desc
                Long w = p.choose(zone, ZONES.get(zone), MON.plusDays(d), FOUR);
                totals.merge(w, ZONES.get(zone), Integer::sum);
            }
        }
        int max = totals.values().stream().max(Integer::compare).orElseThrow();
        int min = totals.values().stream().min(Integer::compare).orElseThrow();
        assertThat(totals).hasSize(4);
        assertThat(max - min).isLessThanOrEqualTo(3); // como mucho, una zona pesada de diferencia
        assertThat(totals.values().stream().mapToInt(Integer::intValue).sum()).isEqualTo(7 * 9);
    }

    @Test
    void rotatesTheSameZoneAmongWorkers() {
        RotationPlanner p = new RotationPlanner(MON, List.of(), Map.of());
        List<Long> who = new ArrayList<>();
        // Una sola zona por día: todos empatan en puntos al inicio de cada vuelta → debe rotar.
        for (int d = 0; d < 4; d++) {
            who.add(p.choose(10L, 3, MON.plusDays(d), FOUR));
        }
        assertThat(who).containsExactlyInAnyOrder(1L, 2L, 3L, 4L);
    }

    @Test
    void prefersWhoDidTheZoneFewerTimesInTheLastFourWeeks() {
        List<RotationPlanner.Past> history = List.of(
                new RotationPlanner.Past(1L, 10L, MON.minusDays(7), 3),
                new RotationPlanner.Past(1L, 10L, MON.minusDays(14), 3),
                new RotationPlanner.Past(2L, 10L, MON.minusDays(21), 3));
        RotationPlanner p = new RotationPlanner(MON, history, Map.of());
        assertThat(p.choose(10L, 3, MON, List.of(1L, 2L, 3L))).isEqualTo(3L); // nunca la hizo
        assertThat(p.choose(10L, 3, MON.plusDays(1), List.of(1L, 2L))).isEqualTo(2L); // 1 vez vs 2
    }

    @Test
    void tieOnCountGoesToOldestDateThenNeverFirst() {
        Map<Long, Map<Long, LocalDate>> last = Map.of(
                1L, Map.of(10L, LocalDate.of(2026, 9, 1)),
                2L, Map.of(10L, LocalDate.of(2026, 8, 1)));
        RotationPlanner p = new RotationPlanner(MON, List.of(), last);
        assertThat(p.choose(10L, 3, MON, List.of(1L, 2L))).isEqualTo(2L);

        RotationPlanner q = new RotationPlanner(MON, List.of(), last);
        assertThat(q.choose(10L, 3, MON, List.of(1L, 2L, 5L))).isEqualTo(5L); // nunca = primero
    }

    @Test
    void existingAssignmentsOfTheWeekCountAsPoints() {
        RotationPlanner p = new RotationPlanner(MON, List.of(
                new RotationPlanner.Past(1L, 11L, MON, 3),
                new RotationPlanner.Past(2L, 13L, MON, 1)), Map.of());
        assertThat(p.points(1L)).isEqualTo(3);
        assertThat(p.choose(12L, 2, MON.plusDays(1), List.of(1L, 2L, 3L))).isEqualTo(3L);
        assertThat(p.choose(12L, 2, MON.plusDays(2), List.of(1L, 2L))).isEqualTo(2L);
    }

    @Test
    void historyOutsideTheWeekDoesNotCountAsPoints() {
        RotationPlanner p = new RotationPlanner(MON, List.of(new RotationPlanner.Past(1L, 11L, MON.minusDays(1), 3)), Map.of());
        assertThat(p.points(1L)).isZero();
    }

    @Test
    void returnsNullWhenNobodyIsAvailable() {
        RotationPlanner p = new RotationPlanner(MON, List.of(), Map.of());
        assertThat(p.choose(10L, 3, MON, List.of())).isNull();
    }

    @Test
    void tieBreaksById() {
        RotationPlanner p = new RotationPlanner(MON, List.of(), Map.of());
        assertThat(p.choose(10L, 3, MON, List.of(7L, 3L, 5L))).isEqualTo(3L);
    }

    @Test
    void everyAvailableWorkerGetsSomethingEveryDay() {
        // Caso real: 6 trabajadores, 8 zonas de la misma dificultad todos los días, una falta algunos días.
        List<Long> six = List.of(1L, 2L, 3L, 4L, 5L, 6L);
        List<Long> zones = List.of(20L, 21L, 22L, 23L, 24L, 25L, 26L, 27L);
        RotationPlanner p = new RotationPlanner(MON, List.of(), Map.of());
        Map<Long, Integer> week = new HashMap<>();
        for (int d = 0; d < 7; d++) {
            List<Long> available = new ArrayList<>(six);
            if (d == 3) available.remove(1L);
            if (d == 4) available.remove(3L);
            Map<Long, Integer> today = new HashMap<>();
            for (Long z : zones) {
                Long w = p.choose(z, 2, MON.plusDays(d), available);
                today.merge(w, 1, Integer::sum);
                week.merge(w, 1, Integer::sum);
            }
            assertThat(today.keySet()).as("día %d", d).containsExactlyInAnyOrderElementsOf(available);
            assertThat(today.values()).as("día %d", d).allMatch(n -> n <= 2);
        }
        int max = week.values().stream().max(Integer::compare).orElseThrow();
        int min = week.values().stream().min(Integer::compare).orElseThrow();
        assertThat(max - min).isLessThanOrEqualTo(2);
    }
}
