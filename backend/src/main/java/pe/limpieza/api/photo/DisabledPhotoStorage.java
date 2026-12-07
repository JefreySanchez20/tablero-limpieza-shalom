package pe.limpieza.api.photo;

import org.springframework.http.HttpStatus;
import pe.limpieza.api.common.ApiException;

/** Sin CLOUDINARY_URL en producción: las fotos se rechazan con 503. */
public class DisabledPhotoStorage implements PhotoStorage {

    @Override
    public String upload(byte[] bytes, String contentType, String folder, String publicId) {
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PHOTOS_DISABLED",
                "Las fotos todavía no están activadas. Avísale a tu jefe.");
    }

    @Override
    public void delete(String url) {
    }

    @Override
    public boolean enabled() {
        return false;
    }
}
