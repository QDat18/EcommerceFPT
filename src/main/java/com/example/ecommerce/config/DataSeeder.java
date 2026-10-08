package com.example.ecommerce.config;

import com.example.ecommerce.entity.Customer;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.enums.Role;
import com.example.ecommerce.repository.CustomerRepository;
import com.example.ecommerce.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("demo")
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.demo.admin-password:}")
    private String adminPassword;

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        if (!userRepository.existsByUsername("admin")) {
            if (adminPassword == null || adminPassword.isBlank()) {
                throw new IllegalStateException("DEMO_ADMIN_PASSWORD must be configured to seed the demo admin");
            }
            User adminUser = User.builder()
                    .username("admin")
                    .password(passwordEncoder.encode(adminPassword))
                    .role(Role.ADMIN)
                    .build();
            userRepository.save(adminUser);

            Customer adminCustomer = Customer.builder()
                    .name("System Admin")
                    .email("admin@ecommerce.local")
                    .status("ACTIVE")
                    .user(adminUser)
                    .build();
            customerRepository.save(adminCustomer);
        }
    }
}
