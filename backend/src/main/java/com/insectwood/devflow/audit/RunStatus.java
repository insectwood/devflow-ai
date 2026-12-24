package com.insectwood.devflow.audit;

/** How a run ended (DES-DB-015). A run without a result is running or was interrupted. */
public enum RunStatus {
    SUCCEEDED, FAILED, REJECTED_GATE, REJECTED_LIMIT, DISCARDED
}
