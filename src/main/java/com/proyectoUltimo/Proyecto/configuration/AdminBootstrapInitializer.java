package com.proyectoUltimo.Proyecto.configuration;

import com.proyectoUltimo.Proyecto.model.Role;
import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Idempotent bootstrapper that provisions an initial ADMIN account when
 * {@code app.admin.email} and {@code app.admin.password} are configured via environment.
 */
@Component
public class AdminBootstrapInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;
    private final String adminFullname;

    public AdminBootstrapInitializer(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.admin.email:}") String adminEmail,
            @Value("${app.admin.password:}") String adminPassword,
            @Value("${app.admin.fullname:Administrador}") String adminFullname) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.adminFullname = adminFullname;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (adminEmail == null || adminEmail.isBlank() || adminPassword == null || adminPassword.isBlank()) {
            return;
        }

        String normalizedEmail = adminEmail.trim().toLowerCase(Locale.ROOT);
        if (userRepository.findByEmailIgnoreCase(normalizedEmail) != null) {
            return;
        }

        String resolvedFullname = (adminFullname == null || adminFullname.isBlank())
                ? "Administrador"
                : adminFullname.trim();

        User admin = new User(
                normalizedEmail,
                passwordEncoder.encode(adminPassword),
                Role.ADMIN,
                resolvedFullname
        );
        userRepository.save(admin);
        log.info("Bootstrapped initial ADMIN user for {}", normalizedEmail);
    }
}
