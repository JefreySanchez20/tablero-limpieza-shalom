package pe.limpieza.api.auth;

import pe.limpieza.api.user.Role;

/** Principal autenticado que se guarda en el SecurityContext. */
public record AuthUser(Long id, String username, Role role) {
}
