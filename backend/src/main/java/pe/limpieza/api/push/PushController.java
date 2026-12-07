package pe.limpieza.api.push;

import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.limpieza.api.auth.AuthUser;

@RestController
public class PushController {

    private final PushService service;

    public PushController(PushService service) {
        this.service = service;
    }

    @GetMapping("/api/push/public-key")
    public Map<String, String> publicKey() {
        return Map.of("publicKey", service.publicKey());
    }

    @PostMapping("/api/me/push-subscription")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void subscribe(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody PushRequests.Subscribe req) {
        service.subscribe(me.id(), req);
    }

    @DeleteMapping("/api/me/push-subscription")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unsubscribe(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody PushRequests.Unsubscribe req) {
        service.unsubscribe(me.id(), req.endpoint());
    }
}
