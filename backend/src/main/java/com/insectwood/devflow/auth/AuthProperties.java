package com.insectwood.devflow.auth;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Authentication settings. Startup stops when the signing key is missing or too short (NFR-005).
 * The key is never included in messages or {@code toString()} (NFR-001).
 */
@ConfigurationProperties("app.auth")
public record AuthProperties(String jwtSecret, Duration tokenTtl, int passwordMinLength, boolean cookieSecure) {

    private static final int MIN_SECRET_BYTES = 32; // HS256 needs at least 256 bits

    public AuthProperties {
        if (jwtSecret == null || jwtSecret.getBytes(UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "JWT_SECRET is missing or shorter than " + MIN_SECRET_BYTES + " bytes. Set it in .env.");
        }
    }

    @Override
    public String toString() {
        return "AuthProperties[tokenTtl=" + tokenTtl + ", passwordMinLength=" + passwordMinLength
                + ", cookieSecure=" + cookieSecure + "]";
    }
}
