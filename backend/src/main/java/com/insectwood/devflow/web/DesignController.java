package com.insectwood.devflow.web;

import java.util.List;
import java.util.UUID;

import com.insectwood.devflow.agent.design.DesignService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** DES-API-030, 032 and 033 (REQ-008, REQ-013). */
@RestController
public class DesignController {

    private final DesignService designs;

    DesignController(DesignService designs) {
        this.designs = designs;
    }

    record DesignRequest(String additionalInstructions) {
    }

    @PostMapping("/api/projects/{projectId}/design-runs")
    ResponseEntity<DesignService.Detail> generate(@AuthenticationPrincipal UUID userId,
            @PathVariable UUID projectId, @RequestBody(required = false) DesignRequest request) {
        UUID designId = designs.generate(projectId, userId,
                request == null ? null : request.additionalInstructions());
        return ResponseEntity.status(HttpStatus.CREATED).body(designs.get(designId, userId));
    }

    @GetMapping("/api/designs/{designId}")
    DesignService.Detail get(@AuthenticationPrincipal UUID userId, @PathVariable UUID designId) {
        return designs.get(designId, userId);
    }

    @GetMapping("/api/designs/{designId}/traceability")
    List<DesignService.TraceRow> traceability(@AuthenticationPrincipal UUID userId, @PathVariable UUID designId) {
        return designs.traceability(designId, userId);
    }
}
