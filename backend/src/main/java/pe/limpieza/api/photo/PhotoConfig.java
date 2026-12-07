package pe.limpieza.api.photo;

import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import pe.limpieza.api.config.AppProperties;

@Configuration
public class PhotoConfig implements WebMvcConfigurer {

    private static final Logger log = LoggerFactory.getLogger(PhotoConfig.class);

    private final AppProperties props;
    private final Environment env;

    public PhotoConfig(AppProperties props, Environment env) {
        this.props = props;
        this.env = env;
    }

    @Bean
    public PhotoStorage photoStorage() {
        if (AppProperties.notBlank(props.cloudinaryUrl())) {
            return new CloudinaryPhotoStorage(props.cloudinaryUrl());
        }
        if (devMode()) {
            log.info("Fotos: sin CLOUDINARY_URL, se guardan en disco ({}) — solo desarrollo.", uploadDir());
            return new LocalPhotoStorage(uploadDir());
        }
        log.warn("Fotos desactivadas: falta CLOUDINARY_URL.");
        return new DisabledPhotoStorage();
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        if (!AppProperties.notBlank(props.cloudinaryUrl()) && devMode()) {
            registry.addResourceHandler("/uploads/**").addResourceLocations(uploadDir().toUri().toString());
        }
    }

    private boolean devMode() {
        return env.acceptsProfiles(Profiles.of("dev"));
    }

    private Path uploadDir() {
        String dir = AppProperties.notBlank(props.uploadDir()) ? props.uploadDir() : "uploads";
        return Path.of(dir).toAbsolutePath().normalize();
    }
}
