package pe.limpieza.api.push;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import pe.limpieza.api.config.AppProperties;

/** Cifra y envía un push real (VAPID + aes128gcm) a un servidor HTTP local que hace de servicio de push. */
class WebPushSenderTest {

    record Received(String method, String encoding, String authorization, String ttl, int bodyLength) {
    }

    @Test
    void sendsEncryptedVapidRequest() throws Exception {
        AtomicReference<Received> got = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/push/abc", ex -> {
            byte[] body = ex.getRequestBody().readAllBytes();
            got.set(new Received(ex.getRequestMethod(), ex.getRequestHeaders().getFirst("Content-Encoding"),
                    ex.getRequestHeaders().getFirst("Authorization"), ex.getRequestHeaders().getFirst("TTL"),
                    body.length));
            ex.sendResponseHeaders(201, -1);
            ex.close();
        });
        server.start();
        try {
            TestKeys.Pair vapid = TestKeys.generate();
            TestKeys.Pair browser = TestKeys.generate();
            WebPushSender sender = new WebPushSender(
                    new AppProperties.Vapid(vapid.publicKey(), vapid.privateKey(), "mailto:test@example.com"));

            PushSubscription sub = new PushSubscription();
            sub.setEndpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/push/abc");
            sub.setP256dh(browser.publicKey());
            sub.setAuth(TestKeys.randomAuth());

            String payload = "{\"title\":\"Hola\",\"body\":\"Te asignaron: Baños\",\"url\":\"/hoy\"}";
            int status = sender.send(sub, payload);

            assertThat(status).isEqualTo(201);
            Received r = got.get();
            assertThat(r.method()).isEqualTo("POST");
            assertThat(r.encoding()).isEqualTo("aes128gcm");
            assertThat(r.authorization()).startsWith("vapid t=").contains("k=" + vapid.publicKey());
            assertThat(r.ttl()).isNotBlank();
            assertThat(r.bodyLength()).isGreaterThan(payload.getBytes("UTF-8").length); // va cifrado
        } finally {
            server.stop(0);
        }
    }
}
