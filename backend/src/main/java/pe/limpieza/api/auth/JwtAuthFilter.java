package pe.limpieza.api.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import pe.limpieza.api.common.ApiException;
import pe.limpieza.api.config.SecurityConfig;
import pe.limpieza.api.user.User;
import pe.limpieza.api.user.UserRepository;

/**
 * Valida el JWT y carga al usuario desde la BD en cada request: si fue desactivado,
 * se rechaza aunque el token siga vigente.
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final List<String> PUBLIC_PATHS = List.of("/api/health", "/api/auth/login", "/api/push/public-key");

    private final JwtService jwtService;
    private final UserRepository users;
    private final ObjectMapper objectMapper;

    public JwtAuthFilter(JwtService jwtService, UserRepository users, ObjectMapper objectMapper) {
        this.jwtService = jwtService;
        this.users = users;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return PUBLIC_PATHS.contains(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            chain.doFilter(request, response);
            return;
        }

        Optional<JwtService.TokenClaims> claims = jwtService.parse(header.substring(7).trim());
        if (claims.isEmpty()) {
            // Token inválido o vencido: sigue sin autenticar y el entry point responde 401.
            chain.doFilter(request, response);
            return;
        }

        Optional<User> user = users.findById(claims.get().userId());
        if (user.isEmpty()) {
            chain.doFilter(request, response);
            return;
        }
        User u = user.get();
        if (!u.isActive()) {
            SecurityConfig.write(response, objectMapper, HttpStatus.FORBIDDEN,
                    ApiException.accountDisabled().toApiError());
            return;
        }

        AuthUser principal = new AuthUser(u.getId(), u.getUsername(), u.getRole());
        var auth = new UsernamePasswordAuthenticationToken(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + u.getRole().name())));
        SecurityContextHolder.getContext().setAuthentication(auth);
        chain.doFilter(request, response);
    }
}
