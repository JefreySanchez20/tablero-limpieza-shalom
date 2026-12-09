package pe.limpieza.api.assignment;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import pe.limpieza.api.common.TimeUtils;
import pe.limpieza.api.user.User;

public record AssignmentDto(Long id, LocalDate date, int position, AssignmentStatus status, OffsetDateTime doneAt,
                            String note, String photoUrl, boolean photoExpired, ZoneRef zone, WorkerRef worker,
                            List<ChecklistEntry> checklist) {

    public record ZoneRef(Long id, String name, int difficulty) {
    }

    public record WorkerRef(Long id, String fullName, String color) {
    }

    public record ChecklistEntry(Long id, String text, boolean done) {
    }

    public static AssignmentDto from(Assignment a) {
        User w = a.getWorker();
        Set<Long> done = new HashSet<>(a.getChecklistDone());
        return new AssignmentDto(
                a.getId(), a.getDate(), a.getPosition(), a.getStatus(),
                a.getDoneAt() == null ? null : a.getDoneAt().atZoneSameInstant(TimeUtils.LIMA).toOffsetDateTime(),
                a.getNote(), a.getPhotoUrl(), a.isPhotoExpired(),
                new ZoneRef(a.getZone().getId(), a.getZone().getName(), a.getZone().getDifficulty()),
                w == null ? null : new WorkerRef(w.getId(), w.getFullName(), w.getColor()),
                a.getZone().getChecklist().stream()
                        .map(i -> new ChecklistEntry(i.getId(), i.getText(), done.contains(i.getId())))
                        .toList());
    }
}
