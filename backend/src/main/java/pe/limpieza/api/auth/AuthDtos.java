package pe.limpieza.api.auth;

import jakarta.validation.constraints.NotBlank;
import java.time.OffsetDateTime;
import pe.limpieza.api.user.UserDto;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(@NotBlank(message = "Requerido") String username,
                               @NotBlank(message = "Requerido") String password) {
    }

    public record LoginResponse(String token, OffsetDateTime expiresAt, UserDto user) {
    }

    public record ChangePasswordRequest(@NotBlank(message = "Requerido") String currentPassword,
                                        @NotBlank(message = "Requerido") String newPassword) {
    }
}
