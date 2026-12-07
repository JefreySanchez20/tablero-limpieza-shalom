package pe.limpieza.api.user;

public final class UserMapper {

    private UserMapper() {
    }

    public static UserDto toDto(User u) {
        return new UserDto(u.getId(), u.getUsername(), u.getFullName(), u.getRole(), u.getPhone(), u.getColor(),
                u.isActive());
    }
}
