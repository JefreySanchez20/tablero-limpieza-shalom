package pe.limpieza.api.photo;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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
        if (id != null) {
            deleteKey(id);
        }
    }

    @Override
    public List<StoredPhoto> list() {
        List<StoredPhoto> out = new ArrayList<>();
        String cursor = null;
        try {
            do {
                Map<String, Object> opts = new HashMap<>(ObjectUtils.asMap(
                        "type", "upload", "resource_type", "image", "prefix", PhotoService.ROOT_FOLDER + "/",
                        "max_results", 500));
                if (cursor != null) {
                    opts.put("next_cursor", cursor);
                }
                Map<?, ?> res = cloudinary.api().resources(opts);
                for (Object o : (List<?>) res.get("resources")) {
                    Map<?, ?> r = (Map<?, ?>) o;
                    out.add(new StoredPhoto((String) r.get("public_id"), Instant.parse((String) r.get("created_at"))));
                }
                cursor = (String) res.get("next_cursor");
            } while (cursor != null);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo listar las fotos de Cloudinary", e);
        }
        return out;
    }

    @Override
    public String keyOf(String url) {
        return publicIdFromUrl(url);
    }

    @Override
    public void deleteKey(String key) {
        try {
            cloudinary.uploader().destroy(key, ObjectUtils.asMap("resource_type", "image"));
        } catch (Exception e) {
            log.warn("No se pudo borrar la foto {}: {}", key, e.getMessage());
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
