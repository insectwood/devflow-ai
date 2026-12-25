package com.insectwood.devflow.web;

import com.insectwood.devflow.agent.analysis.AnalysisService;
import com.insectwood.devflow.agent.design.DesignService;
import com.insectwood.devflow.audit.AgentRunQueryService;
import com.insectwood.devflow.project.ProjectAccess;
import com.insectwood.devflow.requirement.RequirementService;
import com.insectwood.devflow.workflow.ApprovalQueryService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class WebConfig implements WebMvcConfigurer {

    private final ProjectAccess access;

    private final RequirementService requirements;

    private final AgentRunQueryService agentRuns;

    private final AnalysisService analyses;

    private final ApprovalQueryService deliverables;

    private final DesignService designs;

    WebConfig(ProjectAccess access, RequirementService requirements, AgentRunQueryService agentRuns,
            AnalysisService analyses, ApprovalQueryService deliverables, DesignService designs) {
        this.designs = designs;
        this.deliverables = deliverables;
        this.analyses = analyses;
        this.agentRuns = agentRuns;
        this.access = access;
        this.requirements = requirements;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new ProjectAccessInterceptor(access, requirements, agentRuns, analyses, deliverables,
                        designs))
                .addPathPatterns(ProjectAccessInterceptor.PROJECT_PATTERN,
                        ProjectAccessInterceptor.REQUIREMENT_PATTERN,
                        ProjectAccessInterceptor.AGENT_RUN_PATTERN,
                        ProjectAccessInterceptor.ANALYSIS_PATTERN,
                        ProjectAccessInterceptor.DELIVERABLE_PATTERN,
                        ProjectAccessInterceptor.DESIGN_PATTERN);
    }
}
