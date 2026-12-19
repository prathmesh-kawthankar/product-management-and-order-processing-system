package com.orderprocessing.config;

import com.orderprocessing.entity.Role;
import com.orderprocessing.entity.User;
import com.orderprocessing.enums.RoleName;
import com.orderprocessing.repository.RoleRepository;
import com.orderprocessing.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class SuperAdminBootstrapRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminBootstrapRunner.class);

    private final BootstrapProperties bootstrapProperties;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public SuperAdminBootstrapRunner(BootstrapProperties bootstrapProperties,
                                     UserRepository userRepository,
                                     RoleRepository roleRepository,
                                     PasswordEncoder passwordEncoder) {
        this.bootstrapProperties = bootstrapProperties;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!bootstrapProperties.isEnabled()) {
            return;
        }
        if (userRepository.existsByRoleName(RoleName.SUPER_ADMIN)) {
            return;
        }
        String email = bootstrapProperties.getEmail();
        String password = bootstrapProperties.getPassword();
        if (email == null || email.isBlank() || password == null || password.length() < 8) {
            throw new IllegalStateException(
                    "BOOTSTRAP_SUPER_ADMIN_ENABLED=true requires valid BOOTSTRAP_SUPER_ADMIN_EMAIL and BOOTSTRAP_SUPER_ADMIN_PASSWORD (min 8 chars)");
        }
        if (userRepository.existsByEmailIgnoreCase(email.trim())) {
            throw new IllegalStateException("Cannot bootstrap SUPER_ADMIN: email already exists");
        }
        Role superAdminRole = roleRepository.findByName(RoleName.SUPER_ADMIN)
                .orElseThrow(() -> new IllegalStateException("SUPER_ADMIN role not found in database"));

        User superAdmin = new User(
                bootstrapProperties.getFullName().trim(),
                email.trim().toLowerCase(),
                passwordEncoder.encode(password),
                superAdminRole
        );
        userRepository.save(superAdmin);
        log.info("Bootstrapped initial SUPER_ADMIN account for {}", superAdmin.getEmail());
    }
}
