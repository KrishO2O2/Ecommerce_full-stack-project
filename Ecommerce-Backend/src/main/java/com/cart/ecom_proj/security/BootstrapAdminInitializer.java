package com.cart.ecom_proj.security;

import com.cart.ecom_proj.config.AuthProperties;
import com.cart.ecom_proj.model.Role;
import com.cart.ecom_proj.model.User;
import com.cart.ecom_proj.repo.UserRepo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Optionally seeds an initial ADMIN account when APP_BOOTSTRAP_ADMIN_EMAIL and
 * APP_BOOTSTRAP_ADMIN_PASSWORD are explicitly supplied via environment variables.
 */
@Component
public class BootstrapAdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminInitializer.class);

    private final AuthProperties authProperties;
    private final UserRepo userRepo;
    private final PasswordEncoder passwordEncoder;

    public BootstrapAdminInitializer(
            AuthProperties authProperties,
            UserRepo userRepo,
            PasswordEncoder passwordEncoder) {
        this.authProperties = authProperties;
        this.userRepo = userRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        AuthProperties.BootstrapAdmin cfg = authProperties.getBootstrapAdmin();
        if (cfg.getEmail() == null || cfg.getEmail().isBlank()
                || cfg.getPassword() == null || cfg.getPassword().isBlank()) {
            return;
        }

        String normalizedEmail = cfg.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepo.existsByEmailIgnoreCase(normalizedEmail)) {
            return;
        }

        User admin = new User();
        admin.setEmail(normalizedEmail);
        admin.setFullName(cfg.getFullName() != null && !cfg.getFullName().isBlank()
                ? cfg.getFullName().trim()
                : "Store Admin");
        admin.setPasswordHash(passwordEncoder.encode(cfg.getPassword()));
        admin.setRole(Role.ADMIN);
        userRepo.save(admin);
        log.info("Bootstrapped initial ADMIN user '{}'", normalizedEmail);
    }
}
