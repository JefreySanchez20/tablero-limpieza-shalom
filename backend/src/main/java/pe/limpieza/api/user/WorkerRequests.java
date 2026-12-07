package pe.limpieza.api.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class WorkerRequests {

    private WorkerRequests() {
    }

    public record Create(
            @NotBlank(message = "Requerido")
            @Pattern(regexp = "^[A-Za-z0-9._]{3,30}$", message = "De 3 a 30 letras, números, punto o guion bajo")
            String username,
            @NotBlank(message = "Requerido") @Size(max = 100, message = "Máximo 100 caracteres") String fullName,
            @Size(max = 20, message = "Máximo 20 caracteres") String phone,
            @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Color inválido") String color,
            @NotBlank(message = "Requerido") @Pattern(regexp = "^\\d{4,6}$", message = "El PIN debe tener de 4 a 6 números")
            String pin) {
    }

    public record Update(
            @NotBlank(message = "Requerido") @Size(max = 100, message = "Máximo 100 caracteres") String fullName,
            @Size(max = 20, message = "Máximo 20 caracteres") String phone,
            @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Color inválido") String color,
            @NotNull(message = "Requerido") Boolean active) {
    }

    public record ResetPin(
            @NotBlank(message = "Requerido") @Pattern(regexp = "^\\d{4,6}$", message = "El PIN debe tener de 4 a 6 números")
            String pin) {
    }
}
