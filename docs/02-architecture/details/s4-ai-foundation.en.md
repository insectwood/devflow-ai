# S4 Detailed Design: AI Foundation

- Version: v1.2
- Status: Approved (2026-12-24, approver owner (insectwood))
- Translation: translated from the Korean version on 2026-12-28
- Covers: REQ-011, REQ-012, NFR-001 (log masking, API key), NFR-002 (execution log), NFR-003, NFR-005 (fake LLM, startup without a key)
- Basis: basic design v1.4 (2.3, DES-SCR-009, DES-API-034·035, DES-DB-013~015, 5.4, DES-FLW-001, sections 7~9), ADR-0002
- After approval, the English and Japanese content is recorded in the PR description. (Note added with the translation: this was not done; the translations were added to the repository instead.)

## 1. Scope
**Built**: LLM calls, run management (orchestrator), validation and retry, execution log and screen, call caps, fake LLM, log masking.
**Not built**: the requirement analysis Agent with its prompt and schema (S5), the design generation Agent (S7). In S4 the behaviour is checked with a **test Agent**, and the screen has no run button.

Because of the volume, it is split into two PRs.

| PR | Content | Tests |
|---|---|---|
| **S4-1** LLM calls | `llm` package, fake LLM, configuration, log masking, check of a real call | TC-035~040 |
| **S4-2** Run management | `agent` and `audit` packages, tables, caps, API, screen | TC-041~056 |

## 2. Overall flow
```
[Start] short transaction: lock project → check for a run in progress → record the run → check the gate → mark "running"
   ↓ commit (release the lock and the DB connection)
[Call] no transaction, at most 3 times
   build prompt → check caps → call LLM → validate format → validate references → record attempt
         ↑________ on failure, retry with the error attached ________|
   ↓
[End] short transaction: lock project → check it is still my run → save result → clear "running"
```

## 3. S4-1: LLM calls (`llm` package)

### 3.1 Interface
| Name | Content |
|---|---|
| `LlmClient` | `LlmResponse complete(LlmRequest)`, `String model()`, `boolean isConfigured()` (false without a key; used for the 503 decision of S4-2). One call is also one HTTP request |
| `LlmRequest` | agentType, system, user, maxTokens, timeout |
| `LlmResponse` | text, stopReason, inputTokens, outputTokens |
| `LlmException` | failure class, retry-after, inputTokens, outputTokens (null if the response has no usage) |

Types of the Anthropic SDK do not leave the `llm` package. Only `agent` refers to `llm`.

### 3.2 Anthropic implementation
- SDK `anthropic-java` pinned to **3.27.0**, `maxRetries(0)`. The API key and address are set directly from the app configuration; `fromEnv()` is not used.
- Model **`claude-sonnet-5-6`**. Thinking (reasoning before answering) cannot be turned off for this model, so the following is observed.
  - The response may start with a thinking block, so the first block is not taken as the answer; **only text blocks** are collected. Thinking content is not stored.
  - Thinking also uses `max_tokens`, so leave room.
  - effort is stated as `medium` (configuration value). Sampling items such as temperature are not sent.
- `stop_reason` is checked before the response is interpreted.

| Situation | Class | Retry |
|---|---|---|
| Normal end (`end_turn`) | success | - |
| `max_tokens` | TRUNCATED | yes (adds an instruction to write concisely) |
| `refusal` | REFUSAL | no |
| Other stop_reason | CLIENT_ERROR | no |
| 429 | API_RATE_LIMIT | yes |
| 5xx (including 529) | API_5XX | yes |
| Connection failure | NETWORK | yes |
| Timeout | TIMEOUT | yes |
| Other 4xx | CLIENT_ERROR | no |
| Unreadable 2xx response | INVALID_RESPONSE | yes |

### 3.3 Fake LLM
- With `LLM_MODE=fake` it works without an API key, and the model name in the log is `fake`.
- An analysis result must contain the requirement numbers of the project, so a completely fixed answer cannot be used. `llm` has a `FakeResponder` interface, and each Agent makes an answer matching its input (S5, S7).
- It is visible on screen and in the log that it is fake.

