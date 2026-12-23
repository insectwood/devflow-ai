package com.insectwood.devflow.web;

import java.util.UUID;

import com.insectwood.devflow.project.ProjectAccess;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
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

    static final String PATTERN = "/api/projects/{projectId}/{*rest}";

    private static final PathPattern PATH = PathPatternParser.defaultInstance.parse(PATTERN);

    private final ProjectAccess access;

    ProjectAccessInterceptor(ProjectAccess access) {
        this.access = access;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        var match = PATH.matchAndExtract(ServletRequestPathUtils.getParsedRequestPath(request).pathWithinApplication());
        if (match == null) {
            throw new IllegalStateException("Interceptor applied to a path it cannot read");
        }
        UUID userId = (UUID) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        access.checkRequest(match.getUriVariables().get("projectId"), userId, request.getMethod());
        return true;
    }
}
