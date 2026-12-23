package com.insectwood.devflow.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** TC-038: startup without a key, the fake mode and an unknown mode (NFR-005). */
class LlmConfigTests {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(LlmConfig.class)
            .withPropertyValues("app.llm.base-url=http://127.0.0.1:9", "app.llm.model=claude-sonnet-5-6",
                    "app.llm.effort=medium");

    private static final LlmRequest REQUEST =
            new LlmRequest("echo", "system", "input", 100, Duration.ofSeconds(1));

    @Test
    void tc038_startsWithoutAKeyAndReportsItIsNotConfigured() {
        runner.withPropertyValues("app.llm.mode=anthropic", "app.llm.api-key=").run(context -> {
            LlmClient client = context.getBean(LlmClient.class);
            assertThat(client.isConfigured()).isFalse();
            assertThat(client.model()).isEqualTo("claude-sonnet-5-6");
            assertThatThrownBy(() -> client.complete(REQUEST)).isInstanceOf(IllegalStateException.class);
        });
    }

    @Test
    void tc038_fakeModeAnswersWithoutAKey() {
        runner.withPropertyValues("app.llm.mode=fake").withBean(FakeResponder.class, LlmConfigTests::echo)
                .run(context -> {
                    LlmClient client = context.getBean(LlmClient.class);
                    assertThat(client.isConfigured()).isTrue();
                    assertThat(client.model()).isEqualTo("fake");
                    assertThat(client.complete(REQUEST).text()).isEqualTo("echo: input");
                });
    }

    @Test
    void tc038_anUnknownModeStopsStartup() {
        runner.withPropertyValues("app.llm.mode=mock").run(context -> assertThat(context).hasFailed());
    }

    private static FakeResponder echo() {
        return new FakeResponder() {
            @Override
            public String agentType() {
                return "echo";
            }

            @Override
            public String respond(LlmRequest request) {
                return "echo: " + request.user();
            }
        };
    }
}