### 3.4 Configuration
| Item | Default | Environment variable |
|---|---|---|
| Mode | `anthropic` (`anthropic` / `fake`; any other value stops startup) | `LLM_MODE` |
| API key | none (starts without it) | `ANTHROPIC_API_KEY` |
| Model / effort | `claude-sonnet-5-6` / `medium` | - |
| Output cap `max_tokens` | 16,000 (provisional) | - |
| Input cap | 80,000 characters (provisional) | - |
| Daily call cap (per project) | 30 calls | - |
| Time limit per call / whole run | 120 s / 240 s | - |

- Basis of the input cap: 30 requirements × 2,000 characters of original text = 60,000 characters, plus titles, acceptance criteria and instructions.
- The output cap and effort are fixed in S5 after measuring the real analysis time and length (together with DQ-010).

### 3.5 Log masking (NFR-001)
In both the **message and the exception content** of logs, the following values are replaced with `***`: Anthropic API keys (starting with `sk-ant-`), values of `Authorization` and `x-api-key`, values of the `devflow_token` and `XSRF-TOKEN` cookies, values of the `Cookie` and `Set-Cookie` headers, strings in JWT format, values of `password` items. The bodies of prompts and LLM answers are not written to log files. The masking code is in the `logging` package.

### 3.6 Check of a real call
Checked by one `@Tag("live")` test. It is excluded from the default build and CI, and the owner runs it after setting a key. It sends a fictional Japanese requirement sentence and prints the **token count relative to the character count** and the time taken. The result is recorded in the AI usage log.

## 4. S4-2: Run management (`agent` package)

### 4.1 What an Agent decides
`Agent<I, O>`: type, pre-run check and input reading, input summary, prompt, JSON schema, reference validation, saving the result. Order, retry, recording and caps are all handled by the orchestrator.

### 4.2 Start (A)
1. Without an API key (`anthropic` mode), 503 LLM_NOT_CONFIGURED. No run is recorded.
2. Lock with `ProjectAccess.lockForChange` and recheck the PM role.
3. If there is a valid run, 409 RUN_IN_PROGRESS. Not recorded.
4. Precondition errors (deliverable locked, etc.) are reported by the Agent with an exception. Not recorded.
5. Record in `agent_runs` and check the gate. On violation, record `REJECTED_GATE` and return 409 GATE_NOT_PASSED (`details` has `reason`, `remaining_steps[]`, basic design section 8).
6. Store `active_run_id` and the expiry time (now + 300 s) and commit.

> **Caution**: if a gate violation is thrown as an exception inside the transaction, the record is rolled back too. The exception is thrown **after** the result is committed (TC-048).

### 4.3 Call (B)
- Runs outside a transaction. Neither a lock nor a DB connection is held during the call. Calling the orchestrator inside a transaction is blocked with an error.
- **Cap checks** are made immediately before every call, on the completed prompt.
  - Input cap exceeded: 400 INPUT_TOO_LARGE
  - Daily cap exceeded: 429 LIMIT_EXCEEDED. `agent_run_attempts` is counted by the `Asia/Tokyo` date. Fake LLM calls are counted too
  - Before the first attempt, end with `REJECTED_LIMIT` and return 400/429. Before a retry, end with `FAILED` and return 502 AGENT_FAILED. Which cap it was is kept in `reason_code`
  - The input cap is counted as the number of characters of system and user combined
- **Time**: the limit of one call is the shorter of 120 s and the remaining time. The retry wait is `retry-after` (at most 30 s), otherwise 2 s, 4 s. If the time remaining after the wait is shorter than 30 s, no retry.
- **Format validation**: if a code block marker wraps the whole answer, it is stripped once and the content is read as JSON. Items not in the schema are rejected. An unreadable answer is also SCHEMA_INVALID.
- **Retry prompt**: the validation errors (at most 10) are attached to the original prompt. The body of the previous answer is not included.
- Each attempt is recorded immediately. If recording fails, the run stops.

### 4.4 End (C)
1. Lock the project and, after the lock is obtained, check with the same `Clock` as at the start that `active_run_id` is this run and that the expiry time has not passed. If either is not true (including the case where it expired but there is no new run), record `DISCARDED` and return 409 RUN_DISCARDED (`details` has `run_id`). Business data and the mark of another run are not touched; if the mark still belongs to this run, it is cleared. This is because after expiry, requirement updates and submission become possible, so a stale result could be saved or a document under review could change.
   - `DISCARDED` also records the token totals and leaves only `reason_code` and `output_json` empty. The token totals add only known values and are NULL if there are none.
   - The PM role is not rechecked at the end. The result is saved even if the role is lost during the run.
