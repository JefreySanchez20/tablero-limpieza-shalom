package pe.limpieza.api.zone;

import java.util.List;

public record ZoneDto(Long id, String name, String description, int difficulty, List<Integer> daysOfWeek,
                      boolean active, int sortOrder, List<ChecklistItemDto> checklist) {

    public record ChecklistItemDto(Long id, String text, int position) {
    }

    public static ZoneDto from(Zone z) {
        return new ZoneDto(z.getId(), z.getName(), z.getDescription(), z.getDifficulty(),
                List.copyOf(z.getDaysOfWeek()), z.isActive(), z.getSortOrder(),
                z.getChecklist().stream()
                        .map(i -> new ChecklistItemDto(i.getId(), i.getText(), i.getPosition()))
                        .toList());
    }
}
