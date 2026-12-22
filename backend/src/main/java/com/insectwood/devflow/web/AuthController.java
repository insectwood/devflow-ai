package com.insectwood.devflow.web;

import java.time.Duration;

import com.insectwood.devflow.auth.AuthProperties;
import com.insectwood.devflow.auth.AuthService;
import com.insectwood.devflow.auth.TokenService;
import com.insectwood.devflow.auth.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** DES-API-001 to 003 (REQ-001). */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final TokenService tokenService;
    private final AuthProperties properties;

    AuthController(AuthService authService, TokenService tokenService, AuthProperties properties) {
        this.authService = authService;
        this.tokenService = tokenService;
        this.properties = properties;
    }

    record SignupRequest(String loginId, String password, String displayName) {

        @Override
        public String toString() {
            return "SignupRequest[hidden]";
        }
    }

    record LoginRequest(@NotBlank String loginId, @NotBlank String password) {

        @Override
        public String toString() {
            return "LoginRequest[hidden]";
        }
    }

    record UserResponse(String id, String loginId, String displayName) {

        static UserResponse from(User user) {
            return new UserResponse(user.getId().toString(), user.getLoginId(), user.getDisplayName());
        }
    }

    @PostMapping(path = "/signup", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<UserResponse> signUp(@RequestBody SignupRequest request) {
        User user = authService.signUp(request.loginId(), request.password(), request.displayName());
        return ResponseEntity.status(HttpStatus.CREATED).body(UserResponse.from(user));
    }

    @PostMapping(path = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<UserResponse> login(@Valid @RequestBody LoginRequest request) {
        User user = authService.authenticate(request.loginId(), request.password());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie(tokenService.issue(user.getId()), properties.tokenTtl()))
                .body(UserResponse.from(user));
    }

    /** Only deletes the cookie; the token itself stays valid until it expires. */
    @PostMapping("/logout")
    ResponseEntity<Void> logout() {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO))
                .build();
    }

    private String cookie(String value, Duration maxAge) {
        return ResponseCookie.from(JwtCookieFilter.COOKIE_NAME, value)
                .httpOnly(true)
                .secure(properties.cookieSecure())
                .sameSite("Strict")
                .path("/")
                .maxAge(maxAge)
                .build()
                .toString();
    }
}
