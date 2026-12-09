package pe.limpieza.api.photo;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pe.limpieza.api.assignment.Assignment;
import pe.limpieza.api.assignment.AssignmentRepository;
import pe.limpieza.api.common.TimeUtils;

/**
 * Cada madrugada (3:00 Lima):
 * <ol>
 *   <li>Borra las fotos de tarjetas con fecha de hace más de {@code app.photo-retention-days} días. La tarjeta se
 *       queda (con {@code photoExpired = true}); solo se pierde la foto.</li>
 *   <li>Borra fotos huérfanas: guardadas en el almacenamiento pero que ninguna tarjeta usa (con más de 24 h, para
 *       no chocar con una subida en curso).</li>
 * </ol>
 * Si un día no corre, el siguiente lo hace todo: los criterios no dependen de la fecha de la última ejecución.
 * {@code @Lazy(false)}: con lazy-initialization global, si el bean no se crea el cron no se registra.
 */
@Component
@Lazy(false)
public class PhotoCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(PhotoCleanupJob.class);
    static final Duration ORPHAN_GRACE = Duration.ofHours(24);
    static final int MAX_ORPHANS_PER_RUN = 500;

    public record Result(int expired, int orphans) {
    }

    private final AssignmentRepository assignments;
    private final PhotoStorage storage;
    private final Clock clock;
    private final int retentionDays;

    public PhotoCleanupJob(AssignmentRepository assignments, PhotoStorage storage, Clock clock,
                           @Value("${app.photo-retention-days:90}") int retentionDays) {
        this.assignments = assignments;
        this.storage = storage;
        this.clock = clock;
        this.retentionDays = retentionDays;
    }

    @Scheduled(cron = "0 0 3 * * *", zone = "America/Lima")
    public void scheduled() {
        try {
            Result r = run();
            log.info("Limpieza de fotos: {} vencidas (> {} días) y {} huérfanas borradas.", r.expired(), retentionDays,
                    r.orphans());
        } catch (Exception e) {
            log.warn("La limpieza de fotos falló; se reintenta mañana: {}", e.getMessage());
        }
    }

    public Result run() {
        if (!storage.enabled() || retentionDays <= 0) {
            return new Result(0, 0);
        }
        return new Result(expireOld(), deleteOrphans());
    }

    private int expireOld() {
        LocalDate cutoff = TimeUtils.today(clock).minusDays(retentionDays);
        List<Assignment> old = assignments.findByDateBeforeAndPhotoUrlIsNotNull(cutoff);
        for (Assignment a : old) {
            storage.delete(a.getPhotoUrl()); // si falla, queda huérfana y la borra el paso 2 otro día
            a.setPhotoUrl(null);
            a.setPhotoExpired(true);
        }
        assignments.saveAll(old);
        return old.size();
    }

    private int deleteOrphans() {
        Set<String> used = new HashSet<>();
        for (String url : assignments.findAllPhotoUrls()) {
            String key = storage.keyOf(url);
            if (key == null) {
                // No reconocemos una URL en uso: mejor no borrar nada que borrar una foto válida.
                log.warn("Limpieza de huérfanas omitida: URL no reconocida {}", url);
                return 0;
            }
            used.add(key);
        }
        Instant olderThan = TimeUtils.now(clock).toInstant().minus(ORPHAN_GRACE);
        int deleted = 0;
        for (PhotoStorage.StoredPhoto p : storage.list()) {
            if (deleted >= MAX_ORPHANS_PER_RUN) {
                break;
            }
            if (!used.contains(p.key()) && p.createdAt().isBefore(olderThan)) {
                storage.deleteKey(p.key());
                deleted++;
            }
        }
        return deleted;
    }
}
