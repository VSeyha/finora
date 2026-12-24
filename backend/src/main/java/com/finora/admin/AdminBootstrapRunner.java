package com.finora.admin;

import com.finora.category.DefaultCategorySeeder;
import com.finora.user.User;
import com.finora.user.UserRepository;
import com.finora.user.UserRole;
import com.finora.user.UserStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ensures a System Administrator account exists on startup (configurable via FINORA_ADMIN_EMAIL / FINORA_ADMIN_PASSWORD).
 */
@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final UserRepository userRepository;
    private final DefaultCategorySeeder categorySeeder;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;
    private final String adminName;

    public AdminBootstrapRunner(
            UserRepository userRepository,
            DefaultCategorySeeder categorySeeder,
            PasswordEncoder passwordEncoder,
            @Value("${finora.admin.email:admin@finora.app}") String adminEmail,
            @Value("${finora.admin.password:AdminFinora2026}") String adminPassword,
            @Value("${finora.admin.full-name:Finora Admin}") String adminName
    ) {
        this.userRepository = userRepository;
        this.categorySeeder = categorySeeder;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.adminName = adminName;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (adminEmail == null || adminEmail.isBlank()) return;
        String normalized = adminEmail.trim().toLowerCase();

        userRepository.findByEmailIgnoreCase(normalized).ifPresentOrElse(
                existing -> {
                    if (existing.getRole() != UserRole.ADMIN) {
                        existing.setRole(UserRole.ADMIN);
                        userRepository.save(existing);
                        log.info("Promoted bootstrap admin user: {}", normalized);
                    }
                },
                () -> {
                    User admin = new User();
                    admin.setFullName(adminName);
                    admin.setEmail(normalized);
                    admin.setPasswordHash(passwordEncoder.encode(adminPassword));
                    admin.setRole(UserRole.ADMIN);
                    admin.setStatus(UserStatus.ACTIVE);
                    admin.setBaseCurrencyCode("USD");
                    admin = userRepository.save(admin);
                    categorySeeder.seedForUser(admin.getId());
                    log.info("Bootstrapped default System Administrator account: {}", normalized);
                }
        );
    }
}
