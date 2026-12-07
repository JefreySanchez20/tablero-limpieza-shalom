package pe.limpieza.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import pe.limpieza.api.common.ApiException;
import pe.limpieza.api.common.TimeUtils;
import pe.limpieza.api.config.JwtProperties;
import pe.limpieza.api.user.Role;
import pe.limpieza.api.user.User;
import pe.limpieza.api.user.UserRepository;

class AuthServiceTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-07T13:00:00Z"), TimeUtils.LIMA);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private UserRepository users;
    private AuthService service;
    private User worker;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        JwtService jwt = new JwtService(new JwtProperties("x".repeat(64)), clock);
        service = new AuthService(users, encoder, jwt, clock);

        worker = new User();
        worker.setId(1L);
        worker.setUsername("juan");
        worker.setFullName("Juan Pérez");
        worker.setRole(Role.WORKER);
        worker.setPasswordHash(encoder.encode("1234"));
        when(users.findByUsernameIgnoreCase("juan")).thenReturn(Optional.of(worker));
        when(users.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void locksAccountAfterFiveFailedAttempts() {
        for (int i = 1; i <= 4; i++) {
            assertCode(() -> service.login("juan", "0000"), "INVALID_CREDENTIALS");
            assertThat(worker.getFailedAttempts()).isEqualTo(i);
            assertThat(worker.getLockedUntil()).isNull();
        }
        assertCode(() -> service.login("juan", "0000"), "INVALID_CREDENTIALS");
        assertThat(worker.getFailedAttempts()).isZero();
        assertThat(worker.getLockedUntil()).isEqualTo(TimeUtils.now(clock).plusMinutes(15));

        // Ni con el PIN correcto entra mientras está bloqueado.
        assertThatThrownBy(() -> service.login("juan", "1234"))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getCode()).isEqualTo("ACCOUNT_LOCKED");
                    assertThat(e.getLockedUntil()).isNotNull();
                });
    }

    @Test
    void lockExpiresAfterFifteenMinutes() {
        worker.setLockedUntil(TimeUtils.now(clock).minusSeconds(1));
        var res = service.login("juan", "1234");
        assertThat(res.token()).isNotBlank();
        assertThat(worker.getLockedUntil()).isNull();
    }

    @Test
    void successResetsCounterAndWorkerTokenLasts30Days() {
        worker.setFailedAttempts(3);
        var res = service.login("JUAN", "1234");
        assertThat(worker.getFailedAttempts()).isZero();
        assertThat(res.expiresAt()).isEqualTo(TimeUtils.now(clock).plusDays(30));
        assertThat(res.user().username()).isEqualTo("juan");
    }

    @Test
    void disabledUserIsRejected() {
        worker.setActive(false);
        assertCode(() -> service.login("juan", "1234"), "ACCOUNT_DISABLED");
    }

    @Test
    void unknownUserGetsGenericError() {
        when(users.findByUsernameIgnoreCase("nadie")).thenReturn(Optional.empty());
        assertCode(() -> service.login("nadie", "1234"), "INVALID_CREDENTIALS");
    }

    @Test
    void workerNewPasswordMustBeAPin() {
        when(users.findById(1L)).thenReturn(Optional.of(worker));
        assertCode(() -> service.changePassword(1L, "1234", "abcd"), "VALIDATION_ERROR");
        service.changePassword(1L, "1234", "567890");
        assertThat(encoder.matches("567890", worker.getPasswordHash())).isTrue();
    }

    private static void assertCode(Runnable r, String code) {
        assertThatThrownBy(r::run).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getCode()).isEqualTo(code));
    }

}
