package com.insectwood.devflow.web;

import java.util.UUID;

import com.insectwood.devflow.auth.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** DES-API-004 (REQ-001). */
@RestController
public class MeController {

    private final AuthService authService;

    MeController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/api/me")
    ResponseEntity<Object> me(@AuthenticationPrincipal UUID userId) {
        return authService.findById(userId)
                .<ResponseEntity<Object>>map(user -> ResponseEntity.ok(AuthController.UserResponse.from(user)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(ErrorResponse.forStatus(HttpStatus.UNAUTHORIZED)));
    }
}
