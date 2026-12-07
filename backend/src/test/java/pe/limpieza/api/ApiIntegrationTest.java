package pe.limpieza.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import pe.limpieza.api.common.TimeUtils;

/**
 * Flujo completo de la Fase 1 contra Postgres real: seguridad por rol, CRUD y reglas del trabajador.
 * "Hoy" está fijado en el lunes 2026-12-07 (Lima).
 */
@SpringBootTest(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret-test-secret-test-secret-0000",
        "app.admin.username=admin",
        "app.admin.password=admin1234",
        "app.web-origin=http://localhost:5173",
        "spring.main.lazy-initialization=false"
})
@AutoConfigureMockMvc
@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-07T13:00:00Z"), TimeUtils.LIMA);
        }
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;

    static String adminToken;
    static String workerToken;
    static long workerId;
    static long zoneId;
    static long assignmentId;
    static long checklistItemId;

    @Test
    @Order(1)
    void healthIsPublicAndProtectedRoutesNeedToken() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ok"));
        mvc.perform(get("/api/admin/zones")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer basura"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(2)
    void adminSeededAndCanLogin() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"mal\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("INVALID_CREDENTIALS"));

        JsonNode res = body(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"Admin\",\"password\":\"admin1234\"}")).andExpect(status().isOk()));
        adminToken = res.get("token").asText();
        assertThat(res.get("user").get("role").asText()).isEqualTo("ADMIN");
        assertThat(res.get("expiresAt").asText()).isEqualTo("2026-12-07T16:00:00-05:00");
    }

    @Test
    @Order(3)
    void adminCreatesWorkerAndZone() throws Exception {
        JsonNode w = body(mvc.perform(admin(post("/api/admin/workers"))
                .content("{\"username\":\"Juan\",\"fullName\":\"Juan Pérez\",\"pin\":\"1234\",\"color\":\"#10b981\"}"))
                .andExpect(status().isOk()));
        workerId = w.get("id").asLong();
        assertThat(w.get("username").asText()).isEqualTo("juan");
        assertThat(w.get("color").asText()).isEqualTo("#10B981");

        mvc.perform(admin(post("/api/admin/workers")).content("{\"username\":\"juan\",\"fullName\":\"Otro\",\"pin\":\"12\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.pin").exists());

        JsonNode z = body(mvc.perform(admin(post("/api/admin/zones")).content("""
                {"name":"Baños","description":"Primer piso","difficulty":3,"daysOfWeek":[5,1,3],
                 "checklist":[{"text":"Inodoros"},{"text":"Espejos"}]}
                """)).andExpect(status().isOk()));
        zoneId = z.get("id").asLong();
        assertThat(z.get("daysOfWeek").toString()).isEqualTo("[1,3,5]");
        assertThat(z.get("checklist")).hasSize(2);
        checklistItemId = z.get("checklist").get(0).get("id").asLong();

        // PUT conserva el id del ítem existente y elimina el que falta.
        JsonNode z2 = body(mvc.perform(admin(put("/api/admin/zones/" + zoneId)).content("""
                {"name":"Baños","difficulty":3,"daysOfWeek":[1,3,5],"active":true,"sortOrder":0,
                 "checklist":[{"id":%d,"text":"Inodoros y lavaderos"},{"text":"Piso"}]}
                """.formatted(checklistItemId))).andExpect(status().isOk()));
        assertThat(z2.get("checklist").get(0).get("id").asLong()).isEqualTo(checklistItemId);
        assertThat(z2.get("checklist")).hasSize(2);

        mvc.perform(admin(post("/api/admin/zones")).content("{\"name\":\"X\",\"difficulty\":5,\"daysOfWeek\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.difficulty").exists())
                .andExpect(jsonPath("$.fields.daysOfWeek").exists());
    }

    @Test
    @Order(4)
    void adminAssignsAndBoardHasSevenDays() throws Exception {
        JsonNode a = body(mvc.perform(admin(post("/api/admin/assignments"))
                .content("{\"date\":\"2026-12-07\",\"zoneId\":%d,\"workerId\":%d}".formatted(zoneId, workerId)))
                .andExpect(status().isOk()));
        assignmentId = a.get("id").asLong();
        assertThat(a.get("worker").get("fullName").asText()).isEqualTo("Juan Pérez");

        mvc.perform(admin(post("/api/admin/assignments"))
                        .content("{\"date\":\"2026-12-07\",\"zoneId\":%d}".formatted(zoneId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("CONFLICT"));

        mvc.perform(admin(get("/api/admin/board?weekStart=2026-12-08"))).andExpect(status().isBadRequest());
        mvc.perform(admin(get("/api/admin/board?weekStart=2026-12-07")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days.length()").value(7))
                .andExpect(jsonPath("$.days[0].assignments[0].zone.name").value("Baños"))
                .andExpect(jsonPath("$.days[6].date").value("2026-12-13"))
                .andExpect(jsonPath("$.absences.length()").value(0));
    }

    @Test
    @Order(5)
    void workerLogsInWithPinAndMarksDone() throws Exception {
        JsonNode res = body(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"juan\",\"password\":\"1234\"}")).andExpect(status().isOk()));
        workerToken = res.get("token").asText();

        mvc.perform(worker(get("/api/admin/zones"))).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
        mvc.perform(admin(get("/api/me/today"))).andExpect(status().isForbidden());

        mvc.perform(worker(get("/api/me/today")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].checklist.length()").value(2));

        mvc.perform(worker(patch("/api/me/assignments/" + assignmentId))
                        .content("{\"status\":\"DONE\",\"checklistDone\":[%d],\"note\":\"Faltó papel\"}"
                                .formatted(checklistItemId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.doneAt").value("2026-12-07T08:00:00-05:00"))
                .andExpect(jsonPath("$.note").value("Faltó papel"))
                .andExpect(jsonPath("$.checklist[0].done").value(true));
    }

    @Test
    @Order(6)
    void workerCannotTouchOtherDays() throws Exception {
        JsonNode a = body(mvc.perform(admin(post("/api/admin/assignments"))
                .content("{\"date\":\"2026-12-09\",\"zoneId\":%d,\"workerId\":%d}".formatted(zoneId, workerId)))
                .andExpect(status().isOk()));
        mvc.perform(worker(patch("/api/me/assignments/" + a.get("id").asLong())).content("{\"status\":\"DONE\"}"))
                .andExpect(status().isForbidden());

        // Regresión: la misma zona en varios días no debe duplicar su checklist en el tablero.
        mvc.perform(admin(get("/api/admin/board?weekStart=2026-12-07")))
                .andExpect(jsonPath("$.days[0].assignments[0].checklist.length()").value(2))
                .andExpect(jsonPath("$.days[2].assignments[0].checklist.length()").value(2));
    }

    @Test
    @Order(7)
    void adminMovesCardAndClearsWorker() throws Exception {
        // Mover al miércoles choca: ahí ya está Baños.
        mvc.perform(admin(patch("/api/admin/assignments/" + assignmentId)).content("{\"date\":\"2026-12-09\"}"))
                .andExpect(status().isConflict());
        mvc.perform(admin(patch("/api/admin/assignments/" + assignmentId))
                        .content("{\"date\":\"2026-12-10\",\"clearWorker\":true,\"status\":\"SKIPPED\",\"note\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2026-12-10"))
                .andExpect(jsonPath("$.worker").doesNotExist())
                .andExpect(jsonPath("$.status").value("SKIPPED"))
                .andExpect(jsonPath("$.doneAt").doesNotExist())
                .andExpect(jsonPath("$.note").doesNotExist());
    }

    @Test
    @Order(8)
    void deactivatedWorkerTokenIsRejected() throws Exception {
        mvc.perform(admin(delete("/api/admin/workers/" + workerId))).andExpect(status().isNoContent());
        mvc.perform(worker(get("/api/me/today"))).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCOUNT_DISABLED"));
        mvc.perform(admin(get("/api/admin/workers"))).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(admin(get("/api/admin/workers?includeInactive=true"))).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @Order(9)
    void zoneWithHistoryIsSoftDeleted() throws Exception {
        mvc.perform(admin(delete("/api/admin/zones/" + zoneId))).andExpect(status().isNoContent());
        mvc.perform(admin(get("/api/admin/zones"))).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(admin(get("/api/admin/zones?includeInactive=true")))
                .andExpect(jsonPath("$[0].active").value(false));
    }

    private MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder b) {
        return b.header("Authorization", "Bearer " + adminToken).contentType(MediaType.APPLICATION_JSON);
    }

    private MockHttpServletRequestBuilder worker(MockHttpServletRequestBuilder b) {
        return b.header("Authorization", "Bearer " + workerToken).contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode body(org.springframework.test.web.servlet.ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString());
    }
}
