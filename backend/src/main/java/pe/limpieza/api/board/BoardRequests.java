package pe.limpieza.api.board;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public final class BoardRequests {

    private BoardRequests() {
    }

    public record Generate(@NotNull(message = "Requerido") LocalDate weekStart, Boolean overwrite) {
    }

    public record Duplicate(@NotNull(message = "Requerido") LocalDate fromWeekStart,
                            @NotNull(message = "Requerido") LocalDate toWeekStart) {
    }
}
