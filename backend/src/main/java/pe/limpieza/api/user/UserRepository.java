package pe.limpieza.api.user;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByRole(Role role);

    List<User> findByRoleOrderByFullNameAsc(Role role);

    List<User> findByRoleAndActiveTrueOrderByFullNameAsc(Role role);
}
