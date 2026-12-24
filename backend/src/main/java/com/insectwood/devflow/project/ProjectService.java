package com.insectwood.devflow.project;

import static com.insectwood.devflow.common.InvalidFieldsException.field;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.insectwood.devflow.common.InvalidFieldsException;
import com.insectwood.devflow.common.TextRules;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** DES-API-006 to 009 (REQ-003). */
@Service
public class ProjectService {

    private static final int NAME_MAX = 100;
    private static final int DESCRIPTION_MAX = 1000;

    public record Summary(UUID id, String name, String description, Set<ProjectRole> myRoles, Instant createdAt) {
    }

    public record PhaseProgress(DeliverableStatusPort.Phase phase, List<ProjectRole> steps) {
    }

    public record Detail(UUID id, String name, String description, Set<ProjectRole> myRoles,
            List<PhaseProgress> phases) {
    }

    private final ProjectRepository projects;
    private final ProjectMemberRepository members;
    private final ProjectAccess access;
    private final ApprovalRouteService routes;
    private final DeliverableStatusPort deliverables;
    private final Clock clock;

    ProjectService(ProjectRepository projects, ProjectMemberRepository members, ProjectAccess access,
            ApprovalRouteService routes, DeliverableStatusPort deliverables, Clock clock) {
        this.projects = projects;
        this.members = members;
        this.access = access;
        this.routes = routes;
        this.deliverables = deliverables;
        this.clock = clock;
    }

    /** Newest first, only the projects the user belongs to. */
    @Transactional(readOnly = true)
    public List<Summary> list(UUID userId) {
        Map<UUID, Set<ProjectRole>> roles = members.findByUser(userId).stream()
                .collect(Collectors.groupingBy(member -> member.getId().projectId(),
                        Collectors.mapping(member -> member.getId().role(),
                                Collectors.toCollection(() -> EnumSet.noneOf(ProjectRole.class)))));
        return projects.findAllById(roles.keySet()).stream()
                .sorted(Comparator.comparing(Project::getCreatedAt).thenComparing(Project::getId).reversed())
                .map(project -> summary(project, roles.get(project.getId())))
                .toList();
    }

    /** Project, creator's PM role, default routes and DRAFT deliverables: all or nothing. */
    @Transactional
    public Summary create(UUID userId, String name, String description) {
        Text text = validate(name, description);
        Project project = projects.save(new Project(text.name(), text.description(), userId));
        members.save(new ProjectMember(project.getId(), userId, ProjectRole.PM));
        routes.createDefaults(project.getId());
        deliverables.createInitial(project.getId());
        return summary(project, EnumSet.of(ProjectRole.PM));
    }

    @Transactional(readOnly = true)
    public Detail get(UUID projectId, UUID userId) {
        Set<ProjectRole> myRoles = access.requireMember(projectId, userId);
        Project project = projects.findById(projectId).orElseThrow();
        List<PhaseProgress> phases = deliverables.findPhases(projectId).stream()
                .map(phase -> new PhaseProgress(phase, routes.steps(projectId, phase.type())))
                .toList();
        return new Detail(project.getId(), project.getName(), project.getDescription(), myRoles, phases);
    }

    @Transactional
    public Summary update(UUID projectId, UUID userId, String name, String description) {
        access.lockForChange(projectId, userId);
        Text text = validate(name, description);
        Project project = projects.findById(projectId).orElseThrow();
        project.rename(text.name(), text.description());
        return summary(project, access.requireMember(projectId, userId));
    }

    /** An AI run blocks changes until it ends or expires (DES-FLW-001). */
    @Transactional(readOnly = true)
    public boolean hasActiveRun(UUID projectId) {
        return projects.hasActiveRun(projectId, clock.instant());
    }

    /** The run that holds the project now, empty when there is none or it has expired. */
    @Transactional(readOnly = true)
    public Optional<UUID> runningRunId(UUID projectId) {
        return projects.findActiveRun(projectId)
                .filter(run -> run.expiresAt().isAfter(clock.instant()))
                .map(ActiveRun::runId);
    }

    /** The mark as stored, expired or not. */
    @Transactional(readOnly = true)
    public Optional<ActiveRun> activeRun(UUID projectId) {
        return projects.findActiveRun(projectId);
    }

    /** Call only while holding the project lock. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void markRun(UUID projectId, UUID runId, Instant expiresAt) {
        projects.markRun(projectId, runId, expiresAt);
    }

    /** Removes the mark only if it is still this run's. Call only while holding the project lock. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void clearRun(UUID projectId, UUID runId) {
        projects.clearRun(projectId, runId);
    }

    private static Summary summary(Project project, Set<ProjectRole> myRoles) {
        return new Summary(project.getId(), project.getName(), project.getDescription(), myRoles,
                project.getCreatedAt());
    }

    private record Text(String name, String description) {
    }

    private static Text validate(String name, String description) {
        String cleanName = name == null ? "" : name.strip();
        String cleanDescription = description == null ? "" : description;
        List<InvalidFieldsException.Violation> invalid = new ArrayList<>();
        if (cleanName.isEmpty() || TextRules.length(cleanName) > NAME_MAX || TextRules.hasNul(cleanName)) {
            invalid.add(field("name"));
        }
        if (TextRules.length(cleanDescription) > DESCRIPTION_MAX || TextRules.hasNul(cleanDescription)) {
            invalid.add(field("description"));
        }
        if (!invalid.isEmpty()) {
            throw new InvalidFieldsException(invalid);
        }
        return new Text(cleanName, cleanDescription);
    }
}
