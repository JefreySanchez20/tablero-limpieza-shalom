package pe.limpieza.api.common;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

public final class TimeUtils {

    public static final ZoneId LIMA = ZoneId.of("America/Lima");

    private TimeUtils() {
    }

    public static LocalDate today(Clock clock) {
        return LocalDate.now(clock.withZone(LIMA));
    }

    public static OffsetDateTime now(Clock clock) {
        return OffsetDateTime.now(clock.withZone(LIMA));
    }

    public static LocalDate currentWeekStart(Clock clock) {
        return today(clock).with(DayOfWeek.MONDAY);
    }

    public static void requireMonday(LocalDate weekStart) {
        if (weekStart.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw ApiException.validation("weekStart", "Debe ser un lunes");
        }
    }
}
