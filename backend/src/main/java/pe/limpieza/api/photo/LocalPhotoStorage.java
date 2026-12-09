package pe.limpieza.api.photo;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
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
        String key = keyOf(url);
        if (key != null) {
            deleteKey(key);
        }
    }

    @Override
    public String keyOf(String url) {
        int i = url == null ? -1 : url.indexOf("/uploads/");
        return i < 0 ? null : url.substring(i + "/uploads/".length());
    }

    @Override
    public void deleteKey(String key) {
        Path file = root.resolve(key).normalize();
        if (file.startsWith(root)) {
            try {
                Files.deleteIfExists(file);
            } catch (IOException ignored) {
                // solo desarrollo
            }
        }
    }

    @Override
    public List<StoredPhoto> list() {
        Path dir = root.resolve(PhotoService.ROOT_FOLDER);
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(dir)) {
            return files.filter(Files::isRegularFile).map(f -> {
                try {
                    return new StoredPhoto(root.relativize(f).toString().replace('\\', '/'),
                            Files.getLastModifiedTime(f).toInstant());
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
