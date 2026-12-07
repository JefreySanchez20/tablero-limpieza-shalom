package pe.limpieza.api.photo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CloudinaryPhotoStorageTest {

    @Test
    void extractsPublicIdFromSecureUrl() {
        assertThat(CloudinaryPhotoStorage.publicIdFromUrl(
                "https://res.cloudinary.com/demo/image/upload/v1733550000/tablero-limpieza/2026-12/assignment-55-1733550000000.jpg"))
                .isEqualTo("tablero-limpieza/2026-12/assignment-55-1733550000000");
        assertThat(CloudinaryPhotoStorage.publicIdFromUrl(
                "https://res.cloudinary.com/demo/image/upload/c_fill,w_200/v12/a/b.webp")).isEqualTo("a/b");
        assertThat(CloudinaryPhotoStorage.publicIdFromUrl("https://otro.com/x.jpg")).isNull();
        assertThat(CloudinaryPhotoStorage.publicIdFromUrl(null)).isNull();
    }
}
