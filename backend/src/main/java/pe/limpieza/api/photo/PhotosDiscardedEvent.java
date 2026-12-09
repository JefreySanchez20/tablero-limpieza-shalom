package pe.limpieza.api.photo;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import pe.limpieza.api.assignment.Assignment;

/** Se borraron tarjetas que tenían foto. {@link PhotoService} las borra del almacenamiento después del commit. */
public record PhotosDiscardedEvent(List<String> urls) {

    /** {@code null} si ninguna tenía foto (no hace falta publicar nada). */
    public static PhotosDiscardedEvent of(Collection<Assignment> removed) {
        List<String> urls = removed.stream().map(Assignment::getPhotoUrl).filter(Objects::nonNull).toList();
        return urls.isEmpty() ? null : new PhotosDiscardedEvent(urls);
    }
}
