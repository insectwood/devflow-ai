package com.insectwood.devflow.agent;

import java.util.List;

import com.insectwood.devflow.project.ProjectRole;

/** Why an earlier phase is not passed, and the approval steps still missing (REQ-009). */
public record GateViolation(String reason, List<ProjectRole> remainingSteps) {
}
