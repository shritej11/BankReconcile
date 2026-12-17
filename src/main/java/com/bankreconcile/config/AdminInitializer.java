package com.bankreconcile.config;

import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.*;

import org.springframework.security.crypto.password.PasswordEncoder;

import com.bankreconcile.model.User;
import com.bankreconcile.enums.Role;
import com.bankreconcile.repository.UserRepository;

@Configuration
public class AdminInitializer {

    @Bean
    public CommandLineRunner initializeAdmin(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,

            @Value("${app.admin.username}")
            String username,

            @Value("${app.admin.password}")
            String password) {

        return args -> {

            if (password.isBlank()) {
                return;
            }

            if (password.length() < 8 ||
                password.getBytes(StandardCharsets.UTF_8)
                        .length > 72) {

                throw new IllegalStateException(
                        "Invalid initial admin password");
            }

            if (!userRepository.existsByUsername(username)) {

                User admin = new User(
                        username,
                        passwordEncoder.encode(password),
                        Role.ADMIN
                );

                userRepository.save(admin);
            }
        };
    }
}