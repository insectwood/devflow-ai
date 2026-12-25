package com.insectwood.devflow.web;

import java.util.UUID;

import com.insectwood.devflow.agent.analysis.AnalysisService;
import com.insectwood.devflow.agent.design.DesignService;
import com.insectwood.devflow.audit.AgentRunQueryService;
import com.insectwood.devflow.project.ProjectAccess;
import com.insectwood.devflow.requirement.RequirementService;
import com.insectwood.devflow.workflow.ApprovalQueryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.server.PathContainer;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.util.ServletRequestPathUtils;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

/**
 * Runs the access check before the body and the other path variables are read, so that the answer to
 * a user without access never depends on the input. It only extracts the values; ProjectAccess decides.
 */
class ProjectAccessInterceptor implements HandlerInterceptor {

    static final String PROJECT_PATTERN = "/api/projects/{projectId}/{*rest}";
    static final String REQUIREMENT_PATTERN = "/api/requirements/{requirementId}/{*rest}";
    static final String AGENT_RUN_PATTERN = "/api/agent-runs/{runId}/{*rest}";
    static final String ANALYSIS_PATTERN = "/api/analysis-runs/{runId}/{*rest}";

    static final String DELIVERABLE_PATTERN = "/api/deliverables/{deliverableId}/{*rest}";
    static final String DESIGN_PATTERN = "/api/designs/{designId}/{*rest}";

    private static final PathPattern DESIGN_PATH = PathPatternParser.defaultInstance.parse(DESIGN_PATTERN);

    private static final PathPattern DELIVERABLE_PATH =
            PathPatternParser.defaultInstance.parse(DELIVERABLE_PATTERN);
    private static final PathPattern APPROVE_PATH =
            PathPatternParser.defaultInstance.parse("/api/deliverables/{deliverableId}/approve");
    private static final PathPattern REJECT_PATH =
            PathPatternParser.defaultInstance.parse("/api/deliverables/{deliverableId}/reject");
    private static final PathPattern PROJECT_PATH = PathPatternParser.defaultInstance.parse(PROJECT_PATTERN);
    private static final PathPattern REQUIREMENT_PATH =
            PathPatternParser.defaultInstance.parse(REQUIREMENT_PATTERN);
    private static final PathPattern AGENT_RUN_PATH = PathPatternParser.defaultInstance.parse(AGENT_RUN_PATTERN);
    private static final PathPattern ANALYSIS_PATH = PathPatternParser.defaultInstance.parse(ANALYSIS_PATTERN);

    private final ProjectAccess access;
    private final RequirementService requirements;

    private final AgentRunQueryService agentRuns;

    private final AnalysisService analyses;

    private final ApprovalQueryService deliverables;

    private final DesignService designs;

    ProjectAccessInterceptor(ProjectAccess access, RequirementService requirements, AgentRunQueryService agentRuns,
            AnalysisService analyses, ApprovalQueryService deliverables, DesignService designs) {
        this.designs = designs;
        this.deliverables = deliverables;
        this.analyses = analyses;
        this.agentRuns = agentRuns;
        this.access = access;
        this.requirements = requirements;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        PathContainer path = ServletRequestPathUtils.getParsedRequestPath(request).pathWithinApplication();
        UUID userId = (UUID) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        var project = PROJECT_PATH.matchAndExtract(path);
        if (project != null) {
            access.checkRequest(project.getUriVariables().get("projectId"), userId, request.getMethod());
            return true;
        }
        var agentRun = AGENT_RUN_PATH.matchAndExtract(path);
        if (agentRun != null) {
            access.checkRequest(agentRuns.findProjectId(agentRun.getUriVariables().get("runId")),
                    userId, request.getMethod());
            return true;
        }
        var analysis = ANALYSIS_PATH.matchAndExtract(path);
        if (analysis != null) {
            access.checkRequest(analyses.findProjectId(analysis.getUriVariables().get("runId")),
                    userId, request.getMethod());
            return true;
        }
        var deliverable = DELIVERABLE_PATH.matchAndExtract(path);
        if (deliverable != null) {
            var projectId = deliverables.findProjectId(deliverable.getUriVariables().get("deliverableId"));
            if ("POST".equals(request.getMethod()) && (APPROVE_PATH.matches(path) || REJECT_PATH.matches(path))) {
                access.checkApprovalRequest(projectId, userId);
            } else {
                access.checkRequest(projectId, userId, request.getMethod());
            }
            return true;
        }
        var design = DESIGN_PATH.matchAndExtract(path);
        if (design != null) {
            access.checkRequest(designs.findProjectId(design.getUriVariables().get("designId")),
                    userId, request.getMethod());
            return true;
        }
        var requirement = REQUIREMENT_PATH.matchAndExtract(path);
        if (requirement == null) {
            throw new IllegalStateException("Interceptor applied to a path it cannot read");
        }
        access.checkRequest(requirements.findProjectId(requirement.getUriVariables().get("requirementId")),
                userId, request.getMethod());
        return true;
    }
}
