package com.insectwood.devflow.project;

import static com.insectwood.devflow.common.InvalidFieldsException.field;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import com.insectwood.devflow.common.InvalidFieldsException;
import com.insectwood.devflow.project.ProjectException.Reason;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** DES-API-013 and 014 (REQ-014). */
@Service
public class ApprovalRouteService {

    private static final List<ProjectRole> DEFAULT_STEPS =
            List.of(ProjectRole.PM, ProjectRole.PMO, ProjectRole.CUSTOMER);
    private static final int MAX_STEPS = 3;

    public record Route(DeliverableType type, List<ProjectRole> steps) {
    }

    private final ApprovalRouteRepository routes;
    private final ApprovalRouteStepRepository steps;
    private final ApprovalRouteChangeRepository changes;
    private final ProjectAccess access;
    private final DeliverableStatusPort deliverables;

    ApprovalRouteService(ApprovalRouteRepository routes, ApprovalRouteStepRepository steps,
            ApprovalRouteChangeRepository changes, ProjectAccess access, DeliverableStatusPort deliverables) {
        this.routes = routes;
        this.steps = steps;
        this.changes = changes;
        this.access = access;
        this.deliverables = deliverables;
    }

    @Transactional(readOnly = true)
    public List<Route> list(UUID projectId, UUID userId) {
        access.requireMember(projectId, userId);
        return Arrays.stream(DeliverableType.values())
                .map(type -> new Route(type, steps(projectId, type)))
                .toList();
    }

    /** Replaces the whole route. An unchanged route leaves no history. */
    @Transactional
    public Route replace(UUID projectId, UUID actorId, DeliverableType type, List<String> requested) {
        access.lockForChange(projectId, actorId);
        List<ProjectRole> after = validate(requested);
        if (deliverables.findPhases(projectId).stream()
                .anyMatch(phase -> phase.type() == type && phase.status() == DeliverableStatus.IN_REVIEW)) {
            throw new ProjectException(Reason.ROUTE_LOCKED);
        }
        UUID routeId = routeId(projectId, type);
        List<ProjectRole> before = stepRoles(routeId);
        if (!before.equals(after)) {
            steps.deleteByRoute(routeId);
            insertSteps(routeId, after);
            changes.save(new ApprovalRouteChange(routeId, actorId, before, after));
        }
        return new Route(type, after);
    }

    void createDefaults(UUID projectId) {
        for (DeliverableType type : DeliverableType.values()) {
            ApprovalRoute route = routes.save(new ApprovalRoute(projectId, type));
            insertSteps(route.getId(), DEFAULT_STEPS);
        }
    }

    /** The route of one phase, for a caller that has already checked the access. */
    public List<ProjectRole> steps(UUID projectId, DeliverableType type) {
        return stepRoles(routeId(projectId, type));
    }

    private UUID routeId(UUID projectId, DeliverableType type) {
        return routes.findByProjectIdAndDeliverableType(projectId, type).orElseThrow().getId();
    }

    private List<ProjectRole> stepRoles(UUID routeId) {
        return steps.findByRoute(routeId).stream().map(ApprovalRouteStep::getRequiredRole).toList();
    }

    private void insertSteps(UUID routeId, List<ProjectRole> roles) {
        for (int i = 0; i < roles.size(); i++) {
            steps.save(new ApprovalRouteStep(routeId, i + 1, roles.get(i)));
        }
    }

    /** One to three steps of PM, PMO or CUSTOMER; a role may repeat. */
    private static List<ProjectRole> validate(List<String> requested) {
        List<ProjectRole> roles = new ArrayList<>();
        if (requested != null && !requested.isEmpty() && requested.size() <= MAX_STEPS) {
            for (String name : requested) {
                DEFAULT_STEPS.stream().filter(role -> role.name().equals(name)).findFirst().ifPresent(roles::add);
            }
        }
        if (roles.isEmpty() || roles.size() != requested.size()) {
            throw new InvalidFieldsException(List.of(field("steps")));
        }
        return roles;
    }
}
