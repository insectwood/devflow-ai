package com.insectwood.devflow.project;

import static com.insectwood.devflow.common.InvalidFieldsException.field;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.insectwood.devflow.auth.AuthService;
import com.insectwood.devflow.auth.User;
import com.insectwood.devflow.common.InvalidFieldsException;
import com.insectwood.devflow.common.TextRules;
import com.insectwood.devflow.project.ProjectException.Reason;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** DES-API-010 to 012 (REQ-002). */
@Service
public class MemberService {

    public record Member(UUID userId, String loginId, String displayName, Set<ProjectRole> roles) {
    }

    private final ProjectMemberRepository members;
    private final ProjectAccess access;
    private final DeliverableStatusPort deliverables;
    private final AuthService users;

    MemberService(ProjectMemberRepository members, ProjectAccess access, DeliverableStatusPort deliverables,
            AuthService users) {
        this.members = members;
        this.access = access;
        this.deliverables = deliverables;
        this.users = users;
    }

    /** In the order the users joined. */
    @Transactional(readOnly = true)
    public List<Member> list(UUID projectId, UUID userId) {
        access.requireMember(projectId, userId);
        Map<UUID, Set<ProjectRole>> roles = new LinkedHashMap<>();
        for (ProjectMember member : members.findByProject(projectId)) {
            roles.computeIfAbsent(member.getId().userId(), id -> EnumSet.noneOf(ProjectRole.class))
                    .add(member.getId().role());
        }
        Map<UUID, User> byId = users.findAllByIds(roles.keySet()).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        return roles.entrySet().stream()
                .map(entry -> member(byId.get(entry.getKey()), entry.getValue()))
                .toList();
    }

    /** The roles that at least one member holds, for a caller that has already checked the access. */
    @Transactional(readOnly = true)
    public Set<ProjectRole> assignedRoles(UUID projectId) {
        return members.findByProject(projectId).stream()
                .map(member -> member.getId().role())
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(ProjectRole.class)));
    }

    /** Allowed even during review, so that a missing approver can be added (DES-FLW-004). */
    @Transactional
    public Member addRole(UUID projectId, UUID actorId, String loginId, String role) {
        access.lockForChange(projectId, actorId);
        List<InvalidFieldsException.Violation> invalid = new ArrayList<>();
        Optional<User> user = loginId == null || TextRules.hasNul(loginId)
                ? Optional.empty()
                : users.findByLoginId(loginId);
        if (user.isEmpty()) {
            invalid.add(new InvalidFieldsException.Violation("login_id", "error.field.unknown_login_id"));
        }
        Optional<ProjectRole> parsed = parse(role);
        if (parsed.isEmpty()) {
            invalid.add(field("role"));
        }
        if (!invalid.isEmpty()) {
            throw new InvalidFieldsException(invalid);
        }
        UUID userId = user.get().getId();
        if (members.findRoles(projectId, userId).contains(parsed.get())) {
            throw new ProjectException(Reason.ROLE_ALREADY_ASSIGNED);
        }
        members.saveAndFlush(new ProjectMember(projectId, userId, parsed.get()));
        return member(user.get(), EnumSet.copyOf(members.findRoles(projectId, userId)));
    }

    @Transactional
    public void removeRole(UUID projectId, UUID actorId, UUID userId, ProjectRole role) {
        access.lockForChange(projectId, actorId);
        if (!members.findRoles(projectId, userId).contains(role)) {
            throw new ProjectException(Reason.NOT_FOUND);
        }
        if (role == ProjectRole.PM && members.countByRole(projectId, ProjectRole.PM) == 1) {
            throw new ProjectException(Reason.LAST_PM);
        }
        if (deliverables.findPhases(projectId).stream()
                .anyMatch(phase -> phase.status() == DeliverableStatus.IN_REVIEW)) {
            throw new ProjectException(Reason.DELIVERABLE_LOCKED);
        }
        members.deleteById(new ProjectMember.Key(projectId, userId, role));
    }

    private static Optional<ProjectRole> parse(String role) {
        for (ProjectRole value : ProjectRole.values()) {
            if (value.name().equals(role)) {
                return Optional.of(value);
            }
        }
        return Optional.empty();
    }

    private static Member member(User user, Set<ProjectRole> roles) {
        return new Member(user.getId(), user.getLoginId(), user.getDisplayName(), roles);
    }
}
