package com.stubserver.backend.config;

import org.common.db.config.ConfigLoader;
import org.common.db.config.EncryptDecrypt;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.PropertiesPropertySource;

import java.util.Properties;

/**
 * Bridges the common hibernate {@code config.properties} into Spring's
 * Environment so that ALL Java-Backend configuration (server.port, spring.mail.*,
 * app.*) lives in that single shared file instead of application.yml.
 *
 * <p>Runs before the application context is created and registers the loaded
 * properties as the highest-precedence property source. Spring then binds them
 * exactly as if they had come from application.yml — no changes are needed in
 * {@code AppProperties} or any consumer.
 *
 * <p>Any value wrapped as {@code ENC(...)} is decrypted with the same
 * {@link EncryptDecrypt} (RSA) used for the database password, so secrets such as
 * the JWT keys can be stored encrypted in config.properties rather than as
 * plaintext.
 */
public class CommonConfigEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Properties source = ConfigLoader.properties;   // the single config.properties (hibernate jar)
        if (source == null) {
            return;
        }

        Properties resolved = new Properties();
        for (String key : source.stringPropertyNames()) {
            resolved.put(key, decryptIfNeeded(source.getProperty(key)));
        }

        // addFirst => highest precedence; application.yml (now empty) cannot override it
        environment.getPropertySources()
                .addFirst(new PropertiesPropertySource("commonConfigProperties", resolved));
    }

    /** Decrypts values written as ENC(<rsa-base64>); leaves all other values untouched. */
    private static String decryptIfNeeded(String value) {
        if (value != null && value.startsWith("ENC(") && value.endsWith(")")) {
            String encrypted = value.substring(4, value.length() - 1);
            return EncryptDecrypt.decryptPassword(encrypted);
        }
        return value;
    }

    @Override
    public int getOrder() {
        // Run after Spring Boot has loaded application.yml so addFirst wins cleanly.
        return Ordered.LOWEST_PRECEDENCE;
    }
}
