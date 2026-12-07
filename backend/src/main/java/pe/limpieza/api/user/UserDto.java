package pe.limpieza.api.user;

public record UserDto(Long id, String username, String fullName, Role role, String phone, String color,
                      boolean active) {
}
