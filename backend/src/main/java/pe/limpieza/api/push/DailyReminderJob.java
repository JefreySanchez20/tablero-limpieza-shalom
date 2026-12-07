package pe.limpieza.api.push;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pe.limpieza.api.assignment.Assignment;
import pe.limpieza.api.assignment.AssignmentRepository;
import pe.limpieza.api.assignment.AssignmentService;
import pe.limpieza.api.assignment.AssignmentStatus;
import pe.limpieza.api.common.TimeUtils;

/**
 * "Hoy te toca: Baños, Patio" a las 6:00 (Lima) a cada trabajador con zonas pendientes hoy.
 * Solo corre si el ping de cron-job.org mantiene vivo el servicio en Render.
 * {@code @Lazy(false)}: con lazy-initialization global, si el bean no se crea, el cron nunca se registra.
 */
@Component
@Lazy(false)
public class DailyReminderJob {

    private static final Logger log = LoggerFactory.getLogger(DailyReminderJob.class);

    private final AssignmentRepository assignments;
    private final PushService push;
    private final Clock clock;

    public DailyReminderJob(AssignmentRepository assignments, PushService push, Clock clock) {
        this.assignments = assignments;
        this.push = push;
        this.clock = clock;
    }

    @Scheduled(cron = "0 0 6 * * *", zone = "America/Lima")
    public void scheduled() {
        int sent = run();
        log.info("Aviso diario enviado a {} trabajadores.", sent);
    }

    /**
     * Devuelve a cuántos trabajadores se les envió al menos una notificación.
     * Sin {@code @Transactional} a propósito: dentro de una transacción de solo lectura no se guardaría el
     * borrado de las suscripciones vencidas (404/410). {@code findByDate} ya trae zona y trabajador.
     */
    public int run() {
        if (!push.enabled()) {
            return 0;
        }
        Map<Long, List<String>> byWorker = assignments.findByDate(TimeUtils.today(clock)).stream()
                .filter(a -> a.getWorker() != null && a.getWorker().isActive()
                        && a.getStatus() == AssignmentStatus.PENDING)
                .sorted(AssignmentService.COLUMN_ORDER)
                .collect(Collectors.groupingBy(a -> a.getWorker().getId(), LinkedHashMap::new,
                        Collectors.mapping((Assignment a) -> a.getZone().getName(), Collectors.toList())));
        int count = 0;
        for (var e : byWorker.entrySet()) {
            if (push.sendTo(e.getKey(), "Limpieza de hoy", "Hoy te toca: " + String.join(", ", e.getValue()),
                    PushService.TODAY_URL) > 0) {
                count++;
            }
        }
        return count;
    }
}
