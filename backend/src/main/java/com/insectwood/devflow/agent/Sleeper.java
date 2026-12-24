package com.insectwood.devflow.agent;

import java.time.Duration;

/** The wait before a retry, replaced in tests so that they never wait. */
public interface Sleeper {

    void sleep(Duration duration);
}
