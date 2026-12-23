package com.insectwood.devflow.web;

import java.util.List;
import java.util.UUID;

import com.insectwood.devflow.requirement.RequirementService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** DES-API-016 to 019 (REQ-004). */
@RestController
public class RequirementController {

    private final RequirementService requirements;

    RequirementController(RequirementService requirements) {
        this.requirements = requirements;
    }

    record RequirementRequest(String title, String category, String originalText) {
    }

    @GetMapping("/api/projects/{projectId}/requirements")
    List<RequirementService.Item> list(@AuthenticationPrincipal UUID userId, @PathVariable UUID projectId) {
        return requirements.list(projectId, userId);
    }

    @PostMapping("/api/projects/{projectId}/requirements")
    ResponseEntity<RequirementService.Item> create(@AuthenticationPrincipal UUID userId,
            @PathVariable UUID projectId, @RequestBody RequirementRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(requirements.create(projectId, userId,
                request.title(), request.category(), request.originalText()));
    }

    @PutMapping("/api/requirements/{requirementId}")
    RequirementService.Item update(@AuthenticationPrincipal UUID userId, @PathVariable UUID requirementId,
            @RequestBody RequirementRequest request) {
        return requirements.update(requirementId, userId, request.title(), request.category(),
                request.originalText());
    }

    @DeleteMapping("/api/requirements/{requirementId}")
    ResponseEntity<Void> delete(@AuthenticationPrincipal UUID userId, @PathVariable UUID requirementId) {
        requirements.delete(requirementId, userId);
        return ResponseEntity.noContent().build();
    }
}
