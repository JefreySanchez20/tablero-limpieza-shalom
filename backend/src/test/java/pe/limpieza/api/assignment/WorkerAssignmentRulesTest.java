package pe.limpieza.api.assignment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import pe.limpieza.api.common.ApiException;
import pe.limpieza.api.common.TimeUtils;
import pe.limpieza.api.user.Role;
import pe.limpieza.api.user.User;
import pe.limpieza.api.user.WorkerService;
import pe.limpieza.api.zone.ChecklistItem;
import pe.limpieza.api.zone.Zone;
import pe.limpieza.api.zone.ZoneService;

/** Reglas del trabajador: solo sus asignaciones y solo las de hoy (Lima). */
class WorkerAssignmentRulesTest {

    // 2026-12-08 03:00 UTC = 2026-12-07 22:00 en Lima → "hoy" es el 7.
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-08T03:00:00Z"), TimeUtils.LIMA);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 7);

    private AssignmentRepository repo;
    private AssignmentService service;
    private Assignment assignment;
    private pe.limpieza.api.photo.PhotoStorage photos;

    @BeforeEach
    void setUp() throws Exception {
        repo = mock(AssignmentRepository.class);
        photos = mock(pe.limpieza.api.photo.PhotoStorage.class);
        org.mockito.Mockito.when(photos.enabled()).thenReturn(true);
        service = new AssignmentService(repo, mock(ZoneService.class), mock(WorkerService.class), clock,
                mock(ApplicationEventPublisher.class), photos);

        User worker = new User();
        worker.setId(1L);
        worker.setRole(Role.WORKER);
        worker.setFullName("Juan");

        Zone zone = new Zone();
        zone.setId(3L);
        zone.setName("Baños");
        zone.setDifficulty(3);
        ChecklistItem item = new ChecklistItem();
        setId(item, 10L);
        item.setText("Inodoros");
        item.setZone(zone);
        zone.getChecklist().add(item);

        assignment = new Assignment();
        setId(assignment, 55L);
        assignment.setDate(TODAY);
        assignment.setZone(zone);
        assignment.setWorker(worker);
        when(repo.findById(55L)).thenReturn(Optional.of(assignment));
    }

    @Test
    void doneRequiresPhoto() {
        assertCode(() -> service.workerPatch(1L, 55L,
                new AssignmentRequests.WorkerPatch(AssignmentStatus.DONE, null, null)), "VALIDATION_ERROR");
    }

    @Test
    void doneWithoutPhotoAllowedWhenPhotosDisabled() {
        org.mockito.Mockito.when(photos.enabled()).thenReturn(false);
        var dto = service.workerPatch(1L, 55L, new AssignmentRequests.WorkerPatch(AssignmentStatus.DONE, null, null));
        assertThat(dto.status()).isEqualTo(AssignmentStatus.DONE);
    }

    @Test
    void ownerCanMarkTodayAsDone() {
        assignment.setPhotoUrl("https://cdn.test/foto.jpg");
        var dto = service.workerPatch(1L, 55L, new AssignmentRequests.WorkerPatch(AssignmentStatus.DONE, null, null));
        assertThat(dto.status()).isEqualTo(AssignmentStatus.DONE);
        assertThat(dto.doneAt()).isEqualTo(TimeUtils.now(clock));

        dto = service.workerPatch(1L, 55L, new AssignmentRequests.WorkerPatch(AssignmentStatus.PENDING, null, null));
        assertThat(dto.doneAt()).isNull();
    }

    @Test
    void otherWorkerIsForbidden() {
        assertCode(() -> service.workerPatch(2L, 55L,
                new AssignmentRequests.WorkerPatch(AssignmentStatus.DONE, null, null)), "FORBIDDEN");
    }

    @Test
    void unassignedTaskIsForbidden() {
        assignment.setWorker(null);
        assertCode(() -> service.workerPatch(1L, 55L,
                new AssignmentRequests.WorkerPatch(AssignmentStatus.DONE, null, null)), "FORBIDDEN");
    }

    @Test
    void otherDayIsForbidden() {
        assignment.setDate(TODAY.plusDays(1));
        assertCode(() -> service.workerPatch(1L, 55L,
                new AssignmentRequests.WorkerPatch(AssignmentStatus.DONE, null, null)), "FORBIDDEN");
        assignment.setDate(TODAY.minusDays(1));
        assertCode(() -> service.workerPatch(1L, 55L,
                new AssignmentRequests.WorkerPatch(AssignmentStatus.DONE, null, null)), "FORBIDDEN");
    }

    @Test
    void workerCannotSkip() {
        assertCode(() -> service.workerPatch(1L, 55L,
                new AssignmentRequests.WorkerPatch(AssignmentStatus.SKIPPED, null, null)), "VALIDATION_ERROR");
    }

    @Test
    void checklistOnlyAcceptsItemsOfTheZone() {
        assertCode(() -> service.workerPatch(1L, 55L,
                new AssignmentRequests.WorkerPatch(null, List.of(10L, 99L), null)), "VALIDATION_ERROR");
        var dto = service.workerPatch(1L, 55L, new AssignmentRequests.WorkerPatch(null, List.of(10L), null));
        assertThat(dto.checklist()).singleElement().satisfies(c -> assertThat(c.done()).isTrue());
    }

    private static void assertCode(Runnable r, String code) {
        assertThatThrownBy(r::run).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getCode()).isEqualTo(code));
    }

    private static void setId(Object entity, Long id) throws Exception {
        Field f = entity.getClass().getDeclaredField("id");
        f.setAccessible(true);
        f.set(entity, id);
    }
}
