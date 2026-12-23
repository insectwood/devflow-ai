package com.insectwood.devflow.web;

import java.util.List;
import java.util.stream.IntStream;

import com.insectwood.devflow.project.ProjectRole;

record StepResponse(int stepNo, ProjectRole requiredRole) {

    static List<StepResponse> from(List<ProjectRole> steps) {
        return IntStream.range(0, steps.size())
                .mapToObj(i -> new StepResponse(i + 1, steps.get(i)))
                .toList();
    }
}