2. On success, the Agent's result saving and the `SUCCEEDED` record are processed in one transaction.
3. On failure, record `FAILED` or `REJECTED_LIMIT`. The response is 502 AGENT_FAILED with `details` `{"run_id": "..."}`.
4. If an error during result saving or an unexpected error occurs, the transaction is rolled back, and in a **new transaction** `FAILED` is recorded and the run mark cleared. Otherwise the project could not be modified until expiry.

### 4.5 User input put into prompts
Text written by users is converted to JSON and put **as data** inside delimiter tags, with an explicit instruction not to follow instructions in it. `<` and `>` are replaced with `\u003c` and `\u003e` so that a user cannot imitate the closing tag. This does not completely prevent prompt injection, so format and reference validation and human approval are used together.

## 5. DB: `V5__create_agent_runs.sql`
| Table | Columns |
|---|---|
| agent_runs | id, project_id, agent_type(REQUIREMENT/DESIGN), purpose, requested_by, model, input_summary, started_at, created_at |
| agent_run_attempts | id, agent_run_id, attempt_no(1~3), failure_class(NULL on success), validation_message, input_tokens, output_tokens, started_at, finished_at, created_at |
| agent_run_results | id, agent_run_id(UNIQUE), status, **reason_code**, output_json, total_input_tokens, total_output_tokens, finished_at, created_at |

- All three tables are **append-only**. The trigger function created in S2 is used.
- `input_summary` holds only counts, numbers and character counts, not the original text. At most 500 characters.
- `validation_message` holds only the location and the violated rule. At most 1,000 characters. NULL if the call failed and the token count is unknown.
- **`reason_code`** (reflected in basic design v1.3): without it, the log does not tell whether a cap was exceeded because of the input or the daily count, or whether time ran out (REQ-012 requires the failure reason to be recorded). Values: GATE_NOT_PASSED, INPUT_TOO_LARGE, LIMIT_EXCEEDED, TIME_LIMIT, INTERNAL_ERROR, or the failure class of the last attempt.
- `purpose` is a short code decided by the Agent (e.g. `REQUIREMENT_ANALYSIS`, at most 50 characters). The screen shows known codes in Japanese.
- Index: `agent_runs(project_id, started_at)`. For attempts, UNIQUE(agent_run_id, attempt_no) replaces the index.

## 6. API and screen
| ID | Response |
|---|---|
| 034 `GET /api/projects/{id}/agent-runs` | newest first `[{id, agent_type, purpose, requested_by_name, model, status, reason_code, attempt_count, total_input_tokens, total_output_tokens, started_at, finished_at}]` |
| 035 `GET /api/agent-runs/{id}` | the above + `input_summary`, `attempts[]`, `output`, `output_hidden` |

- `status`: the result value if there is one. Otherwise RUNNING if it equals a valid `active_run_id`, else INTERRUPTED.
- A member whose only role is **VIEWER** is not given `output` or the `validation_message` of each attempt, and is told with `output_hidden: true`.
- `/api/agent-runs/{id}` goes through the access check in the same way as S3. TC-028 checks it automatically.
- Screen (DES-SCR-009): a list at `/projects/{id}/agent-runs`; expanding an item shows the results per attempt. Reached from the project detail. Dates and numbers are shown in locale format (NFR-008).

## 7. Classes and dependency direction
| Package | Content | Packages referred to |
|---|---|---|
| llm | `LlmClient`, Anthropic implementation, fake implementation, `LlmException`, configuration | none |
| logging | log masking | none (does not refer to business packages) |
| audit | records of runs, attempts and results, daily count, queries | project, auth |
| agent | `Agent`, `AgentOrchestrator`, schema validation, prompt tools | llm, audit, project |
| project | adds storing, checking and clearing the run mark | (no change) |
| web | `AgentRunController`, extension of the interceptor, error conversion | |

Time and waiting are separated into `Clock` and a waiting interface so that tests do not actually wait.

