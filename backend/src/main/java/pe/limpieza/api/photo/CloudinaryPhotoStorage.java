package pe.limpieza.api.photo;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CloudinaryPhotoStorage implements PhotoStorage {

    private static final Logger log = LoggerFactory.getLogger(CloudinaryPhotoStorage.class);
    /** .../image/upload/[transformaciones/]v123/carpeta/archivo.jpg → carpeta/archivo */
    private static final Pattern PUBLIC_ID = Pattern.compile("/image/upload/(?:.*?/)?v\\d+/(.+)\\.[A-Za-z0-9]+$");

    private final Cloudinary cloudinary;

    public CloudinaryPhotoStorage(String cloudinaryUrl) {
        this.cloudinary = new Cloudinary(cloudinaryUrl);
        this.cloudinary.config.secure = true;
    }

    @Override
    public String upload(byte[] bytes, String contentType, String folder, String publicId) {
        try {
            Map<?, ?> res = cloudinary.uploader().upload(bytes, ObjectUtils.asMap(
                    "folder", folder,
                    "public_id", publicId,
                    "resource_type", "image",
                    "overwrite", true));
            return (String) res.get("secure_url");
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo subir la foto a Cloudinary", e);
        }
    }

    @Override
    public void delete(String url) {
        String id = publicIdFromUrl(url);
        if (id == null) {
            return;
        }
        try {
            cloudinary.uploader().destroy(id, ObjectUtils.asMap("resource_type", "image"));
        } catch (Exception e) {
            log.warn("No se pudo borrar la foto anterior {}: {}", id, e.getMessage());
        }
    }

    static String publicIdFromUrl(String url) {
        if (url == null) {
            return null;
        }
        Matcher m = PUBLIC_ID.matcher(url);
        return m.find() ? m.group(1) : null;
    }
}
