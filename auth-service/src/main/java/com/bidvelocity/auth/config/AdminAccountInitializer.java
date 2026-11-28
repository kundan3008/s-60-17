package com.bidvelocity.auth.config;

import com.bidvelocity.auth.entity.Role;
import com.bidvelocity.auth.entity.User;
import com.bidvelocity.auth.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates (or repairs) the platform admin account from configuration on every startup.
 * Admin accounts can't be created through public sign-up, so the environment
 * (ADMIN_EMAIL / ADMIN_PASSWORD / ADMIN_NAME) is the single source of truth:
 * changing ADMIN_PASSWORD and restarting the service changes the admin's password.
 */
@Component
public class AdminAccountInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminAccountInitializer.class);
    private static final int MIN_PASSWORD_LENGTH = 8;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${admin.email:}")
    private String email;

    @Value("${admin.password:}")
    private String password;

    @Value("${admin.name:Platform Admin}")
    private String name;

    public AdminAccountInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank()) {
            log.warn("ADMIN_EMAIL / ADMIN_PASSWORD not set: no admin account was created.");
            return;
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalStateException("ADMIN_PASSWORD must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }

        String normalizedEmail = email.trim().toLowerCase();
        String displayName = name.isBlank() ? "Platform Admin" : name.trim();

        User admin = userRepository.findByEmail(normalizedEmail).orElse(null);
        if (admin == null) {
            userRepository.save(new User(displayName, normalizedEmail, passwordEncoder.encode(password), Role.ADMIN));
            log.info("Created admin account {}", normalizedEmail);
            return;
        }

        boolean changed = false;
        if (admin.getRole() != Role.ADMIN) { admin.setRole(Role.ADMIN); changed = true; }
        if (!admin.isActive()) { admin.setActive(true); changed = true; }
        if (!admin.getName().equals(displayName)) { admin.setName(displayName); changed = true; }
        if (!passwordEncoder.matches(password, admin.getPassword())) {
            admin.setPassword(passwordEncoder.encode(password));
            changed = true;
        }
        if (changed) {
            userRepository.save(admin);
            log.info("Updated admin account {} from environment", normalizedEmail);
        }
    }
}
