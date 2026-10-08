package com.example.ecommerce.config;

import com.example.ecommerce.entity.User;
import com.example.ecommerce.repository.CustomerRepository;
import com.example.ecommerce.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DataSeederTest {
    private final UserRepository users = mock(UserRepository.class);
    private final CustomerRepository customers = mock(CustomerRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withUserConfiguration(DataSeeder.class)
            .withBean(UserRepository.class, () -> users)
            .withBean(CustomerRepository.class, () -> customers)
            .withBean(PasswordEncoder.class, () -> encoder);

    @Test
    void normalEnvironmentDoesNotRegisterAdminSeeder() {
        context.run(ctx -> assertThat(ctx).doesNotHaveBean(DataSeeder.class));
        verifyNoInteractions(users, customers, encoder);
    }

    @Test
    void demoAdminCannotBeCreatedWithoutConfiguredPassword() {
        context.withInitializer(ctx -> ctx.getEnvironment().setActiveProfiles("demo"))
                .run(ctx -> assertThrows(IllegalStateException.class, () -> ctx.getBean(DataSeeder.class).run()));
        verify(users, never()).save(any());
        verifyNoInteractions(customers, encoder);
    }

    @Test
    void demoAdminUsesConfiguredPasswordAndKeepsExistingAccountUntouched() {
        when(encoder.encode("test-only-password")).thenReturn("encoded");
        when(users.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        context.withInitializer(ctx -> ctx.getEnvironment().setActiveProfiles("demo"))
                .withPropertyValues("app.demo.admin-password=test-only-password")
                .run(ctx -> {
                    try {
                        ctx.getBean(DataSeeder.class).run();
                        when(users.existsByUsername("admin")).thenReturn(true);
                        ctx.getBean(DataSeeder.class).run();
                    } catch (Exception e) {
                        throw new AssertionError(e);
                    }
                });
        verify(encoder).encode("test-only-password");
        verify(users, times(1)).save(any());
        verify(customers, times(1)).save(any());
    }
}
