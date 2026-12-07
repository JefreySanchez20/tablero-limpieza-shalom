package pe.limpieza.api.auth;

import java.time.Clock;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pe.limpieza.api.common.TimeUtils;
import pe.limpieza.api.config.AppProperties;
import pe.limpieza.api.user.Role;
import pe.limpieza.api.user.User;
import pe.limpieza.api.user.UserRepository;

/** Crea el primer admin con ADMIN_USERNAME / ADMIN_PASSWORD si todavía no existe ninguno. */
@Component
public class AdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AppProperties props;
    private final Clock clock;

    public AdminSeeder(UserRepository users, PasswordEncoder encoder, AppProperties props, Clock clock) {
        this.users = users;
        this.encoder = encoder;
        this.props = props;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByRole(Role.ADMIN)) {
            return;
        }
        AppProperties.Admin admin = props.admin();
        if (admin == null || isBlank(admin.username()) || isBlank(admin.password())) {
            log.warn("No hay ningún ADMIN y faltan ADMIN_USERNAME / ADMIN_PASSWORD: no se creó el admin.");
            return;
        }
        if (admin.password().length() < 8) {
            log.warn("ADMIN_PASSWORD debe tener al menos 8 caracteres: no se creó el admin.");
            return;
        }
        User u = new User();
        u.setUsername(admin.username().trim().toLowerCase(Locale.ROOT));
        u.setPasswordHash(encoder.encode(admin.password()));
        u.setRole(Role.ADMIN);
        u.setFullName("Administrador");
        u.setActive(true);
        u.setCreatedAt(TimeUtils.now(clock));
        users.save(u);
        log.info("Admin '{}' creado.", u.getUsername());
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
