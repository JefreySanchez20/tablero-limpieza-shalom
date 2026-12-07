package pe.limpieza.api.user;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.limpieza.api.common.ApiException;
import pe.limpieza.api.common.TimeUtils;

@Service
public class WorkerService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public WorkerService(UserRepository users, PasswordEncoder encoder, Clock clock) {
        this.users = users;
        this.encoder = encoder;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<UserDto> list(boolean includeInactive) {
        List<User> list = includeInactive
                ? users.findByRoleOrderByFullNameAsc(Role.WORKER)
                : users.findByRoleAndActiveTrueOrderByFullNameAsc(Role.WORKER);
        return list.stream().map(UserMapper::toDto).toList();
    }

    @Transactional
    public UserDto create(WorkerRequests.Create req) {
        String username = req.username().trim().toLowerCase(Locale.ROOT);
        if (users.existsByUsernameIgnoreCase(username)) {
            throw ApiException.validation("username", "Ese usuario ya existe");
        }
        User u = new User();
        u.setUsername(username);
        u.setFullName(req.fullName().trim());
        u.setPhone(blankToNull(req.phone()));
        u.setColor(req.color() == null ? User.DEFAULT_COLOR : req.color().toUpperCase(Locale.ROOT));
        u.setRole(Role.WORKER);
        u.setActive(true);
        u.setPasswordHash(encoder.encode(req.pin()));
        u.setCreatedAt(TimeUtils.now(clock));
        return UserMapper.toDto(users.save(u));
    }

    @Transactional
    public UserDto update(Long id, WorkerRequests.Update req) {
        User u = findWorker(id);
        u.setFullName(req.fullName().trim());
        u.setPhone(blankToNull(req.phone()));
        if (req.color() != null) {
            u.setColor(req.color().toUpperCase(Locale.ROOT));
        }
        u.setActive(req.active());
        return UserMapper.toDto(u);
    }

    @Transactional
    public void resetPin(Long id, String pin) {
        User u = findWorker(id);
        u.setPasswordHash(encoder.encode(pin));
        u.setFailedAttempts(0);
        u.setLockedUntil(null);
    }

    @Transactional
    public void deactivate(Long id) {
        findWorker(id).setActive(false);
    }

    public User findWorker(Long id) {
        return users.findById(id)
                .filter(u -> u.getRole() == Role.WORKER)
                .orElseThrow(() -> ApiException.notFound("El trabajador no existe."));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
