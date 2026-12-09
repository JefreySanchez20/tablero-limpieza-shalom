package pe.limpieza.api.photo;

import java.time.Instant;
import java.util.List;

/** Dónde se guardan las fotos. En producción, Cloudinary (el disco de Render es efímero). */
public interface PhotoStorage {

    /** Una foto guardada: su clave (public_id en Cloudinary, ruta relativa en local) y cuándo se subió. */
    record StoredPhoto(String key, Instant createdAt) {
    }

    /** Sube la imagen y devuelve su URL pública (https). */
    String upload(byte[] bytes, String contentType, String folder, String publicId);

    /** Borra una foto subida antes, a partir de su URL. Nunca lanza: si falla, solo se registra. */
    void delete(String url);

    default boolean enabled() {
        return true;
    }

    /** Todas las fotos de la app (carpeta {@code tablero-limpieza/}). Para buscar fotos huérfanas. */
    default List<StoredPhoto> list() {
        return List.of();
    }

    /** Clave de una URL devuelta por {@link #upload}; {@code null} si no se reconoce. */
    default String keyOf(String url) {
        return null;
    }

    /** Borra por clave. Nunca lanza. */
    default void deleteKey(String key) {
    }
}
