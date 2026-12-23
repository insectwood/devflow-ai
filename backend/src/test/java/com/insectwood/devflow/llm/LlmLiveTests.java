package com.insectwood.devflow.llm;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** TC-040: one real call. Run with {@code ./gradlew liveTest}; not part of the build or CI. */
@Tag("live")
class LlmLiveTests {

    @Test
    void tc040_oneRealCallSucceedsAndReportsTheTokenRatio() {
        String apiKey = System.getenv("ANTHROPIC_API_KEY");
        assertThat(apiKey != null && !apiKey.isBlank()).as("ANTHROPIC_API_KEY is set").isTrue();
        AnthropicLlmClient client = new AnthropicLlmClient(new LlmProperties(LlmProperties.Mode.ANTHROPIC, apiKey,
                "https://api.anthropic.com", "claude-sonnet-5-6", "medium", 16_000, 80_000, 30,
                Duration.ofSeconds(120), Duration.ofSeconds(240)));
        // Fictional requirements of a fictional meeting room booking system
        String system = "あなたは業務システムのアナリストです。要求文ごとに要約を一行で返してください。";
        String user = """
                利用者は会議室の空き状況を日付ごとに確認できること。
                利用者は会議室を十五分単位で予約できること。
                同じ会議室の同じ時間帯に重複する予約は登録できないこと。
                予約者本人と管理者だけが予約を取り消せること。
                管理者は会議室の名称と定員を登録および変更できること。
                予約の開始三十分前に予約者へ通知メールを送ること。
                """;

        long start = System.nanoTime();
        LlmResponse response = client.complete(new LlmRequest("live", system, user, 16_000, Duration.ofSeconds(120)));
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

        int characters = system.length() + user.length();
        System.out.printf("TC-040: inputTokens=%d, inputCharacters=%d, tokensPerCharacter=%.3f, "
                        + "outputTokens=%d (includes thinking), outputCharacters=%d, elapsedMillis=%d%n",
                response.inputTokens(), characters, (double) response.inputTokens() / characters,
                response.outputTokens(), response.text().length(), elapsed.toMillis());
        assertThat(response.text()).isNotBlank();
        assertThat(response.inputTokens()).isPositive();
    }
}
