package com.insectwood.devflow.workflow;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import com.insectwood.devflow.project.DeliverableType;
import com.insectwood.devflow.project.MemberService;
import com.insectwood.devflow.project.ProjectRole;
import com.insectwood.devflow.requirement.RequirementService;
import com.insectwood.devflow.requirement.RequirementStatus;
import org.springframework.stereotype.Component;

/** The submission conditions (DES-FLW-003). Call only while holding the project lock. */
@Component
class SubmissionCheck {

    enum Condition {
        ROLE_WITHOUT_MEMBER, NO_REQUIREMENTS, NOT_ANALYZED, NO_ACCEPTANCE_CONDITIONS, NO_DESIGN_DOCUMENT
    }

    /** {@code targets} is empty for a condition that names nothing. */
    record Missing(Condition condition, List<String> targets) {
    }

    private final MemberService members;

    SubmissionCheck(MemberService members) {
        this.members = members;
    }

    /**
     * Returns every unmet condition at once.
     *
     * @param requirements the current requirements, ignored for the basic design
     */
    List<Missing> missing(Deliverable deliverable, List<ProjectRole> routeSteps,
            List<RequirementService.Item> requirements) {
        List<Missing> missing = new ArrayList<>();
        Set<ProjectRole> assigned = members.assignedRoles(deliverable.getProjectId());
        List<String> unfilled = routeSteps.stream()
                .distinct()
                .filter(role -> !assigned.contains(role))
                .map(ProjectRole::name)
                .toList();
        if (!unfilled.isEmpty()) {
            missing.add(new Missing(Condition.ROLE_WITHOUT_MEMBER, unfilled));
        }
        if (deliverable.getType() == DeliverableType.BASIC_DESIGN) {
            if (deliverable.getCurrentDesignDocumentId() == null) {
                missing.add(new Missing(Condition.NO_DESIGN_DOCUMENT, List.of()));
            }
        } else if (requirements.isEmpty()) {
            missing.add(new Missing(Condition.NO_REQUIREMENTS, List.of()));
        } else {
            add(missing, Condition.NOT_ANALYZED, requirements, r -> r.status() != RequirementStatus.ANALYZED);
            add(missing, Condition.NO_ACCEPTANCE_CONDITIONS, requirements, r -> r.acceptanceConditions().isEmpty());
        }
        return missing;
    }

    private static void add(List<Missing> missing, Condition condition, List<RequirementService.Item> requirements,
            Predicate<RequirementService.Item> unmet) {
        List<String> codes = requirements.stream().filter(unmet).map(RequirementService.Item::code).toList();
        if (!codes.isEmpty()) {
            missing.add(new Missing(condition, codes));
        }
    }
}
