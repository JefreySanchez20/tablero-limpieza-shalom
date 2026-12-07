package pe.limpieza.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app")
public record AppProperties(String webOrigin, Admin admin, String cloudinaryUrl, Vapid vapid, String uploadDir) {

    public record Admin(String username, String password) {
    }

    /** Llaves VAPID para Web Push (base64url, como las genera {@code npx web-push generate-vapid-keys}). */
    public record Vapid(String publicKey, String privateKey, String subject) {

        public boolean configured() {
            return notBlank(publicKey) && notBlank(privateKey) && notBlank(subject);
        }
    }

    public static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
