package pe.limpieza.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import pe.limpieza.api.assignment.Assignment;
import pe.limpieza.api.assignment.AssignmentRepository;
import pe.limpieza.api.common.TimeUtils;
import pe.limpieza.api.photo.PhotoCleanupJob;
import pe.limpieza.api.photo.PhotoStorage;

/**
 * Limpieza automática de fotos (> 90 días), fotos huérfanas y borrado de la foto al borrar su tarjeta.
 * "Hoy" = lunes 2026-12-07 08:00 en Lima → se borran las fotos de tarjetas anteriores al 2026-09-08.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret-test-secret-test-secret-0000",
        "app.admin.username=admin",
        "app.admin.password=admin1234",
        "app.photo-retention-days=90",
        "spring.main.lazy-initialization=false"
})
@AutoConfigureMockMvc
@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class PhotoRetentionIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    static final Instant NOW = Instant.parse("2026-12-07T13:00:00Z");

    /** Almacenamiento en memoria: clave → fecha de subida. URL = https://cdn.test/v1/&lt;clave&gt;.jpg */
    static final Map<String, Instant> STORED = new ConcurrentHashMap<>();

    static String url(String key) {
        return "https://cdn.test/v1/" + key + ".jpg";
    }

    @TestConfiguration
    static class Fakes {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, TimeUtils.LIMA);
        }

        @Bean
        @Primary
        PhotoStorage memoryStorage() {
            return new PhotoStorage() {
                @Override
                public String upload(byte[] bytes, String contentType, String folder, String publicId) {
                    STORED.put(folder + "/" + publicId, NOW);
                    return url(folder + "/" + publicId);
                }

                @Override
                public void delete(String u) {
                    String k = keyOf(u);
                    if (k != null) {
                        STORED.remove(k);
                    }
                }

                @Override
                public List<StoredPhoto> list() {
                    return STORED.entrySet().stream().map(e -> new StoredPhoto(e.getKey(), e.getValue())).toList();
                }

                @Override
                public String keyOf(String u) {
                    String prefix = "https://cdn.test/v1/";
                    return u != null && u.startsWith(prefix) ? u.substring(prefix.length(), u.length() - 4) : null;
                }

                @Override
                public void deleteKey(String key) {
                    STORED.remove(key);
                }
            };
        }
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    PhotoCleanupJob job;
    @Autowired
    AssignmentRepository assignments;

    static String adminToken;
    static long oldId;
    static long recentId;
    static long todayId;

    @Test
    @Order(1)
    void setUp() throws Exception {
        adminToken = body(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"admin\",\"password\":\"admin1234\"}"))).get("token").asText();
        long worker = body(mvc.perform(admin(post("/api/admin/workers"))
                .content("{\"username\":\"juan\",\"fullName\":\"Juan Pérez\",\"pin\":\"1234\"}"))).get("id").asLong();
        long zone = body(mvc.perform(admin(post("/api/admin/zones"))
                .content("{\"name\":\"Baños\",\"difficulty\":3,\"daysOfWeek\":[1,2,3,4,5,6,7]}"))).get("id").asLong();

        oldId = withPhoto(create("2026-08-03", zone, worker), "tablero-limpieza/2026-08/viejo", "2026-08-03T15:00:00Z");
        recentId = withPhoto(create("2026-11-30", zone, worker), "tablero-limpieza/2026-11/reciente", "2026-11-30T15:00:00Z");
        todayId = withPhoto(create("2026-12-07", zone, worker), "tablero-limpieza/2026-12/hoy", "2026-12-07T12:00:00Z");

        // Huérfanas: en el almacenamiento pero sin tarjeta.
        STORED.put("tablero-limpieza/2026-12/huerfana-vieja", NOW.minus(Duration.ofDays(2)));
        STORED.put("tablero-limpieza/2026-12/huerfana-subiendo", NOW.minus(Duration.ofHours(1)));
    }

    @Test
    @Order(2)
    void deletesOldPhotosAndOrphansButKeepsTheCards() throws Exception {
        PhotoCleanupJob.Result r = job.run();

        assertThat(r.expired()).isEqualTo(1);
        assertThat(r.orphans()).isEqualTo(1);
        assertThat(STORED.keySet()).containsExactlyInAnyOrder(
                "tablero-limpieza/2026-11/reciente", "tablero-limpieza/2026-12/hoy",
                "tablero-limpieza/2026-12/huerfana-subiendo"); // < 24 h: podría ser una subida en curso

        // La tarjeta vieja sigue (con su estado e historial); solo pierde la foto y lo recuerda.
        mvc.perform(admin(get("/api/admin/board?weekStart=2026-08-03")))
                .andExpect(jsonPath("$.days[0].assignments[0].id").value(oldId))
                .andExpect(jsonPath("$.days[0].assignments[0].photoUrl").doesNotExist())
                .andExpect(jsonPath("$.days[0].assignments[0].photoExpired").value(true));
        mvc.perform(admin(get("/api/admin/board?weekStart=2026-11-30")))
                .andExpect(jsonPath("$.days[0].assignments[0].photoUrl").value(url("tablero-limpieza/2026-11/reciente")))
                .andExpect(jsonPath("$.days[0].assignments[0].photoExpired").value(false));

        // Correr otra vez no hace nada más.
        assertThat(job.run()).isEqualTo(new PhotoCleanupJob.Result(0, 0));
    }

    @Test
    @Order(3)
    void deletingACardDeletesItsPhoto() throws Exception {
        mvc.perform(admin(delete("/api/admin/assignments/" + recentId))).andExpect(status().isNoContent());
        awaitGone("tablero-limpieza/2026-11/reciente");
    }

    @Test
    @Order(4)
    void clearingTheWeekDeletesPendingPhotos() throws Exception {
        mvc.perform(admin(delete("/api/admin/board?weekStart=2026-12-07"))).andExpect(status().isNoContent());
        assertThat(assignments.findById(todayId)).isEmpty();
        awaitGone("tablero-limpieza/2026-12/hoy");
    }

    // ---------- helpers ----------

    private long create(String date, long zone, long worker) throws Exception {
        return body(mvc.perform(admin(post("/api/admin/assignments"))
                .content("{\"date\":\"%s\",\"zoneId\":%d,\"workerId\":%d}".formatted(date, zone, worker))))
                .get("id").asLong();
    }

    private long withPhoto(long id, String key, String uploadedAt) {
        Assignment a = assignments.findById(id).orElseThrow();
        a.setPhotoUrl(url(key));
        assignments.save(a);
        STORED.put(key, Instant.parse(uploadedAt));
        return id;
    }

    private static void awaitGone(String key) throws InterruptedException {
        for (int i = 0; i < 50 && STORED.containsKey(key); i++) {
            Thread.sleep(100);
        }
        assertThat(STORED).doesNotContainKey(key);
    }

    private MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder b) {
        return b.header("Authorization", "Bearer " + adminToken).contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode body(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString());
    }
}
