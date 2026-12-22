package com.example.inspection.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.inspection.auth.AuthService;
import com.example.inspection.user.Role;
import com.example.inspection.user.User;
import com.example.inspection.user.UserRepository;

/**
 * Admins can only be created by admins, so the very first one has to come from somewhere:
 * it is created at startup from configuration (environment variables in production).
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public AdminBootstrap(UserRepository userRepository, PasswordEncoder passwordEncoder,
            @Value("${app.bootstrap.admin-email:}") String email,
            @Value("${app.bootstrap.admin-password:}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank()) {
            return;
        }
        String normalized = AuthService.normalizeEmail(email);
        if (!userRepository.existsByEmail(normalized)) {
            userRepository.save(new User(normalized, passwordEncoder.encode(password), "Administrator",
                    Role.ADMIN, null));
            log.info("Created bootstrap admin account {}", normalized);
        }
    }
}
