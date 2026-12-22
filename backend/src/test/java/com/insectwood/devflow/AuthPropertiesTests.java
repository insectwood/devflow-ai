package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.PrintWriter;
import java.io.StringWriter;

import com.insectwood.devflow.auth.AuthProperties;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

/** TC-010 (NFR-005): a missing or short JWT_SECRET stops startup without revealing the value. */
class AuthPropertiesTests {

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(AuthProperties.class)
    static class Config {
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "short-secret-value", "31-bytes-long-secret-value-xxxx"})
    void tc010_startupFailsForMissingOrShortSecret(String secret) {
        new ApplicationContextRunner()
                .withUserConfiguration(Config.class)
                .withPropertyValues("app.auth.jwt-secret=" + secret)
                .run(context -> {
                    assertThat(context).hasFailed();
                    StringWriter trace = new StringWriter();
                    context.getStartupFailure().printStackTrace(new PrintWriter(trace));
                    assertThat(trace.toString()).contains("JWT_SECRET is missing or shorter than 32 bytes");
                    if (!secret.isEmpty()) {
                        assertThat(trace.toString()).doesNotContain(secret);
                    }
                });
    }
}
