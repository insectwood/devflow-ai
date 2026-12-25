package com.insectwood.devflow.project;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.insectwood.devflow.project.ProjectException.Reason;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The only place that decides who may access a project (basic design 4.1, REQ-002).
 * Non-members get NOT_FOUND so that the project stays hidden; members without the role get FORBIDDEN.
 */
@Service
public class ProjectAccess {

    private static final Set<String> READ_METHODS = Set.of("GET", "HEAD", "OPTIONS");

    private final ProjectRepository projects;
    private final ProjectMemberRepository members;

    ProjectAccess(ProjectRepository projects, ProjectMemberRepository members) {
        this.projects = projects;
        this.members = members;
    }

    /** Default rule for every project URL: reading needs membership, anything else needs PM. */
    public void checkRequest(String projectId, UUID userId, String httpMethod) {
        UUID id;
        try {
            id = UUID.fromString(projectId);
        } catch (IllegalArgumentException e) {
            throw new ProjectException(Reason.NOT_FOUND);
        }
        checkRequest(Optional.of(id), userId, httpMethod);
    }

    /**
     * The same rule for a URL that names a resource instead of a project. The resource's module
     * supplies the project, empty when there is no such resource.
     */
    public void checkRequest(Optional<UUID> projectId, UUID userId, String httpMethod) {
        UUID id = projectId.orElseThrow(() -> new ProjectException(Reason.NOT_FOUND));
        if (READ_METHODS.contains(httpMethod)) {
            requireMember(id, userId);
        } else {
            requirePm(id, userId);
        }
    }

    /**
     * DES-API-027 and 028, the only exceptions to the default rule: PMO and the customer approve too, so
     * any role but VIEWER may send them. The role of the current step is checked after the lock.
     */
    public void checkApprovalRequest(Optional<UUID> projectId, UUID userId) {
        requireApprover(projectId.orElseThrow(() -> new ProjectException(Reason.NOT_FOUND)), userId);
    }

    private Set<ProjectRole> requireApprover(UUID projectId, UUID userId) {
        Set<ProjectRole> roles = requireMember(projectId, userId);
        if (roles.stream().allMatch(role -> role == ProjectRole.VIEWER)) {
            throw new ProjectException(Reason.FORBIDDEN);
        }
        return roles;
    }

    public void requireStepRole(Set<ProjectRole> roles, ProjectRole required) {
        if (!holdsStepRole(roles, required)) {
            throw new ProjectException(Reason.FORBIDDEN);
        }
    }

    public static boolean holdsStepRole(Set<ProjectRole> roles, ProjectRole required) {
        return roles.contains(required);
    }

    public static boolean maySubmit(Set<ProjectRole> roles) {
        return roles.contains(ProjectRole.PM);
    }

    public Set<ProjectRole> requireMember(UUID projectId, UUID userId) {
        List<ProjectRole> roles = members.findRoles(projectId, userId);
        if (roles.isEmpty()) {
            throw new ProjectException(Reason.NOT_FOUND);
        }
        return EnumSet.copyOf(roles);
    }

    public void requirePm(UUID projectId, UUID userId) {
        if (!maySubmit(requireMember(projectId, userId))) {
            throw new ProjectException(Reason.FORBIDDEN);
        }
    }

    /**
     * Locks the project row without a role check, for the system's own writes such as the end of an AI
     * run, which the requester may have lost the role to start by then.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lock(UUID projectId) {
        projects.lockById(projectId).orElseThrow(() -> new ProjectException(Reason.NOT_FOUND));
    }

    /**
     * Locks the project row and checks the PM role again, because it may have been removed while
     * waiting for the lock. Every change to a project starts here.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockForChange(UUID projectId, UUID userId) {
        projects.lockById(projectId).orElseThrow(() -> new ProjectException(Reason.NOT_FOUND));
        requirePm(projectId, userId);
    }

    /** {@link #lockForChange} for approval and rejection; returns the roles held after the lock. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Set<ProjectRole> lockForApproval(UUID projectId, UUID userId) {
        lock(projectId);
        return requireApprover(projectId, userId);
    }
}
