package com.insectwood.devflow.requirement;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** The cap is provisional (DQ-010), so it is a setting. */
@ConfigurationProperties("app.requirement")
public record RequirementProperties(@DefaultValue("30") int maxPerProject) {
}
