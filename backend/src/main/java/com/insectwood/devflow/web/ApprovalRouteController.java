package com.insectwood.devflow.web;

import java.util.List;
import java.util.UUID;

import com.insectwood.devflow.project.ApprovalRouteService;
import com.insectwood.devflow.project.DeliverableType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** DES-API-013 and 014 (REQ-014). */
@RestController
@RequestMapping("/api/projects/{projectId}/approval-routes")
public class ApprovalRouteController {

    private final ApprovalRouteService routes;

    ApprovalRouteController(ApprovalRouteService routes) {
        this.routes = routes;
    }

    record RouteRequest(List<String> steps) {
    }

    record RouteResponse(DeliverableType deliverableType, List<StepResponse> steps) {

        static RouteResponse from(ApprovalRouteService.Route route) {
            return new RouteResponse(route.type(), StepResponse.from(route.steps()));
        }
    }

    @GetMapping
    List<RouteResponse> list(@AuthenticationPrincipal UUID userId, @PathVariable UUID projectId) {
        return routes.list(projectId, userId).stream().map(RouteResponse::from).toList();
    }

    @PutMapping("/{type}")
    RouteResponse replace(@AuthenticationPrincipal UUID userId, @PathVariable UUID projectId,
            @PathVariable DeliverableType type, @RequestBody RouteRequest request) {
        return RouteResponse.from(routes.replace(projectId, userId, type, request.steps()));
    }
}
