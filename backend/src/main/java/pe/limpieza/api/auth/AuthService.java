package pe.limpieza.api.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.limpieza.api.common.ApiException;
import pe.limpieza.api.common.TimeUtils;
import pe.limpieza.api.user.Role;
import pe.limpieza.api.user.User;
import pe.limpieza.api.user.UserMapper;
import pe.limpieza.api.user.UserRepository;

@Service
public class AuthService {

    static final int MAX_ATTEMPTS = 5;
    static final Duration LOCK_DURATION = Duration.ofMinutes(15);
    private static final String PIN_REGEX = "^\\d{4,6}$";

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwtService;
    private final Clock clock;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwtService, Clock clock) {
        this.users = users;
        this.encoder = encoder;
        this.jwtService = jwtService;
        this.clock = clock;
    }

    /** No hace rollback al fallar: el contador de intentos debe persistir. */
    @Transactional(noRollbackFor = ApiException.class)
    public AuthDtos.LoginResponse login(String username, String password) {
        User u = users.findByUsernameIgnoreCase(username.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(ApiException::invalidCredentials);
        OffsetDateTime now = TimeUtils.now(clock);

        if (u.getLockedUntil() != null && u.getLockedUntil().isAfter(now)) {
            throw ApiException.accountLocked(u.getLockedUntil().atZoneSameInstant(TimeUtils.LIMA).toOffsetDateTime());
        }
        if (!u.isActive()) {
            throw ApiException.accountDisabled();
        }
        if (!encoder.matches(password, u.getPasswordHash())) {
            int attempts = u.getFailedAttempts() + 1;
            if (attempts >= MAX_ATTEMPTS) {
                u.setLockedUntil(now.plus(LOCK_DURATION));
                u.setFailedAttempts(0);
            } else {
                u.setFailedAttempts(attempts);
            }
            users.save(u);
            throw ApiException.invalidCredentials();
        }

        u.setFailedAttempts(0);
        u.setLockedUntil(null);
        users.save(u);
        JwtService.IssuedToken token = jwtService.issue(u);
        return new AuthDtos.LoginResponse(token.token(), token.expiresAt(), UserMapper.toDto(u));
    }

    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword) {
        User u = users.findById(userId).orElseThrow(() -> ApiException.notFound("El usuario no existe."));
        if (!encoder.matches(currentPassword, u.getPasswordHash())) {
            throw ApiException.validation("currentPassword", "No es correcta");
        }
        if (u.getRole() == Role.WORKER && !newPassword.matches(PIN_REGEX)) {
            throw ApiException.validation("newPassword", "El PIN debe tener de 4 a 6 números");
        }
        if (u.getRole() == Role.ADMIN && newPassword.length() < 8) {
            throw ApiException.validation("newPassword", "Mínimo 8 caracteres");
        }
        u.setPasswordHash(encoder.encode(newPassword));
    }
}
