package pe.limpieza.api.photo;

import java.io.IOException;
import java.time.Clock;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.multipart.MultipartFile;
import pe.limpieza.api.assignment.Assignment;
import pe.limpieza.api.assignment.AssignmentDto;
import pe.limpieza.api.assignment.AssignmentService;
import pe.limpieza.api.common.ApiException;
import pe.limpieza.api.common.TimeUtils;

@Service
public class PhotoService {

    public static final String ROOT_FOLDER = "tablero-limpieza";
    static final long MAX_BYTES = 5L * 1024 * 1024;
    static final Set<String> TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    private static final DateTimeFormatter YYYY_MM = DateTimeFormatter.ofPattern("yyyy-MM");

    private final AssignmentService assignments;
    private final PhotoStorage storage;
    private final Clock clock;

    public PhotoService(AssignmentService assignments, PhotoStorage storage, Clock clock) {
        this.assignments = assignments;
        this.storage = storage;
        this.clock = clock;
    }

    /** Foto de una tarea propia y de hoy. Reemplaza (y borra) la anterior. */
    @Transactional
    public AssignmentDto upload(Long workerId, Long assignmentId, MultipartFile file) {
        Assignment a = assignments.findOwnToday(workerId, assignmentId);
        if (file == null || file.isEmpty()) {
            throw ApiException.validation("file", "Falta la foto");
        }
        String type = file.getContentType() == null ? "" : file.getContentType().toLowerCase();
        if (!TYPES.contains(type)) {
            throw ApiException.validation("file", "La foto debe ser JPG, PNG o WEBP");
        }
        if (file.getSize() > MAX_BYTES) {
            throw ApiException.validation("file", "La foto pesa más de 5 MB");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw ApiException.validation("file", "No se pudo leer la foto");
        }

        var now = TimeUtils.now(clock);
        String url = storage.upload(bytes, type, ROOT_FOLDER + "/" + now.format(YYYY_MM),
                "assignment-" + a.getId() + "-" + now.toInstant().toEpochMilli());
        String previous = a.getPhotoUrl();
        a.setPhotoUrl(url);
        a.setPhotoExpired(false);
        a.setUpdatedAt(now);
        if (previous != null && !previous.equals(url)) {
            storage.delete(previous);
        }
        return AssignmentDto.from(a);
    }

    /** Se borraron tarjetas con foto: se borran también de Cloudinary, solo si la transacción se confirmó. */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDiscarded(PhotosDiscardedEvent e) {
        e.urls().forEach(storage::delete);
    }
}
