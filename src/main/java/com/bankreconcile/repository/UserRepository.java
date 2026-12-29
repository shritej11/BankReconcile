package com.bankreconcile.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bankreconcile.model.User;

public interface UserRepository
        extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    java.util.List<User> findByRoleOrderByIdAsc(com.bankreconcile.enums.Role role);
}
