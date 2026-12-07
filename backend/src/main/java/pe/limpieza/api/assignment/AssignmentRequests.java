package pe.limpieza.api.assignment;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public final class AssignmentRequests {

    private AssignmentRequests() {
    }

    public record Create(@NotNull(message = "Requerido") LocalDate date,
                         @NotNull(message = "Requerido") Long zoneId,
                         Long workerId) {
    }

    /** Campos null = no se tocan. {@code note: ""} borra la nota. {@code clearWorker: true} deja la tarjeta sin asignar. */
    public record AdminPatch(LocalDate date,
                             Long workerId,
                             Boolean clearWorker,
                             @Min(value = 0, message = "Debe ser 0 o más") Integer position,
                             AssignmentStatus status,
                             @Size(max = 300, message = "Máximo 300 caracteres") String note) {
    }

    public record WorkerPatch(AssignmentStatus status,
                              List<Long> checklistDone,
                              @Size(max = 300, message = "Máximo 300 caracteres") String note) {
    }
}
