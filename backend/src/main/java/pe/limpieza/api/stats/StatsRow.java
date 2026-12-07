package pe.limpieza.api.stats;

public record StatsRow(Long workerId, String fullName, int assigned, int done, int skipped, int pending,
                       Integer pct) {
}
