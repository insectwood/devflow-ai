# ADR-0002: How to access the LLM

- Status: Accepted (2026-12-22)
- Date: 2026-12-22
- Updated: 2026-12-24, model and SDK version confirmed (approved on the Korean version, owner)
- Decision maker: owner

## Context
The Requirement Agent and the Design Agent call Anthropic's Sonnet family (requirements Q-001). The key evidence this project offers is that **we control validation, retries, run logs and cost caps ourselves** (REQ-011, REQ-012, NFR-003). The access method should make that control visible and should allow the model or library to be replaced later (multiple LLM providers in phase 3).

Facts checked (as of 2026-12-22):
- Spring AI's Anthropic module is built on the official Anthropic Java SDK.
- Spring AI 2.x assumes Spring Boot 4.x (2.0 for Boot 4.0/4.1, 2.1 for Boot 4.2). This project uses Spring Boot 4.2 (design document DQ-004), so Spring AI 2.1 would match. (Spring AI 1.1 targets Boot 3.4/3.5 and does not apply.)
- Spring AI 2.0 added self-correcting validation for structured output.
- LangChain4j also provides an Anthropic module (`langchain4j-anthropic`).
- The official Anthropic Java SDK (`com.anthropic:anthropic-java`) is currently at 3.x (3.26.0 in the official documentation's example). Version 3.0.0, with a breaking change for a new API version, was released on 2026-10-21.
- By default the SDK automatically retries connection errors, timeouts, 408, 409, 429 and 5xx up to 2 times.
- Schema conformance of structured outputs is guaranteed only on Claude 5.5 and earlier models; newer models may return output that does not match. Even on 5.5 and earlier, a refusal or reaching `max_tokens` can produce non-matching output.

## Decision
**Define our own `LlmClient` interface and implement it as a thin layer over the official Anthropic Java SDK.** Our orchestrator owns schema validation, retries, run logs and call caps. Spring AI and LangChain4j are not used in this MVP.

We **do not rely on** the SDK's structured output (strict) feature. Whether it is guaranteed depends on the model, and a schema cannot tell whether a requirement code actually exists, so our own validation is needed anyway. JSON schema validation uses `networknt/json-schema-validator` (writing our own would be costly, and this library can use the schema files as they are). Compatibility with the Jackson version in Boot 4.2 is checked in S4; if it does not work, this ADR is updated.

We use SDK 3.x, pinned to **3.27.0** (confirmed in S4, 2026-12-24). **The SDK's automatic retries are turned off (`maxRetries(0)`).** If left on, they multiply with our own retries: one run could send up to 9 requests, and the call counts and logs would no longer reflect reality.

## Alternatives considered
| Option | Pros | Cons |
|---|---|---|
| A. Spring AI | Fits Spring, provides structured output and self-correcting validation, simple configuration. Version matches Boot 4.2 (2.1) | Centred on convenience features: to show validation and retries as our own code, we would leave them unused and build an orchestrator separately, which reduces the benefit of the framework. The Boot version moves with each minor version |
| A'. Spring AI client + own orchestrator | The framework handles client configuration and SDK calls; we implement only the control logic | Response details such as `stop_reason` and token usage must be read through the framework's abstraction, and there is one more adapter layer |
| B. LangChain4j | Independent of the Spring version, rich features | More than this project needs, and the control logic is buried in the library |
| **C. Official SDK + own adapter (adopted)** | `stop_reason`, token usage and error types can be read directly and used for failure classification (design document FLW-001). Few dependencies, easy to explain | Schema validation and retry logic must be implemented. We judge the amount to be about the same as the requirements (REQ-011, REQ-012) demand anyway, but this has not been measured |

The basis is not technical superiority but the balance between this project's purpose (showing the control logic directly) and the size of the implementation. A or A' would also work.

## Consequences
- Token usage, retries, failure classes and validation errors are all recorded by our own code (REQ-011).
- The model name and `max_tokens` are configurable. The model is **`claude-sonnet-5-6`** (confirmed in S4, 2026-12-24; Q-001).
- The API key is handled only as a server environment variable (NFR-001).
- Unit tests replace `LlmClient` with a fake implementation and verify the orchestrator without LLM calls.
- To move to Spring AI or another provider later, add another implementation of `LlmClient`.
- Spring Boot 4.2 is covered by design document DQ-004, and the tech stack rationale by ADR-0004.

## Sources
- https://docs.spring.io/spring-ai/reference/2.0/api/chat/anthropic-chat.html (Anthropic module based on the official SDK)
- https://docs.spring.io/spring-ai/reference/2.0/getting-started.html (2.0.x for Boot 4.0.x/4.1.x)
- https://docs.spring.io/spring-ai/reference/upgrading/spring-ai-2-1.html (2.1 based on Boot 4.2)
- https://spring.io/blog/2026/11/20/spring-ai-2-1-0-GA-available-now/
- https://platform.claude.com/docs/en/cli-sdks-libraries/sdks/java (current version, automatic retries)
- https://github.com/anthropics/anthropic-sdk-java/releases/tag/v3.0.0
- https://platform.claude.com/docs/en/build-with-claude/structured-outputs (guarantees per model)

## Related IDs
REQ-005, REQ-008, REQ-011, REQ-012, NFR-001, NFR-003, NFR-004
