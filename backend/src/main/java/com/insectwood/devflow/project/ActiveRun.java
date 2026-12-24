package com.insectwood.devflow.project;

import java.time.Instant;
import java.util.UUID;

/** The active-run mark of a project (DES-FLW-001). */
public record ActiveRun(UUID runId, Instant expiresAt) {
}
