package pe.limpieza.api.zone;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Body de POST/PUT de zonas. En el checklist, un ítem con {@code id} existente se conserva
 * (para no perder lo marcado en las asignaciones); los que faltan se eliminan.
 */
public record ZoneRequest(
        @NotBlank(message = "Requerido") @Size(max = 80, message = "Máximo 80 caracteres") String name,
        String description,
        @NotNull(message = "Requerido") @Min(value = 1, message = "De 1 a 3") @Max(value = 3, message = "De 1 a 3")
        Integer difficulty,
        @NotEmpty(message = "Elige al menos un día") List<@NotNull @Min(1) @Max(7) Integer> daysOfWeek,
        Boolean active,
        Integer sortOrder,
        List<@Valid Item> checklist) {

    public record Item(Long id,
                       @NotBlank(message = "Requerido") @Size(max = 150, message = "Máximo 150 caracteres") String text) {
    }
}
