package pe.limpieza.api.photo;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Solo para desarrollo (perfil {@code dev} sin CLOUDINARY_URL): guarda en disco y sirve en {@code /uploads/**}.
 */
public class LocalPhotoStorage implements PhotoStorage {

    private final Path root;

    public LocalPhotoStorage(Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    public Path root() {
        return root;
    }

    @Override
    public String upload(byte[] bytes, String contentType, String folder, String publicId) {
        String ext = switch (contentType) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
        Path file = root.resolve(folder).resolve(publicId + ext).normalize();
        if (!file.startsWith(root)) {
            throw new IllegalArgumentException("Ruta inválida");
        }
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, bytes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/uploads/").path(root.relativize(file).toString().replace('\\', '/'))
                .toUriString();
    }

    @Override
    public void delete(String url) {
        int i = url == null ? -1 : url.indexOf("/uploads/");
        if (i < 0) {
            return;
        }
        Path file = root.resolve(url.substring(i + "/uploads/".length())).normalize();
        if (file.startsWith(root)) {
            try {
                Files.deleteIfExists(file);
            } catch (IOException ignored) {
                // solo desarrollo
            }
        }
    }
}
