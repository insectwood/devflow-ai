package com.insectwood.devflow.web;

import com.insectwood.devflow.project.ProjectAccess;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class WebConfig implements WebMvcConfigurer {

    private final ProjectAccess access;

    WebConfig(ProjectAccess access) {
        this.access = access;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new ProjectAccessInterceptor(access))
                .addPathPatterns(ProjectAccessInterceptor.PATTERN);
    }
}
