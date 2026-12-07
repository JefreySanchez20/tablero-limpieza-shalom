package pe.limpieza.api.push;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import pe.limpieza.api.common.ApiException;
import pe.limpieza.api.common.TimeUtils;
import pe.limpieza.api.config.AppProperties;

@Service
public class PushService {

    private static final Logger log = LoggerFactory.getLogger(PushService.class);
    public static final String TODAY_URL = "/hoy";

    private final PushSubscriptionRepository subs;
    private final PushSender sender;
    private final AppProperties props;
    private final ObjectMapper json;
    private final Clock clock;

    public PushService(PushSubscriptionRepository subs, PushSender sender, AppProperties props, ObjectMapper json,
                       Clock clock) {
        this.subs = subs;
        this.sender = sender;
        this.props = props;
        this.json = json;
        this.clock = clock;
    }

    public boolean enabled() {
        return sender.enabled();
    }

    public String publicKey() {
        requireEnabled();
        return props.vapid().publicKey();
    }

    /** Upsert por endpoint: si ese navegador estaba suscrito con otro usuario, pasa a este. */
    @Transactional
    public void subscribe(Long userId, PushRequests.Subscribe req) {
        requireEnabled();
        PushSubscription s = subs.findByEndpoint(req.endpoint()).orElseGet(() -> {
            PushSubscription n = new PushSubscription();
            n.setEndpoint(req.endpoint());
            n.setCreatedAt(TimeUtils.now(clock));
            return n;
        });
        s.setUserId(userId);
        s.setP256dh(req.keys().p256dh());
        s.setAuth(req.keys().auth());
        subs.save(s);
    }

    @Transactional
    public void unsubscribe(Long userId, String endpoint) {
        subs.deleteByUserIdAndEndpoint(userId, endpoint);
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAssignedToday(AssignedTodayEvent e) {
        int ok = sendTo(e.workerId(), "Nueva zona para hoy", "Te asignaron: " + e.zoneName(), TODAY_URL);
        log.info("Push 'Te asignaron: {}' al usuario {}: {} navegador(es).", e.zoneName(), e.workerId(), ok);
    }

    /** Envía a todos los navegadores del usuario. Borra las suscripciones vencidas (404/410). */
    public int sendTo(Long userId, String title, String body, String url) {
        if (!enabled()) {
            return 0;
        }
        String payload;
        try {
            payload = json.writeValueAsString(Map.of("title", title, "body", body, "url", url));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
        List<PushSubscription> list = subs.findByUserId(userId);
        int ok = 0;
        for (PushSubscription s : list) {
            try {
                int status = sender.send(s, payload);
                if (status == 404 || status == 410) {
                    subs.deleteByEndpoint(s.getEndpoint());
                } else if (status >= 200 && status < 300) {
                    ok++;
                } else {
                    log.warn("Push a usuario {} respondió {}", userId, status);
                }
            } catch (Exception ex) {
                log.warn("No se pudo enviar push a usuario {}: {}", userId, ex.getMessage());
            }
        }
        return ok;
    }

    private void requireEnabled() {
        if (!enabled()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PUSH_DISABLED",
                    "Las notificaciones todavía no están activadas en el servidor.");
        }
    }
}
