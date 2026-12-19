package com.orderprocessing.repository;

import com.orderprocessing.entity.User;
import com.orderprocessing.enums.RoleName;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByRoleName(RoleName roleName);

    Page<User> findAllByOrderByIdAsc(Pageable pageable);
}
