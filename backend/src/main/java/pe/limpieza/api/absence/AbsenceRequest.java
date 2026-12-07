package pe.limpieza.api.absence;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record AbsenceRequest(@NotNull(message = "Requerido") Long workerId,
                             @NotNull(message = "Requerido") LocalDate date,
                             @Size(max = 150, message = "Máximo 150 caracteres") String reason,
                             Boolean reassign) {
}
