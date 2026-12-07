package pe.limpieza.api.push;

import java.nio.charset.StandardCharsets;
import java.security.Security;
import nl.martijndwars.webpush.Encoding;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.Urgency;
import org.apache.http.HttpResponse;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import pe.limpieza.api.config.AppProperties;

/** Envío real con VAPID (librería nl.martijndwars:web-push). */
public class WebPushSender implements PushSender {

    private static final int TTL_SECONDS = 12 * 60 * 60;

    private final nl.martijndwars.webpush.PushService client;

    public WebPushSender(AppProperties.Vapid vapid) throws Exception {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
        this.client = new nl.martijndwars.webpush.PushService(vapid.publicKey(), vapid.privateKey(), vapid.subject());
    }

    @Override
    public int send(PushSubscription sub, String payloadJson) throws Exception {
        Notification n = Notification.builder()
                .endpoint(sub.getEndpoint())
                .userPublicKey(sub.getP256dh())
                .userAuth(sub.getAuth())
                .payload(payloadJson.getBytes(StandardCharsets.UTF_8))
                .ttl(TTL_SECONDS)
                .urgency(Urgency.HIGH)
                .build();
        HttpResponse res = client.send(n, Encoding.AES128GCM); // RFC 8291 (el default de la librería es el viejo aesgcm)
        return res.getStatusLine().getStatusCode();
    }
}
