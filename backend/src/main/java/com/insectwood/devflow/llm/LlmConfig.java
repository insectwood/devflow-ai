package com.insectwood.devflow.llm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(LlmProperties.class)
class LlmConfig {

    private static final Logger log = LoggerFactory.getLogger(LlmConfig.class);

    @Bean
    LlmClient llmClient(LlmProperties properties, ObjectProvider<FakeResponder> responders) {
        if (properties.mode() == LlmProperties.Mode.FAKE) {
            log.warn("LLM_MODE=fake: AI answers are fake and no request leaves the application");
            return new FakeLlmClient(responders.orderedStream().toList());
        }
        AnthropicLlmClient client = new AnthropicLlmClient(properties);
        if (!client.isConfigured()) {
            log.warn("ANTHROPIC_API_KEY is not set: AI runs are unavailable");
        }
        return client;
    }
}
