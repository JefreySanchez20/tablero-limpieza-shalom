package pe.limpieza.api.push;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class PushRequests {

    private PushRequests() {
    }

    public record Subscribe(@NotBlank @Size(max = 600) String endpoint, @NotNull @Valid Keys keys) {
    }

    public record Keys(@NotBlank @Size(max = 200) String p256dh, @NotBlank @Size(max = 100) String auth) {
    }

    public record Unsubscribe(@NotBlank String endpoint) {
    }
}
