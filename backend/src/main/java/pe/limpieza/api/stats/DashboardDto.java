package pe.limpieza.api.stats;

import java.time.LocalDate;
import java.util.List;

/**
 * Indicadores del Resumen para un periodo (semana o mes).
 * Porcentajes redondeados; {@code null} cuando no hay nada que medir. Horas en Lima, "HH:mm".
 */
public record DashboardDto(LocalDate from, LocalDate to, Totals totals, List<WeekPoint> teamTrend,
                           List<WorkerStats> workers, List<ZoneMiss> zones) {

    public record Totals(int assigned, int done, int skipped, int pending, Integer pct, Integer photoPct,
                         String avgDoneTime, int absenceDays) {
    }

    /** % de cumplimiento de una semana (lunes). */
    public record WeekPoint(LocalDate weekStart, Integer pct) {
    }

    public record WorkerStats(Long workerId, String fullName, String color, int assigned, int done, int skipped,
                              int pending, Integer pct, Integer photoPct, String avgDoneTime, int absenceDays,
                              List<WeekPoint> trend) {
    }

    /** Zona que quedó sin hacer: "No se hizo" o pendiente de un día que ya pasó. */
    public record ZoneMiss(Long zoneId, String name, int assigned, int missed, Integer missPct) {
    }
}
