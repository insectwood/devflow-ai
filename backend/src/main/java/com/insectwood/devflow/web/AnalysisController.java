package com.insectwood.devflow.web;

import java.util.List;
import java.util.UUID;

import com.insectwood.devflow.agent.analysis.AnalysisService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** DES-API-020 to 023 (REQ-005, REQ-006). */
@RestController
public class AnalysisController {

    private final AnalysisService analyses;

    AnalysisController(AnalysisService analyses) {
        this.analyses = analyses;
    }

    record AdoptionRequest(List<AnalysisService.Selection> selections) {
    }

    @PostMapping("/api/projects/{projectId}/analysis-runs")
    ResponseEntity<AnalysisService.Detail> run(@AuthenticationPrincipal UUID userId, @PathVariable UUID projectId) {
        UUID runId = analyses.run(projectId, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(analyses.get(runId, userId));
    }

    @GetMapping("/api/projects/{projectId}/analysis-runs")
    List<AnalysisService.Summary> list(@AuthenticationPrincipal UUID userId, @PathVariable UUID projectId) {
        return analyses.list(projectId, userId);
    }

    @GetMapping("/api/analysis-runs/{runId}")
    AnalysisService.Detail get(@AuthenticationPrincipal UUID userId, @PathVariable UUID runId) {
        return analyses.get(runId, userId);
    }

    @PostMapping("/api/analysis-runs/{runId}/adoptions")
    AnalysisService.Detail adopt(@AuthenticationPrincipal UUID userId, @PathVariable UUID runId,
            @RequestBody AdoptionRequest request) {
        return analyses.adopt(runId, userId, request.selections());
    }
}
