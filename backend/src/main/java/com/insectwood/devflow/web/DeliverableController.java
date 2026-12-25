package com.insectwood.devflow.web;

import java.util.List;
import java.util.UUID;

import com.insectwood.devflow.workflow.ApprovalQueryService;
import com.insectwood.devflow.workflow.ApprovalService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** DES-API-024 to 029 (REQ-007, REQ-009, REQ-010). */
@RestController
public class DeliverableController {

    private final ApprovalService approvals;
    private final ApprovalQueryService query;

    DeliverableController(ApprovalService approvals, ApprovalQueryService query) {
        this.approvals = approvals;
        this.query = query;
    }

    record SubmitRequest(Long rowVersion) {
    }

    record DecisionRequest(Long rowVersion, String comment) {
    }

    @GetMapping("/api/projects/{projectId}/deliverables")
    List<ApprovalQueryService.Summary> list(@AuthenticationPrincipal UUID userId, @PathVariable UUID projectId) {
        return query.list(projectId, userId);
    }

    @GetMapping("/api/deliverables/{deliverableId}")
    ApprovalQueryService.Detail get(@AuthenticationPrincipal UUID userId, @PathVariable UUID deliverableId) {
        return query.get(deliverableId, userId);
    }

    @PostMapping("/api/deliverables/{deliverableId}/submit")
    ApprovalQueryService.Detail submit(@AuthenticationPrincipal UUID userId, @PathVariable UUID deliverableId,
            @RequestBody SubmitRequest request) {
        return approvals.submit(deliverableId, userId, request.rowVersion());
    }

    @PostMapping("/api/deliverables/{deliverableId}/approve")
    ApprovalQueryService.Detail approve(@AuthenticationPrincipal UUID userId, @PathVariable UUID deliverableId,
            @RequestBody DecisionRequest request) {
        return approvals.approve(deliverableId, userId, request.rowVersion(), request.comment());
    }

    @PostMapping("/api/deliverables/{deliverableId}/reject")
    ApprovalQueryService.Detail reject(@AuthenticationPrincipal UUID userId, @PathVariable UUID deliverableId,
            @RequestBody DecisionRequest request) {
        return approvals.reject(deliverableId, userId, request.rowVersion(), request.comment());
    }

    @GetMapping("/api/deliverables/{deliverableId}/approval-records")
    List<ApprovalQueryService.HistoryEntry> history(@AuthenticationPrincipal UUID userId,
            @PathVariable UUID deliverableId) {
        return query.history(deliverableId, userId);
    }
}
