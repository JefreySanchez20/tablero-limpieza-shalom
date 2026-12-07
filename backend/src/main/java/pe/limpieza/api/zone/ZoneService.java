package pe.limpieza.api.zone;

import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.limpieza.api.assignment.AssignmentRepository;
import pe.limpieza.api.common.ApiException;
import pe.limpieza.api.common.TimeUtils;

@Service
public class ZoneService {

    private final ZoneRepository zones;
    private final AssignmentRepository assignments;
    private final Clock clock;

    public ZoneService(ZoneRepository zones, AssignmentRepository assignments, Clock clock) {
        this.zones = zones;
        this.assignments = assignments;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ZoneDto> list(boolean includeInactive) {
        List<Zone> list = includeInactive
                ? zones.findAllByOrderBySortOrderAscNameAsc()
                : zones.findByActiveTrueOrderBySortOrderAscNameAsc();
        return list.stream().map(ZoneDto::from).toList();
    }

    @Transactional
    public ZoneDto create(ZoneRequest req) {
        Zone z = new Zone();
        z.setCreatedAt(TimeUtils.now(clock));
        apply(z, req);
        Zone saved = zones.saveAndFlush(z);
        return ZoneDto.from(saved);
    }

    @Transactional
    public ZoneDto update(Long id, ZoneRequest req) {
        Zone z = find(id);
        apply(z, req);
        zones.flush();
        return ZoneDto.from(z);
    }

    @Transactional
    public void delete(Long id) {
        Zone z = find(id);
        if (assignments.existsByZoneId(id)) {
            z.setActive(false);
        } else {
            zones.delete(z);
        }
    }

    public Zone find(Long id) {
        return zones.findById(id).orElseThrow(() -> ApiException.notFound("La zona no existe."));
    }

    private void apply(Zone z, ZoneRequest req) {
        List<Integer> days = req.daysOfWeek();
        if (new HashSet<>(days).size() != days.size()) {
            throw ApiException.validation("daysOfWeek", "Hay días repetidos");
        }
        z.setName(req.name().trim());
        z.setDescription(req.description() == null || req.description().isBlank() ? null : req.description().trim());
        z.setDifficulty(req.difficulty());
        z.setDaysOfWeek(days.stream().sorted().toList());
        if (req.active() != null) {
            z.setActive(req.active());
        }
        if (req.sortOrder() != null) {
            z.setSortOrder(req.sortOrder());
        }
        replaceChecklist(z, req.checklist() == null ? List.of() : req.checklist());
    }

    private void replaceChecklist(Zone z, List<ZoneRequest.Item> items) {
        Map<Long, ChecklistItem> existing = z.getChecklist().stream()
                .filter(i -> i.getId() != null)
                .collect(Collectors.toMap(ChecklistItem::getId, Function.identity()));
        List<ChecklistItem> result = new java.util.ArrayList<>();
        int pos = 0;
        for (ZoneRequest.Item item : items) {
            ChecklistItem ci = item.id() != null ? existing.remove(item.id()) : null;
            if (ci == null) {
                ci = new ChecklistItem();
                ci.setZone(z);
            }
            ci.setText(item.text().trim());
            ci.setPosition(pos++);
            result.add(ci);
        }
        z.getChecklist().clear();
        z.getChecklist().addAll(result);
    }
}