## 8. Tests
### S4-1
| ID | Content | Basis |
|---|---|---|
| TC-035 | When the mock HTTP server returns 429, 500, 529, 400, a timeout, a dropped connection or an unreadable 2xx response, **exactly one request** is made each time and the classification is correct | REQ-012, NFR-003 |
| TC-036 | Only text is read from a response starting with a thinking block. Classification of `max_tokens`, `refusal` and unknown stop_reason | REQ-012 |
| TC-037 | The request has model, max_tokens and effort and no sampling items | NFR-003 |
| TC-038 | Starts without a key. Fake mode answers without a key and the model name is `fake`. A wrong mode fails startup | NFR-005 |
| TC-039 | The values of 3.5 are masked in log messages and exception content | NFR-001 |
| TC-040 | (live, run manually) one real call succeeds, token ratio printed | REQ-011 |

### S4-2
| ID | Content | Basis |
|---|---|---|
| TC-041 | On success the run, attempts and result are recorded, token totals are correct and the run mark is cleared | REQ-011 |
| TC-042 | If the first answer violates the format, it is retried with the error attached and succeeds. 2 attempts recorded | REQ-012 |
| TC-043 | If all 3 violate, FAILED, 502, and no business data is saved | REQ-012 |
| TC-044 | For each failure class, retry or not and the number of calls match the table | REQ-012 |
| TC-045 | When the input cap or daily cap is exceeded, **no call is made**. Exceeding before a retry is FAILED. Tokyo date boundary | NFR-003 |
| TC-046 | Waiting time (retry-after, 2 s and 4 s) and the overall time limit | REQ-012 |
| TC-047 | When started at the same time only one runs; the other gets 409 with no record. 403 if the PM role is lost while waiting for the lock | REQ-012 |
| TC-048 | A gate violation is 409 and **the REJECTED_GATE record remains**. No call | REQ-009, 011 |
| TC-049 | If a new run starts after expiry, the earlier run is DISCARDED and the new run's mark stays. Also DISCARDED if expired with no new run; business data is not saved and the mark is cleared | REQ-012 |
| TC-050 | No DB connection or lock is held during the LLM call | REQ-012 |
| TC-051 | On an error during result saving, the saving is rolled back, FAILED is recorded and the run mark cleared | REQ-012 |
| TC-052 | UPDATE, DELETE and TRUNCATE of the three tables are rejected | NFR-002 |
| TC-053 | Log query: RUNNING and INTERRUPTED distinguished, 404 for non-members, content hidden from VIEWER | REQ-011 |
| TC-054 | 503 and no record without a key | NFR-005 |
| TC-055 | User input with a closing tag or instructions does not leave the data area | REQ-012 |
| TC-056 | JSON wrapped in a code block passes; other text before or after is SCHEMA_INVALID; items not in the schema are rejected | REQ-012 |

There is no API yet, so HTTP responses are checked with a test-only controller.

## 9. Reflection in documents
- Basic design v1.3: add the `logging` package (2.1, 2.3), add INVALID_RESPONSE to the classification table of DES-FLW-001, add `reason_code` to DES-DB-015, replace the attempt index of 5.3 with UNIQUE, change the time of fixing the schemas in section 7 from S4 to S5 (analysis) and S7 (design), change "fixed response" of NFR-005 in section 9 to "defined response matching the input"
- ADR-0002: record the model `claude-sonnet-5-6` and SDK 3.27.0 as fixed
- `.env.example`, compose, README: `LLM_MODE`, `ANTHROPIC_API_KEY`

## 10. Completion conditions
- TC-001~056 pass (TC-040 is run manually), CI succeeds
- Starts with `docker compose up` without a key and the existing functions work
- REQ-011, 012 and the related NFRs of the traceability table updated

## Change history
| Version | Date | Content | Approval |
|---|---|---|---|
| v1.0 | 2026-12-24 | First approval | owner (insectwood) |
| v1.1 | 2026-12-24 | Reflected the check before implementing S4-1: masking code in the `logging` package (3.5, section 7), `LlmClient.isConfigured()` (3.1), token counts of `LlmException` (3.1), failure class INVALID_RESPONSE and strengthened TC-035 (3.2, section 8), masking of `Cookie` and `Set-Cookie` (3.5) | owner (insectwood) |
| v1.2 | 2026-12-24 | Reflected the check before implementing S4-2: an expired run is discarded even without a new run (4.4, TC-049), response when a cap is exceeded before a retry (4.3), `purpose` value (section 5), token totals of DISCARDED and no role check at the end (4.4), `details` of the gate 409 (4.2) | owner (insectwood) |
