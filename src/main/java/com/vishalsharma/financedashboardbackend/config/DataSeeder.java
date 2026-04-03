package com.vishalsharma.financedashboardbackend.config;

import com.vishalsharma.financedashboardbackend.entity.User;
import com.vishalsharma.financedashboardbackend.enums.Role;
import com.vishalsharma.financedashboardbackend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(ApplicationArguments args) {
        if (!userRepository.existsByRole(Role.ADMIN)) {
            User admin = User.builder()
                    .username("superadmin")
                    .email("admin@finance.com")
                    .password(passwordEncoder.encode("Admin@1234"))
                    .role(Role.ADMIN)
                    .active(true)
                    .build();

            userRepository.save(admin);
            log.info("========================================");
            log.info("Default ADMIN created successfully");
            log.info("Email   : admin@finance.com");
            log.info("Password: Admin@1234");
            log.info("PLEASE CHANGE THIS PASSWORD AFTER LOGIN");
            log.info("========================================");
        } else {
            log.info("Admin account already exists — skipping seeder");
        }
    }
}