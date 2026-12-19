package com.orderprocessing.repository;

import com.orderprocessing.entity.Role;
import com.orderprocessing.enums.RoleName;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Long> {
    Optional<Role> findByName(RoleName name);
}
