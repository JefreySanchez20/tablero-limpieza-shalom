package pe.limpieza.api.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.Test;
import pe.limpieza.api.common.ApiException;
import pe.limpieza.api.config.AppProperties;

class PushServiceTest {

    private final PushSubscriptionRepository repo = mock(PushSubscriptionRepository.class);
    private final AppProperties props = new AppProperties(null, null, null,
            new AppProperties.Vapid("pub", "priv", "mailto:x@y.z"), null);

    private PushSubscription sub(String endpoint) {
        PushSubscription s = new PushSubscription();
        s.setEndpoint(endpoint);
        s.setUserId(1L);
        return s;
    }

    @Test
    void deletesExpiredSubscriptions() throws Exception {
        PushSender sender = mock(PushSender.class);
        when(sender.enabled()).thenReturn(true);
        PushSubscription gone = sub("https://push/gone");
        PushSubscription ok = sub("https://push/ok");
        when(repo.findByUserId(1L)).thenReturn(List.of(gone, ok));
        PushService service = new PushService(repo, sender, props, new ObjectMapper(), Clock.systemUTC());
        when(sender.send(org.mockito.ArgumentMatchers.eq(gone), org.mockito.ArgumentMatchers.anyString())).thenReturn(410);
        when(sender.send(org.mockito.ArgumentMatchers.eq(ok), org.mockito.ArgumentMatchers.anyString())).thenReturn(201);

        assertThat(service.sendTo(1L, "t", "b", "/hoy")).isEqualTo(1);
        verify(repo).deleteByEndpoint("https://push/gone");
        verify(repo, never()).deleteByEndpoint("https://push/ok");
    }

    @Test
    void disabledWithoutVapidKeys() {
        PushService service = new PushService(repo, PushSender.DISABLED, props, new ObjectMapper(), Clock.systemUTC());
        assertThatThrownBy(service::publicKey).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getCode()).isEqualTo("PUSH_DISABLED"));
        assertThat(service.sendTo(1L, "t", "b", "/hoy")).isZero();
    }
}
