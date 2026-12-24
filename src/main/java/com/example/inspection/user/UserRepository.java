package com.example.inspection.user;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    @EntityGraph(attributePaths = "station")
    List<User> findByRoleInOrderByFullName(Collection<Role> roles);

    boolean existsByEmail(String email);
}
