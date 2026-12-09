package pe.limpieza.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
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

/** Indicadores del Resumen. "Hoy" = miércoles 2026-12-09, 10:00 en Lima. */
@SpringBootTest(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret-test-secret-test-secret-0000",
        "app.admin.username=admin",
        "app.admin.password=admin1234",
        "spring.main.lazy-initialization=false"
})
@AutoConfigureMockMvc
@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class DashboardIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-09T15:00:00Z"), TimeUtils.LIMA);
        }
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    AssignmentRepository assignments;

    static String token;
    static long juan;
    static long maria;

    @Test
    @Order(1)
    void setUp() throws Exception {
        token = body(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"admin\",\"password\":\"admin1234\"}"))).get("token").asText();
        juan = id(post("/api/admin/workers"), "{\"username\":\"juan\",\"fullName\":\"Juan Pérez\",\"pin\":\"1234\"}");
        maria = id(post("/api/admin/workers"), "{\"username\":\"maria\",\"fullName\":\"María Torres\",\"pin\":\"1234\"}");
        long banos = id(post("/api/admin/zones"), "{\"name\":\"Baños\",\"difficulty\":3,\"daysOfWeek\":[1,2,3,4,5,6,7]}");
        long cocina = id(post("/api/admin/zones"), "{\"name\":\"Cocina\",\"difficulty\":2,\"daysOfWeek\":[1,2,3,4,5,6,7]}");

        long done = card("2026-12-07", banos, juan);
        setStatus(done, "DONE"); // doneAt = "ahora" → 10:00 Lima
        Assignment a = assignments.findById(done).orElseThrow();
        a.setPhotoUrl("https://cdn.test/v1/tablero-limpieza/2026-12/x.jpg");
        assignments.save(a);
        setStatus(card("2026-12-07", cocina, juan), "SKIPPED");
        card("2026-12-08", banos, maria);                     // pendiente de un día que ya pasó → cuenta
        card("2026-12-10", cocina, maria);                    // pendiente futuro → no cuenta
        setStatus(card("2026-11-30", banos, juan), "DONE");      // semana anterior (solo tendencia)
        mvc.perform(admin(post("/api/admin/absences"))
                        .content("{\"workerId\":%d,\"date\":\"2026-12-11\",\"reassign\":false}".formatted(maria)))
                .andExpect(status().isOk());
    }

    @Test
    @Order(2)
    void weekIndicators() throws Exception {
        mvc.perform(admin(get("/api/admin/stats/dashboard?from=2026-12-07&to=2026-12-13")))
                .andExpect(status().isOk())
                // Equipo: 1 hecha de 3 que ya tocaban (la del 10 todavía no llega).
                .andExpect(jsonPath("$.totals.assigned").value(4))
                .andExpect(jsonPath("$.totals.done").value(1))
                .andExpect(jsonPath("$.totals.skipped").value(1))
                .andExpect(jsonPath("$.totals.pending").value(2))
                .andExpect(jsonPath("$.totals.pct").value(33))
                .andExpect(jsonPath("$.totals.photoPct").value(100))
                .andExpect(jsonPath("$.totals.avgDoneTime").value("10:00"))
                .andExpect(jsonPath("$.totals.absenceDays").value(1))
                // Tendencia: 8 semanas terminando en la del 7; la anterior al 100 %.
                .andExpect(jsonPath("$.teamTrend.length()").value(8))
                .andExpect(jsonPath("$.teamTrend[7].weekStart").value("2026-12-07"))
                .andExpect(jsonPath("$.teamTrend[7].pct").value(33))
                .andExpect(jsonPath("$.teamTrend[6].pct").value(100))
                .andExpect(jsonPath("$.teamTrend[0].pct").doesNotExist())
                // Trabajadores (orden alfabético).
                .andExpect(jsonPath("$.workers[0].fullName").value("Juan Pérez"))
                .andExpect(jsonPath("$.workers[0].pct").value(50))
                .andExpect(jsonPath("$.workers[0].photoPct").value(100))
                .andExpect(jsonPath("$.workers[0].avgDoneTime").value("10:00"))
                .andExpect(jsonPath("$.workers[0].trend[6].pct").value(100))
                .andExpect(jsonPath("$.workers[1].fullName").value("María Torres"))
                .andExpect(jsonPath("$.workers[1].pct").value(0))
                .andExpect(jsonPath("$.workers[1].photoPct").doesNotExist())
                .andExpect(jsonPath("$.workers[1].avgDoneTime").doesNotExist())
                .andExpect(jsonPath("$.workers[1].absenceDays").value(1))
                // Zonas sin hacer: no se hizo o pendiente de un día pasado.
                .andExpect(jsonPath("$.zones.length()").value(2))
                .andExpect(jsonPath("$.zones[0].name").value("Baños"))
                .andExpect(jsonPath("$.zones[0].missed").value(1))
                .andExpect(jsonPath("$.zones[0].missPct").value(50))
                .andExpect(jsonPath("$.zones[1].name").value("Cocina"));
    }

    @Test
    @Order(3)
    void monthTrendEndsAtTheCurrentWeek() throws Exception {
        mvc.perform(admin(get("/api/admin/stats/dashboard?from=2026-12-01&to=2026-12-31")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamTrend[7].weekStart").value("2026-12-07"))
                .andExpect(jsonPath("$.totals.assigned").value(4)); // 30-nov queda fuera del mes
    }

    @Test
    @Order(4)
    void validatesThePeriod() throws Exception {
        mvc.perform(admin(get("/api/admin/stats/dashboard?from=2026-12-13&to=2026-12-07")))
                .andExpect(status().isBadRequest());
        mvc.perform(admin(get("/api/admin/stats/dashboard?from=2026-01-01&to=2026-12-31")))
                .andExpect(status().isBadRequest());
    }

    // ---------- helpers ----------

    private long card(String date, long zone, long worker) throws Exception {
        return id(post("/api/admin/assignments"), "{\"date\":\"%s\",\"zoneId\":%d,\"workerId\":%d}".formatted(date, zone, worker));
    }

    private void setStatus(long id, String status) throws Exception {
        mvc.perform(admin(patch("/api/admin/assignments/" + id)).content("{\"status\":\"" + status + "\"}"))
                .andExpect(status().isOk());
    }

    private long id(MockHttpServletRequestBuilder b, String content) throws Exception {
        return body(mvc.perform(admin(b).content(content))).get("id").asLong();
    }

    private MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder b) {
        return b.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode body(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString());
    }
}
