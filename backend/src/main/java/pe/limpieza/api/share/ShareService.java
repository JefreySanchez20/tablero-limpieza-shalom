package pe.limpieza.api.share;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.limpieza.api.absence.Absence;
import pe.limpieza.api.absence.AbsenceRepository;
import pe.limpieza.api.assignment.Assignment;
import pe.limpieza.api.assignment.AssignmentRepository;
import pe.limpieza.api.assignment.AssignmentService;
import pe.limpieza.api.user.User;

@Service
public class ShareService {

    private static final String[] DAY_NAMES = {"Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo"};
    private static final DateTimeFormatter DD_MM = DateTimeFormatter.ofPattern("dd/MM");

    private final AssignmentRepository assignments;
    private final AbsenceRepository absences;

    public ShareService(AssignmentRepository assignments, AbsenceRepository absences) {
        this.assignments = assignments;
        this.absences = absences;
    }

    /**
     * Texto plano para WhatsApp, agrupado por trabajador (ordenado por nombre). Se usa el primer nombre,
     * salvo que dos trabajadores lo compartan: entonces va el nombre completo. Se omiten las líneas vacías.
     */
    @Transactional(readOnly = true)
    public String whatsapp(LocalDate date) {
        List<Assignment> day = assignments.findByDate(date).stream().sorted(AssignmentService.COLUMN_ORDER).toList();
        List<Absence> absent = absences.findByDateBetweenOrderByDateAscIdAsc(date, date);

        Map<User, List<String>> byWorker = new LinkedHashMap<>();
        List<String> unassigned = new ArrayList<>();
        day.stream()
                .sorted(Comparator.comparing((Assignment a) -> a.getWorker() == null ? "" : a.getWorker().getFullName(),
                        String.CASE_INSENSITIVE_ORDER).thenComparing(AssignmentService.COLUMN_ORDER))
                .forEach(a -> {
                    if (a.getWorker() == null) {
                        unassigned.add(a.getZone().getName());
                    } else {
                        byWorker.computeIfAbsent(a.getWorker(), k -> new ArrayList<>()).add(a.getZone().getName());
                    }
                });

        List<User> people = new ArrayList<>(byWorker.keySet());
        absent.forEach(ab -> people.add(ab.getWorker()));
        Map<String, Long> firstNameCount = people.stream().distinct()
                .collect(Collectors.groupingBy(ShareService::firstName, Collectors.counting()));

        StringBuilder sb = new StringBuilder();
        sb.append("🧹 *Limpieza — ").append(DAY_NAMES[date.getDayOfWeek().getValue() - 1]).append(' ')
                .append(date.format(DD_MM)).append('*');

        if (!byWorker.isEmpty()) {
            sb.append("\n");
            byWorker.forEach((w, zones) -> sb.append("\n• *").append(display(w, firstNameCount)).append(":* ")
                    .append(String.join(", ", zones)));
        }
        List<String> footer = new ArrayList<>();
        if (!unassigned.isEmpty()) {
            footer.add("⚠️ Sin asignar: " + String.join(", ", unassigned));
        }
        if (!absent.isEmpty()) {
            footer.add("🚫 Ausente: " + absent.stream().map(ab -> display(ab.getWorker(), firstNameCount))
                    .collect(Collectors.joining(", ")));
        }
        if (byWorker.isEmpty() && unassigned.isEmpty()) {
            footer.add(0, "No hay zonas para este día.");
        }
        if (!footer.isEmpty()) {
            sb.append("\n\n").append(String.join("\n", footer));
        }
        return sb.toString();
    }

    private static String firstName(User u) {
        return u.getFullName().trim().split("\\s+")[0];
    }

    private static String display(User u, Map<String, Long> firstNameCount) {
        String first = firstName(u);
        return firstNameCount.getOrDefault(first, 0L) > 1 ? u.getFullName().trim() : first;
    }
}
