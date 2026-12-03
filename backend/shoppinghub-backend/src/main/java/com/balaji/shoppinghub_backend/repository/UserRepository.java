package com.balaji.shoppinghub_backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.balaji.shoppinghub_backend.entity.Role;
import com.balaji.shoppinghub_backend.entity.User;

/** Spring Data generates the SQL for these methods from their names at start-up. */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    long countByRole(Role role);

    List<User> findAllByOrderByIdAsc();
}
