package com.insectwood.devflow.web;

import com.insectwood.devflow.project.ProjectAccess;
import com.insectwood.devflow.requirement.RequirementService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class WebConfig implements WebMvcConfigurer {

    private final ProjectAccess access;

    private final RequirementService requirements;

    WebConfig(ProjectAccess access, RequirementService requirements) {
        this.access = access;
        this.requirements = requirements;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new ProjectAccessInterceptor(access, requirements))
                .addPathPatterns(ProjectAccessInterceptor.PROJECT_PATTERN,
                        ProjectAccessInterceptor.REQUIREMENT_PATTERN);
    }
}
