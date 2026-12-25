package com.insectwood.devflow.web;

import com.insectwood.devflow.auth.AuthProperties;
import com.insectwood.devflow.auth.TokenService;
import jakarta.servlet.DispatcherType;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/** Access rules and CSRF protection (DES-FLW-006). Security headers stay at the defaults. */
@Configuration
@EnableConfigurationProperties(AuthProperties.class)
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, TokenService tokenService,
            SecurityErrorHandler errorHandler) {
        PathPatternRequestMatcher.Builder path = PathPatternRequestMatcher.withDefaults();
        http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .logout(logout -> logout.disable())
                .requestCache(cache -> cache.disable())
                // Cookie "XSRF-TOKEN", header "X-XSRF-TOKEN"
                .csrf(csrf -> csrf.spa().ignoringRequestMatchers(
                        path.matcher(HttpMethod.POST, "/api/auth/signup"),
                        path.matcher(HttpMethod.POST, "/api/auth/login")))
                .addFilterBefore(new JwtCookieFilter(tokenService), AnonymousAuthenticationFilter.class)
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/", "/index.html", "/assets/**", "/login", "/projects/*",
                                "/projects/*/requirements", "/projects/*/agent-runs",
                                "/projects/*/deliverables/*", "/projects/*/design", "/projects/*/designs/*")
                        .permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/signup", "/api/auth/login").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().denyAll());
        return http.build();
    }
}
