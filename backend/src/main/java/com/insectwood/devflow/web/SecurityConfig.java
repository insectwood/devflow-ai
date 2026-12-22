package com.insectwood.devflow.web;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Skeleton security rules: only the static SPA is reachable, everything else is denied.
 * CSRF protection and security headers stay at the Spring Security defaults.
 * Authentication (DES-FLW-006) is added in S1.
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) {
        http.authorizeHttpRequests(requests -> requests
                .requestMatchers(HttpMethod.GET, "/", "/index.html", "/assets/**").permitAll()
                .anyRequest().denyAll());
        return http.build();
    }
}
