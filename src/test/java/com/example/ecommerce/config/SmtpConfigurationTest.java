package com.example.ecommerce.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.mail.MailProperties;
import org.springframework.mock.env.MockEnvironment;
import static org.assertj.core.api.Assertions.*;

class SmtpConfigurationTest {
    @Test void mailpitWithoutAuthenticationIsAllowedOnlyInDemo() {
        MailProperties properties = new MailProperties();
        properties.setHost("localhost");
        properties.setPort(1025);
        properties.getProperties().put("mail.smtp.auth", "false");
        MockEnvironment environment = new MockEnvironment().withProperty("app.notification.from", "shop@example.test");
        assertThatThrownBy(() -> new SmtpConfiguration().smtpMailSender(properties, environment))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("MAIL_USERNAME");
        environment.setActiveProfiles("demo");
        assertThat(new SmtpConfiguration().smtpMailSender(properties, environment)).isNotNull();
    }
}
