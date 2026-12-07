package pe.limpieza.api.photo;

/** Dónde se guardan las fotos. En producción, Cloudinary (el disco de Render es efímero). */
public interface PhotoStorage {

    /** Sube la imagen y devuelve su URL pública (https). */
    String upload(byte[] bytes, String contentType, String folder, String publicId);

    /** Borra una foto subida antes, a partir de su URL. Nunca lanza: si falla, solo se registra. */
    void delete(String url);

    default boolean enabled() {
        return true;
    }
}
