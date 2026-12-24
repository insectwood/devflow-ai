package com.insectwood.devflow.web;

import java.util.List;
import java.util.UUID;

import com.insectwood.devflow.audit.AgentRunQueryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** DES-API-034 and 035 (REQ-011). */
@RestController
public class AgentRunController {

    private final AgentRunQueryService agentRuns;

    AgentRunController(AgentRunQueryService agentRuns) {
        this.agentRuns = agentRuns;
    }

    @GetMapping("/api/projects/{projectId}/agent-runs")
    List<AgentRunQueryService.Summary> list(@AuthenticationPrincipal UUID userId, @PathVariable UUID projectId) {
        return agentRuns.list(projectId, userId);
    }

    @GetMapping("/api/agent-runs/{runId}")
    AgentRunQueryService.Detail get(@AuthenticationPrincipal UUID userId, @PathVariable UUID runId) {
        return agentRuns.get(runId, userId);
    }
}
