package pe.limpieza.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import pe.limpieza.api.common.TimeUtils;
import pe.limpieza.api.photo.PhotoStorage;
import pe.limpieza.api.push.DailyReminderJob;
import pe.limpieza.api.push.PushSender;
import pe.limpieza.api.push.PushSubscription;
import pe.limpieza.api.push.PushSubscriptionRepository;
import pe.limpieza.api.push.TestKeys;

/**
 * Fase 3: fotos, checklist y Web Push (con un sender y un storage falsos que registran lo que reciben).
 * "Hoy" = lunes 2026-12-07 08:00 en Lima.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret-test-secret-test-secret-0000",
        "app.admin.username=admin",
        "app.admin.password=admin1234",
        "spring.main.lazy-initialization=false"
})
@AutoConfigureMockMvc
@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class Phase3IntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    static final TestKeys.Pair VAPID = TestKeys.generate();

    @DynamicPropertySource
    static void vapid(DynamicPropertyRegistry r) {
        r.add("app.vapid.public-key", VAPID::publicKey);
        r.add("app.vapid.private-key", VAPID::privateKey);
        r.add("app.vapid.subject", () -> "mailto:test@example.com");
    }

    record Sent(String endpoint, String payload) {
    }

    static final List<Sent> SENT = new CopyOnWriteArrayList<>();
    static final AtomicInteger NEXT_STATUS = new AtomicInteger(201);
    static final List<String> UPLOADED = new CopyOnWriteArrayList<>();
    static final List<String> DELETED = new CopyOnWriteArrayList<>();

    @TestConfiguration
    static class Fakes {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-07T13:00:00Z"), TimeUtils.LIMA);
        }

        @Bean
        @Primary
        PushSender fakeSender() {
            return (PushSubscription sub, String payload) -> {
                SENT.add(new Sent(sub.getEndpoint(), payload));
                return NEXT_STATUS.get();
            };
        }

        @Bean
        @Primary
        PhotoStorage fakeStorage() {
            return new PhotoStorage() {
                @Override
                public String upload(byte[] bytes, String contentType, String folder, String publicId) {
                    // Como Cloudinary: cada subida trae su versión, aunque el public_id se repita.
                    String url = "https://cdn.test/v" + UPLOADED.size() + "/" + folder + "/" + publicId + ".jpg";
                    UPLOADED.add(url);
                    return url;
                }

                @Override
                public void delete(String url) {
                    DELETED.add(url);
                }
            };
        }
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    DailyReminderJob reminder;
    @Autowired
    PushSubscriptionRepository subs;

    static String adminToken;
    static String juanToken;
    static String pedroToken;
    static long juan;
    static long pedro;
    static long banos;
    static long cocina;
    static long assignmentId;
    static List<Long> checklistIds;

    @Test
    @Order(1)
    void setUp() throws Exception {
        adminToken = login("admin", "admin1234");
        juan = body(mvc.perform(admin(post("/api/admin/workers"))
                .content("{\"username\":\"juan\",\"fullName\":\"Juan Pérez\",\"pin\":\"1234\"}"))).get("id").asLong();
        pedro = body(mvc.perform(admin(post("/api/admin/workers"))
                .content("{\"username\":\"pedro\",\"fullName\":\"Pedro Ramos\",\"pin\":\"1234\"}"))).get("id").asLong();
        JsonNode z = body(mvc.perform(admin(post("/api/admin/zones")).content(
                "{\"name\":\"Baños\",\"difficulty\":3,\"daysOfWeek\":[1,2,3,4,5,6,7],"
                        + "\"checklist\":[{\"text\":\"Inodoros\"},{\"text\":\"Espejos\"},{\"text\":\"Piso\"}]}")));
        banos = z.get("id").asLong();
        checklistIds = List.of(z.get("checklist").get(0).get("id").asLong(), z.get("checklist").get(1).get("id").asLong(),
                z.get("checklist").get(2).get("id").asLong());
        cocina = body(mvc.perform(admin(post("/api/admin/zones"))
                .content("{\"name\":\"Cocina\",\"difficulty\":2,\"daysOfWeek\":[1,2,3,4,5,6,7]}"))).get("id").asLong();
        juanToken = login("juan", "1234");
        pedroToken = login("pedro", "1234");
    }

    @Test
    @Order(2)
    void publicKeyIsPublicAndWorkerSubscribes() throws Exception {
        mvc.perform(get("/api/push/public-key")).andExpect(status().isOk())
                .andExpect(jsonPath("$.publicKey").value(VAPID.publicKey()));
        mvc.perform(as(juanToken, post("/api/me/push-subscription"))
                        .content("{\"endpoint\":\"https://push.test/juan-phone\",\"keys\":{\"p256dh\":\"k\",\"auth\":\"a\"}}"))
                .andExpect(status().isNoContent());
        // El mismo endpoint otra vez = upsert, no duplica.
        mvc.perform(as(juanToken, post("/api/me/push-subscription"))
                        .content("{\"endpoint\":\"https://push.test/juan-phone\",\"keys\":{\"p256dh\":\"k2\",\"auth\":\"a2\"}}"))
                .andExpect(status().isNoContent());
        assertThat(subs.findByUserId(juan)).hasSize(1).first().satisfies(s -> assertThat(s.getP256dh()).isEqualTo("k2"));
        mvc.perform(as(adminToken, post("/api/me/push-subscription"))
                        .content("{\"endpoint\":\"https://push.test/x\",\"keys\":{\"p256dh\":\"k\",\"auth\":\"a\"}}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(3)
    void assigningTodayNotifiesTheWorker() throws Exception {
        SENT.clear();
        assignmentId = body(mvc.perform(admin(post("/api/admin/assignments"))
                .content("{\"date\":\"2026-12-07\",\"zoneId\":%d,\"workerId\":%d}".formatted(banos, juan)))).get("id").asLong();
        awaitSent(1);
        assertThat(SENT.get(0).endpoint()).isEqualTo("https://push.test/juan-phone");
        JsonNode p = json.readTree(SENT.get(0).payload());
        assertThat(p.get("title").asText()).isEqualTo("Nueva zona para hoy");
        assertThat(p.get("body").asText()).isEqualTo("Te asignaron: Baños");
        assertThat(p.get("url").asText()).isEqualTo("/hoy");

        // Cambiar solo el estado o la nota no notifica.
        mvc.perform(admin(patch("/api/admin/assignments/" + assignmentId)).content("{\"note\":\"Ojo con el espejo\"}"));
        // Una tarjeta de otro día tampoco…
        long tomorrow = body(mvc.perform(admin(post("/api/admin/assignments"))
                .content("{\"date\":\"2026-12-08\",\"zoneId\":%d,\"workerId\":%d}".formatted(cocina, juan)))).get("id").asLong();
        Thread.sleep(400);
        assertThat(SENT).hasSize(1);
        // …hasta que se mueve a hoy.
        mvc.perform(admin(patch("/api/admin/assignments/" + tomorrow)).content("{\"date\":\"2026-12-07\"}"))
                .andExpect(status().isOk());
        awaitSent(2);
        assertThat(SENT.get(1).payload()).contains("Te asignaron: Cocina");
    }

    @Test
    @Order(4)
    void dailyReminderListsTodaysZones() throws Exception {
        SENT.clear();
        assertThat(reminder.run()).isEqualTo(1);
        assertThat(SENT).hasSize(1);
        assertThat(json.readTree(SENT.get(0).payload()).get("body").asText()).isEqualTo("Hoy te toca: Baños, Cocina");
    }

    @Test
    @Order(5)
    void checklistIsSavedPerAssignment() throws Exception {
        mvc.perform(as(juanToken, patch("/api/me/assignments/" + assignmentId))
                        .content("{\"checklistDone\":[%d,%d]}".formatted(checklistIds.get(0), checklistIds.get(2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checklist[0].done").value(true))
                .andExpect(jsonPath("$.checklist[1].done").value(false))
                .andExpect(jsonPath("$.checklist[2].done").value(true));
        mvc.perform(admin(get("/api/admin/board?weekStart=2026-12-07")))
                .andExpect(jsonPath("$.days[0].assignments[0].checklist[2].done").value(true));
    }

    @Test
    @Order(6)
    void photoUploadReplacesThePreviousOne() throws Exception {
        MockMultipartFile jpg = new MockMultipartFile("file", "foto.jpg", "image/jpeg", new byte[] {1, 2, 3});
        String first = body(mvc.perform(multipart("/api/me/assignments/" + assignmentId + "/photo").file(jpg)
                .header("Authorization", "Bearer " + juanToken)).andExpect(status().isOk())).get("photoUrl").asText();
        assertThat(first).contains("/tablero-limpieza/2026-12/assignment-" + assignmentId + "-");

        String second = body(mvc.perform(multipart("/api/me/assignments/" + assignmentId + "/photo").file(jpg)
                .header("Authorization", "Bearer " + juanToken)).andExpect(status().isOk())).get("photoUrl").asText();
        assertThat(second).isNotEqualTo(first);
        assertThat(DELETED).containsExactly(first);

        mvc.perform(admin(get("/api/admin/board?weekStart=2026-12-07")))
                .andExpect(jsonPath("$.days[0].assignments[0].photoUrl").value(second));
    }

    @Test
    @Order(7)
    void photoValidationAndOwnership() throws Exception {
        String url = "/api/me/assignments/" + assignmentId + "/photo";
        mvc.perform(multipart(url).file(new MockMultipartFile("file", "x.gif", "image/gif", new byte[] {1}))
                        .header("Authorization", "Bearer " + juanToken))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.file").exists());
        mvc.perform(multipart(url).file(new MockMultipartFile("file", "big.jpg", "image/jpeg", new byte[5 * 1024 * 1024 + 1]))
                        .header("Authorization", "Bearer " + juanToken))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Revisa los datos ingresados."))
                .andExpect(jsonPath("$.fields.file").value("La foto pesa más de 5 MB"));
        mvc.perform(multipart(url).file(new MockMultipartFile("file", "x.jpg", "image/jpeg", new byte[] {1}))
                        .header("Authorization", "Bearer " + pedroToken))
                .andExpect(status().isForbidden());
        mvc.perform(multipart(url).header("Authorization", "Bearer " + juanToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Order(8)
    void expiredSubscriptionIsRemovedAndUnsubscribeWorks() throws Exception {
        NEXT_STATUS.set(410);
        try {
            SENT.clear();
            reminder.run();
            assertThat(subs.findByUserId(juan)).isEmpty();
        } finally {
            NEXT_STATUS.set(201);
        }
        mvc.perform(as(pedroToken, post("/api/me/push-subscription"))
                .content("{\"endpoint\":\"https://push.test/pedro\",\"keys\":{\"p256dh\":\"k\",\"auth\":\"a\"}}"));
        mvc.perform(as(pedroToken, delete("/api/me/push-subscription")).content("{\"endpoint\":\"https://push.test/pedro\"}"))
                .andExpect(status().isNoContent());
        assertThat(subs.findByUserId(pedro)).isEmpty();
    }

    // ---------- helpers ----------

    private static void awaitSent(int n) throws InterruptedException {
        for (int i = 0; i < 50 && SENT.size() < n; i++) {
            Thread.sleep(100);
        }
        assertThat(SENT).hasSize(n);
    }

    private String login(String user, String pass) throws Exception {
        return body(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(user, pass)))).get("token").asText();
    }

    private MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder b) {
        return as(adminToken, b);
    }

    private MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder b) {
        return b.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode body(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString());
    }
}
