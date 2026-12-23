package com.insectwood.devflow.web;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.insectwood.devflow.project.DeliverableStatus;
import com.insectwood.devflow.project.DeliverableType;
import com.insectwood.devflow.project.ProjectRole;
import com.insectwood.devflow.project.ProjectService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** DES-API-006 to 009 (REQ-003). */
@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projects;

    ProjectController(ProjectService projects) {
        this.projects = projects;
    }

    record ProjectRequest(String name, String description) {
    }

    record ProjectResponse(UUID id, String name, String description, Set<ProjectRole> myRoles, Instant createdAt) {

        static ProjectResponse from(ProjectService.Summary project) {
            return new ProjectResponse(project.id(), project.name(), project.description(), project.myRoles(),
                    project.createdAt());
        }
    }

    record PhaseResponse(DeliverableType type, DeliverableStatus status, Integer currentStep,
            List<StepResponse> steps) {
    }

    record DetailResponse(UUID id, String name, String description, Set<ProjectRole> myRoles,
            List<PhaseResponse> phases) {
    }

    @GetMapping
    List<ProjectResponse> list(@AuthenticationPrincipal UUID userId) {
        return projects.list(userId).stream().map(ProjectResponse::from).toList();
    }

    @PostMapping
    ResponseEntity<ProjectResponse> create(@AuthenticationPrincipal UUID userId, @RequestBody ProjectRequest request) {
        ProjectService.Summary created = projects.create(userId, request.name(), request.description());
        return ResponseEntity.status(HttpStatus.CREATED).body(ProjectResponse.from(created));
    }

    @GetMapping("/{projectId}")
    DetailResponse get(@AuthenticationPrincipal UUID userId, @PathVariable UUID projectId) {
        ProjectService.Detail detail = projects.get(projectId, userId);
        List<PhaseResponse> phases = detail.phases().stream()
                .map(p -> new PhaseResponse(p.phase().type(), p.phase().status(), p.phase().currentStep(),
                        StepResponse.from(p.steps())))
                .toList();
        return new DetailResponse(detail.id(), detail.name(), detail.description(), detail.myRoles(), phases);
    }

    @PutMapping("/{projectId}")
    ProjectResponse update(@AuthenticationPrincipal UUID userId, @PathVariable UUID projectId,
            @RequestBody ProjectRequest request) {
        return ProjectResponse.from(projects.update(projectId, userId, request.name(), request.description()));
    }
}
