package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.ServletRequestPathUtils;

/** REQ-002: an API added later must not skip the access check (TC-028). */
class AccessCoverageTests extends ApiTestSupport {

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mapping;

    @Test
    void tc028_everyApiWithAnIdInItsUrlPassesTheAccessInterceptor() throws Exception {
        List<String> checked = new ArrayList<>();
        List<String> unprotected = new ArrayList<>();
        for (RequestMappingInfo info : mapping.getHandlerMethods().keySet()) {
            for (String pattern : info.getPatternValues()) {
                if (!pattern.startsWith("/api/") || !pattern.contains("{")) {
                    continue;
                }
                for (var method : info.getMethodsCondition().getMethods()) {
                    String endpoint = method + " " + pattern;
                    checked.add(endpoint);
                    if (!hasAccessCheck(method.name(), pattern.replaceAll("\\{[^}]+}", UUID.randomUUID().toString()))) {
                        unprotected.add(endpoint);
                    }
                }
                assertThat(info.getMethodsCondition().getMethods()).as(pattern).isNotEmpty();
            }
        }

        // Guards against passing because nothing was collected
        assertThat(checked).contains("GET /api/projects/{projectId}", "PUT /api/requirements/{requirementId}",
                "DELETE /api/requirements/{requirementId}",
                "GET /api/projects/{projectId}/agent-runs", "GET /api/agent-runs/{runId}",
                "GET /api/analysis-runs/{runId}", "POST /api/analysis-runs/{runId}/adoptions",
                "GET /api/deliverables/{deliverableId}", "POST /api/deliverables/{deliverableId}/submit",
                "POST /api/deliverables/{deliverableId}/approve", "POST /api/deliverables/{deliverableId}/reject",
                "GET /api/deliverables/{deliverableId}/approval-records",
                "POST /api/projects/{projectId}/design-runs", "GET /api/designs/{designId}",
                "GET /api/designs/{designId}/traceability");
        assertThat(unprotected).isEmpty();
    }

    private boolean hasAccessCheck(String method, String path) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        ServletRequestPathUtils.parseAndCache(request);
        HandlerExecutionChain chain = mapping.getHandler(request);
        assertThat(chain).as("%s %s", method, path).isNotNull();
        return chain.getInterceptorList().stream()
                .anyMatch(i -> i.getClass().getSimpleName().equals("ProjectAccessInterceptor"));
    }
}
