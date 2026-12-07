package pe.limpieza.api.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Date;
import java.util.Optional;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;
import pe.limpieza.api.common.TimeUtils;
import pe.limpieza.api.config.JwtProperties;
import pe.limpieza.api.user.Role;
import pe.limpieza.api.user.User;

@Service
public class JwtService {

    static final Duration ADMIN_TTL = Duration.ofHours(8);
    static final Duration WORKER_TTL = Duration.ofDays(30);

    private final SecretKey key;
    private final Clock clock;

    public JwtService(JwtProperties props, Clock clock) {
        if (props.secret() == null || props.secret().length() < 32) {
            throw new IllegalStateException("JWT_SECRET debe tener al menos 32 caracteres");
        }
        this.key = Keys.hmacShaKeyFor(props.secret().getBytes(StandardCharsets.UTF_8));
        this.clock = clock;
    }

    public record IssuedToken(String token, OffsetDateTime expiresAt) {
    }

    public record TokenClaims(Long userId, Role role) {
    }

    public IssuedToken issue(User user) {
        OffsetDateTime now = TimeUtils.now(clock);
        OffsetDateTime exp = now.plus(user.getRole() == Role.ADMIN ? ADMIN_TTL : WORKER_TTL);
        String token = Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim("role", user.getRole().name())
                .issuedAt(Date.from(now.toInstant()))
                .expiration(Date.from(exp.toInstant()))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
        return new IssuedToken(token, exp);
    }

    public Optional<TokenClaims> parse(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .clock(() -> Date.from(clock.instant()))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return Optional.of(new TokenClaims(Long.valueOf(claims.getSubject()),
                    Role.valueOf(claims.get("role", String.class))));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
