package com.example.ecommerce.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.mail.MailProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.util.StringUtils;

import java.util.Properties;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "app.notification.email-enabled", havingValue = "true")
@EnableConfigurationProperties(MailProperties.class)
public class SmtpConfiguration {
    @Bean
    JavaMailSender smtpMailSender(MailProperties mail, Environment environment) {
        require(mail.getHost(), "MAIL_HOST");
        String from = environment.getProperty("app.notification.from");
        require(from, "MAIL_FROM");
        boolean localDemo = environment.acceptsProfiles(org.springframework.core.env.Profiles.of("demo"))
                && !Boolean.parseBoolean(mail.getProperties().get("mail.smtp.auth"));
        if (!localDemo) {
            require(mail.getUsername(), "MAIL_USERNAME");
            require(mail.getPassword(), "MAIL_PASSWORD");
            if (!mail.getUsername().equals(from)) {
                throw new IllegalStateException("MAIL_FROM must match MAIL_USERNAME");
            }
            requireTrue(mail, "mail.smtp.auth", "MAIL_SMTP_AUTH");
            requireTrue(mail, "mail.smtp.starttls.enable", "MAIL_SMTP_STARTTLS");
            requireTrue(mail, "mail.smtp.starttls.required", "MAIL_SMTP_STARTTLS_REQUIRED");
        }
        if (mail.getPort() == null || mail.getPort() < 1 || mail.getPort() > 65535) {
            throw new IllegalStateException("MAIL_PORT must be between 1 and 65535");
        }

        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(mail.getHost());
        sender.setPort(mail.getPort());
        sender.setUsername(mail.getUsername());
        sender.setPassword(mail.getPassword());
        sender.setDefaultEncoding("UTF-8");
        Properties properties = new Properties();
        properties.putAll(mail.getProperties());
        properties.setProperty("mail.debug", "false");
        properties.setProperty("mail.smtp.ssl.checkserveridentity", "true");
        sender.setJavaMailProperties(properties);
        return sender;
    }

    private static void require(String value, String name) {
        if (!StringUtils.hasText(value)) throw new IllegalStateException(name + " is required when MAIL_ENABLED=true");
    }

    private static void requireTrue(MailProperties mail, String property, String name) {
        if (!Boolean.parseBoolean(mail.getProperties().get(property))) {
            throw new IllegalStateException(name + " must be true when MAIL_ENABLED=true");
        }
    }
}
