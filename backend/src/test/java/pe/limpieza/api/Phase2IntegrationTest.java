package pe.limpieza.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import pe.limpieza.api.common.TimeUtils;

/**
 * Fase 2 contra Postgres real: generar, ausencias con reasignación, duplicar, limpiar, WhatsApp, stats y
 * "Mi semana". "Hoy" = martes 2026-12-08 08:00 en Lima; semana del lunes 2026-12-07.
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
class Phase2IntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-08T13:00:00Z"), TimeUtils.LIMA);
        }
    }

    static final String WEEK = "2026-12-07";

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;

    static String adminToken;
    static Map<String, Long> workers = new HashMap<>();
    static Map<String, Long> zones = new HashMap<>();

    @Test
    @Order(1)
    void setUp() throws Exception {
        adminToken = body(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"admin\",\"password\":\"admin1234\"}"))).get("token").asText();
        for (String[] w : new String[][] {{"ana", "Ana Díaz"}, {"beto", "Beto Ruiz"}, {"carla", "Carla Soto"}}) {
            workers.put(w[0], body(mvc.perform(admin(post("/api/admin/workers"))
                    .content("{\"username\":\"%s\",\"fullName\":\"%s\",\"pin\":\"1234\"}".formatted(w[0], w[1]))))
                    .get("id").asLong());
        }
        // Baños y Cocina todos los días; Patio solo lunes, miércoles y viernes.
        zones.put("Baños", zone("Baños", 3, "[1,2,3,4,5,6,7]", 0));
        zones.put("Cocina", zone("Cocina", 2, "[1,2,3,4,5,6,7]", 1));
        zones.put("Patio", zone("Patio", 1, "[1,3,5]", 2));
    }

    @Test
    @Order(2)
    void generateFillsTheWeekFairly() throws Exception {
        JsonNode board = body(mvc.perform(admin(post("/api/admin/board/generate"))
                .content("{\"weekStart\":\"%s\",\"overwrite\":false}".formatted(WEEK))).andExpect(status().isOk()));
        List<JsonNode> all = all(board);
        assertThat(all).hasSize(7 + 7 + 3);
        assertThat(all).allSatisfy(a -> assertThat(a.get("worker").isNull()).isFalse());
        assertThat(board.get("days").get(1).get("assignments")).hasSize(2); // martes: sin Patio

        Map<String, Integer> points = new HashMap<>();
        all.forEach(a -> points.merge(a.get("worker").get("fullName").asText(), a.get("zone").get("difficulty").asInt(),
                Integer::sum));
        assertThat(points).hasSize(3);
        int max = points.values().stream().max(Integer::compare).orElseThrow();
        int min = points.values().stream().min(Integer::compare).orElseThrow();
        assertThat(max - min).isLessThanOrEqualTo(3);

        // Sin overwrite no cambia nada.
        JsonNode again = body(mvc.perform(admin(post("/api/admin/board/generate"))
                .content("{\"weekStart\":\"%s\"}".formatted(WEEK))));
        assertThat(ids(all(again))).isEqualTo(ids(all));

        mvc.perform(admin(post("/api/admin/board/generate")).content("{\"weekStart\":\"2026-12-08\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Order(3)
    void overwriteKeepsDoneAndSkipped() throws Exception {
        JsonNode board = board(WEEK);
        long doneId = board.get("days").get(0).get("assignments").get(0).get("id").asLong();
        long skippedId = board.get("days").get(0).get("assignments").get(1).get("id").asLong();
        mvc.perform(admin(patch("/api/admin/assignments/" + doneId)).content("{\"status\":\"DONE\"}"));
        mvc.perform(admin(patch("/api/admin/assignments/" + skippedId)).content("{\"status\":\"SKIPPED\"}"));

        JsonNode regenerated = body(mvc.perform(admin(post("/api/admin/board/generate"))
                .content("{\"weekStart\":\"%s\",\"overwrite\":true}".formatted(WEEK))).andExpect(status().isOk()));
        List<JsonNode> all = all(regenerated);
        assertThat(all).hasSize(17);
        assertThat(ids(all)).contains(doneId, skippedId);
        assertThat(all.stream().filter(a -> a.get("id").asLong() == doneId).findFirst().orElseThrow()
                .get("status").asText()).isEqualTo("DONE");
    }

    @Test
    @Order(4)
    void absenceWithReassignMovesPendingWorkToOthers() throws Exception {
        String date = "2026-12-09"; // miércoles: Baños, Cocina, Patio
        long ana = workers.get("ana");
        mvc.perform(admin(post("/api/admin/absences"))
                        .content("{\"workerId\":%d,\"date\":\"%s\",\"reason\":\"Descanso\",\"reassign\":true}".formatted(ana, date)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workerName").value("Ana Díaz"))
                .andExpect(jsonPath("$.reason").value("Descanso"));

        JsonNode wed = board(WEEK).get("days").get(2);
        assertThat(wed.get("assignments")).hasSize(3).allSatisfy(a -> {
            assertThat(a.get("worker").isNull()).isFalse();
            assertThat(a.get("worker").get("id").asLong()).isNotEqualTo(ana);
        });
        assertThat(board(WEEK).get("absences")).hasSize(1);

        mvc.perform(admin(post("/api/admin/absences"))
                        .content("{\"workerId\":%d,\"date\":\"%s\",\"reassign\":true}".formatted(ana, date)))
                .andExpect(status().isConflict());
    }

    @Test
    @Order(5)
    void absenceWithoutReassignLeavesCardsUnassigned() throws Exception {
        String date = "2026-12-10"; // jueves
        long beto = workers.get("beto");
        int before = (int) all(board(WEEK)).stream()
                .filter(a -> a.get("date").asText().equals(date) && !a.get("worker").isNull()
                        && a.get("worker").get("id").asLong() == beto)
                .count();
        mvc.perform(admin(post("/api/admin/absences"))
                .content("{\"workerId\":%d,\"date\":\"%s\",\"reassign\":false}".formatted(beto, date)))
                .andExpect(status().isOk());
        long unassigned = all(board(WEEK)).stream()
                .filter(a -> a.get("date").asText().equals(date) && a.get("worker").isNull()).count();
        assertThat(unassigned).isEqualTo(before);

        mvc.perform(admin(get("/api/admin/absences?from=2026-12-07&to=2026-12-13")))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].date").value("2026-12-09"));
    }

    @Test
    @Order(6)
    void whatsappText() throws Exception {
        String text = body(mvc.perform(admin(get("/api/admin/share/whatsapp?date=2026-12-10")))).get("text").asText();
        assertThat(text).startsWith("🧹 *Limpieza — Jueves 10/12*\n\n• *");
        assertThat(text).contains("🚫 Ausente: Beto");
        assertThat(text).doesNotContain("*Beto:*");
        if (all(board(WEEK)).stream().anyMatch(a -> a.get("date").asText().equals("2026-12-10") && a.get("worker").isNull())) {
            assertThat(text).contains("⚠️ Sin asignar: ");
        }

        String empty = body(mvc.perform(admin(get("/api/admin/share/whatsapp?date=2027-01-04")))).get("text").asText();
        assertThat(empty).isEqualTo("🧹 *Limpieza — Lunes 04/01*\n\nNo hay zonas para este día.");
    }

    @Test
    @Order(7)
    void statsIgnoreFuturePendingInThePercentage() throws Exception {
        JsonNode rows = body(mvc.perform(admin(get("/api/admin/stats?weekStart=" + WEEK))).andExpect(status().isOk()));
        assertThat(rows).hasSize(3);
        for (JsonNode r : rows) {
            assertThat(r.get("assigned").asInt())
                    .isEqualTo(r.get("done").asInt() + r.get("skipped").asInt() + r.get("pending").asInt());
        }
        // El lunes hubo 1 DONE y 1 SKIPPED; el resto está pendiente y casi todo es futuro.
        int totalDone = 0;
        for (JsonNode r : rows) {
            totalDone += r.get("done").asInt();
        }
        assertThat(totalDone).isEqualTo(1);
        JsonNode doer = null;
        for (JsonNode r : rows) {
            if (r.get("done").asInt() == 1) {
                doer = r;
            }
        }
        assertThat(doer).isNotNull();
        assertThat(doer.get("pct").asInt()).isGreaterThan(0);
    }

    @Test
    @Order(8)
    void workerSeesOnlyTheirWeek() throws Exception {
        String token = body(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"beto\",\"password\":\"1234\"}"))).get("token").asText();
        JsonNode week = body(mvc.perform(get("/api/me/week").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()));
        assertThat(week.get("weekStart").asText()).isEqualTo(WEEK);
        assertThat(week.get("days")).hasSize(7);
        assertThat(all(week)).isNotEmpty().allSatisfy(a ->
                assertThat(a.get("worker").get("id").asLong()).isEqualTo(workers.get("beto")));
        assertThat(week.get("absences")).hasSize(1); // solo la suya, no la de Ana
        mvc.perform(get("/api/me/week?weekStart=2026-12-08").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Order(9)
    void duplicateCopiesAsPendingAndRespectsAbsencesAndInactiveZones() throws Exception {
        long carla = workers.get("carla");
        // Carla falta el lunes siguiente; Patio se desactiva.
        mvc.perform(admin(post("/api/admin/absences"))
                .content("{\"workerId\":%d,\"date\":\"2026-12-14\",\"reassign\":false}".formatted(carla)));
        long patio = zones.get("Patio");
        mvc.perform(admin(delete("/api/admin/zones/" + patio))).andExpect(status().isNoContent()); // soft

        JsonNode copy = body(mvc.perform(admin(post("/api/admin/board/duplicate"))
                .content("{\"fromWeekStart\":\"%s\",\"toWeekStart\":\"2026-12-14\"}".formatted(WEEK)))
                .andExpect(status().isOk()));
        List<JsonNode> all = all(copy);
        assertThat(all).hasSize(14); // 17 - 3 de Patio
        assertThat(all).allSatisfy(a -> {
            assertThat(a.get("status").asText()).isEqualTo("PENDING");
            assertThat(a.get("zone").get("id").asLong()).isNotEqualTo(patio);
        });
        assertThat(copy.get("days").get(0).get("assignments")).allSatisfy(a ->
                assertThat(a.get("worker").isNull() || a.get("worker").get("id").asLong() != carla).isTrue());

        // Repetir no duplica.
        JsonNode again = body(mvc.perform(admin(post("/api/admin/board/duplicate"))
                .content("{\"fromWeekStart\":\"%s\",\"toWeekStart\":\"2026-12-14\"}".formatted(WEEK))));
        assertThat(all(again)).hasSize(14);
    }

    @Test
    @Order(10)
    void clearDeletesOnlyPending() throws Exception {
        mvc.perform(admin(delete("/api/admin/board?weekStart=" + WEEK))).andExpect(status().isNoContent());
        List<JsonNode> left = all(board(WEEK));
        assertThat(left).hasSize(2).allSatisfy(a -> assertThat(a.get("status").asText()).isNotEqualTo("PENDING"));
    }

    // ---------- helpers ----------

    private long zone(String name, int difficulty, String days, int sortOrder) throws Exception {
        return body(mvc.perform(admin(post("/api/admin/zones")).content(
                "{\"name\":\"%s\",\"difficulty\":%d,\"daysOfWeek\":%s,\"sortOrder\":%d}"
                        .formatted(name, difficulty, days, sortOrder)))).get("id").asLong();
    }

    private JsonNode board(String ws) throws Exception {
        return body(mvc.perform(admin(get("/api/admin/board?weekStart=" + ws))).andExpect(status().isOk()));
    }

    private static List<JsonNode> all(JsonNode board) {
        List<JsonNode> list = new ArrayList<>();
        board.get("days").forEach(d -> d.get("assignments").forEach(list::add));
        return list;
    }

    private static List<Long> ids(List<JsonNode> list) {
        return list.stream().map(a -> a.get("id").asLong()).sorted().toList();
    }

    private MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder b) {
        return b.header("Authorization", "Bearer " + adminToken).contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode body(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString());
    }
}
