package com.insectwood.devflow.web;

import com.insectwood.devflow.audit.AgentRunQueryService;
import com.insectwood.devflow.project.ProjectAccess;
import com.insectwood.devflow.requirement.RequirementService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class WebConfig implements WebMvcConfigurer {

    private final ProjectAccess access;

    private final RequirementService requirements;

    private final AgentRunQueryService agentRuns;

    WebConfig(ProjectAccess access, RequirementService requirements, AgentRunQueryService agentRuns) {
        this.agentRuns = agentRuns;
        this.access = access;
        this.requirements = requirements;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new ProjectAccessInterceptor(access, requirements, agentRuns))
                .addPathPatterns(ProjectAccessInterceptor.PROJECT_PATTERN,
                        ProjectAccessInterceptor.REQUIREMENT_PATTERN,
                        ProjectAccessInterceptor.AGENT_RUN_PATTERN);
    }
}
