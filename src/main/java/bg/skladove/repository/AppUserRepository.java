package bg.skladove.repository;

import bg.skladove.enums.Role;
import bg.skladove.model.AppUser;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByUsername(String username);

    List<AppUser> findByRole(Role role);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);
}