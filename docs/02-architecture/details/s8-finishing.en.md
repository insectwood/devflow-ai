# S8 Detailed Design: AI Evaluation and Finishing

- Version: v1.4
- Status: Approved (2026-12-27, approver owner (insectwood))
- Translation: translated from the Korean version on 2026-12-28
- Covers: NFR-004, the remaining NFR-001, NFR-005, NFR-006, NFR-007, and the README
- Basis: basic design v1.8 (DES-FLW-007, DQ-011), definition-of-done "MVP complete", Remaining of traceability v1.11
- After approval, the English and Japanese content is recorded in the PR description. (Note added with the translation: this was not done; the translations were added to the repository instead.)

## 1. Scope and order
| PR | Branch | Content |
|---|---|---|
| S8-1 | `feature/s8-1-eval` | implementation, execution, judging and results document of the repeated evaluation |
| S8-2 | `feature/s8-2-release` | demo data, response time measurement, テスト結果報告書, screenshots and GIF, README, check in a new environment |

**Not built**: new functions, screen changes, comparison with other models, pass criterion (DQ-011: values are only recorded), running the evaluation in CI, AWS deployment.
A bug found during finishing is recorded as a defect, and only those that block the demo or the core flow are fixed.

---

# S8-1 Repeated evaluation

## 2. What is run how many times
The 30 sample requirements are registered in a **new project** each time and the real AI is called.

| Group | Content | Times |
|---|---|---|
| A | requirement analysis, prompt v0.1 | 5 |
| B | requirement analysis (v0.2) → adopt all candidates → 3-step approval → basic design generation | 5 |

- A and B are run alternately (A1, B1, A2, B2 …), so that differences by time of day do not concentrate on one side.
- Model and settings are the production settings as they are (`claude-sonnet-5-6`, effort `medium`, at most 2 retries).
- The earlier TC-070 and TC-100 results are not mixed in.

### Cost and cap
| | Value | Basis |
|---|---|---|
| Expected cost | **about 1.2 dollars** | actual token counts of TC-070 and TC-100, 2 dollars input and 10 dollars output per million tokens |
| Expected time | about 11 minutes | time of the same runs |
| AI call cap | **25 calls** (15 normally) | if fewer than 3 calls remain (the maximum of one run), no new run is started and it ends |
| Worst cost | about 4.6 dollars | if all 25 calls use the whole 16,000 output tokens |

> **Caution: do not run again because the results are not to your liking.** Choosing only good results is not evaluation. The first run that went to the end is recorded. Only if it stopped before the AI answered, such as an authentication failure, is the cause fixed and it run again from the start, and that fact is also written.

### Unit of a run and stopping
- A "run" is one Agent run. B checks the remaining call count before the analysis and before the design. Normally 15 calls.
- If there is any result folder of this evaluation, whatever its date, it fails before calling the AI.
- If a `CLIENT_ERROR` without token usage appears (HTTP error: authentication, insufficient credit, etc.), the whole is stopped immediately.
- If it stopped without receiving any AI answer, the folder can be deleted after fixing the cause and run again (the caution of section 2). If it stopped after receiving at least one, it does not suggest deleting but says "keep the results and the owner decides".
- If analysis or design generation ends with 409 `RUN_DISCARDED`, it is recorded as a failed run and it moves on. It is distinguished by the response code; other 409s are regarded as program errors.
- There is a 20-second pause between AI runs (except before the first). The pause is not included in the run time and is written in `meta.json`. The total time grows by about 5 minutes. Tests do not wait.

## 3. Values computed automatically
| Value | Definition |
|---|---|
| Final conformance rate | runs that ended in success including retries / all runs |
| First-attempt conformance rate | runs that passed both format and reference validation at the first attempt / all runs |
| Format error rate / reference error rate | attempts that were SCHEMA_INVALID, REFERENCE_INVALID / all attempts that received a response. Counted separately |
| Time, input and output tokens, cost | value per run, minimum, median, maximum. Cost is a computed value written together with the unit price |
| Analysis | number of findings per severity, number of candidates |
| Design | number of items per type, number of unmapped requirements, items with numbers not in the requirements or acceptance criteria |

- API errors and timeouts are counted separately from the conformance rate. A bad AI answer and bad communication are different problems.
- A rate is always written with counts (e.g. 5 of 5). With 5 runs, "better" is not asserted.
- **Denominator of the final conformance rate:** a run that received an AI answer at least once is put in the denominator and counted as non-conforming, even if it ended with a communication problem or the overall time limit (`TIME_LIMIT`). Only runs that never received an answer are excluded.
- **Denominator of the first-attempt conformance rate:** runs that did not receive an answer at the first attempt are excluded.
- The number excluded is always written next to the rate.
- `TRUNCATED`, `REFUSAL`, `INVALID_RESPONSE` and `CLIENT_ERROR` with token usage are put in the denominator as "attempts that received a response" and counted separately from format and reference errors.
- **Numbers not in the requirements or acceptance criteria:** after converting full-width to half-width and removing IDs and digit-group commas, the numbers in the titles and bodies of design items are compared with the numbers in the requirement titles, original texts and acceptance criteria. List numbers and HTTP status codes are also caught and kanji numerals are not, so they are written as "candidates".

## 4. Values a person has to judge
Whether the 13 problems planted on purpose were found cannot be judged by a program. They are judged by **the following criteria decided before running**.

| Value | Criterion |
|---|---|
| Found | the content of a finding points at the problem that the note of `order-management-planted-issues.json` describes. Only mentioning the words inside another finding is not found |
| Kind also correct | found, and the kind is the same |
| Notes in candidates | number of candidates that have an explanation about undetermined matters or contradictions besides the acceptance criterion |

Until now only "kind also correct" was counted (12 in TC-070, 11 in TC-100). From this time the two are written separately.

**Order of judging**
1. The program makes the successful analyses (10 normally) into judging files with random names (`eval-01` ~ `eval-10`). Prompt version, run order, time, tokens and run_id are not put in. Findings files and candidate files are separate. They are made all at once in eval number order after all runs end.
2. The correspondence table saying which version is which is stored separately. **It is not shown to the judge until judging ends.**
3. A separate Claude session judges the 10.
4. The owner judges 2 of them (chosen at random by the program, 1 per version; 13 problems × 2 = 26) and compares, writing the number that agree. Where they differ, the owner's judgement is used.
5. The correspondence table is opened and tallied per version (`./gradlew evalReport`, no AI calls). It does not tally before all judgement cells are filled.

- The judge is given only `judge/` and the empty CSVs of `judgments/claude/`. `owner-sample.txt` and the correspondence table are outside `judge/`.
- The columns of the judgement CSVs are `eval, issue_id, issue, found, kind_correct, finding_no, note` and `eval, candidates_with_notes, candidate_no, note`. `eval, issue_id, issue` are pre-filled and `found`, `kind_correct` left empty (`finding_no`, `note` are optional). Made in UTF-8 (BOM) with CRLF so that it does not break in Excel. Existing CSVs and correspondence table are not overwritten.
- The `summary` contains clues about the version, so summary numbers are not printed on screen before judging ends. Only the run name, status and cumulative call count are shown.

> **Caution: AI results are judged by an AI.** The results document must state the judge, the masking method, and the owner's scope of checking and number of agreements. Candidate files can reveal the version through notes, so judge the findings files first.

## 5. Implementation
- One `@Tag("eval")` test and a Gradle task `evalTest`. Excluded from the default `test` and CI. Reading only the key from `.env` is the same as `liveTest`.
- For prompt v0.1, the file of commit `7adf2b0` is put in the test resources. No "choose prompt version" setting is made in production code. The Agent takes the prompt location in its constructor, and only the test gives a different file.

> **Caution: nothing that affects the quality of analysis and design is changed.** There must be 0 changes to prompts, schemas, validation, retry and model settings.

- Each time a run ends, the result is written to file. Even if it stops midway, the results so far remain.
- The tally computation is separated from AI calls and tested with fixed input.
- Location: `docs/05-test/eval-results/2026-12-27-analysis-v0.1-v0.2/` (the date of execution). Raw JSON, judging files, correspondence table and judgement results are committed. All fictional data. No key or header goes in.
- Results document: `README.{ko,en,ja}.md` in the same folder. English and Japanese are made after the Korean is approved.

### Scope of the comparison
- The only difference between A and B is the prompt file. The common rule on data handling (`PromptData`) is that of the current code for both A and B.
- The difference in the text sent to the model between v0.1 and v0.2 is one paragraph. The results document states the two points above, and the difference is checked by a test.
- A passes the v0.1 Agent directly to `AgentOrchestrator`, and B calls through the API. Both read results through the API.

### Storage format
`meta.json`, `raw/` (1 per run: A1.json … B5-design.json), `summary.json` and `summary.md` (updated per run), `judge/` (findings, candidates, criteria.md, planted-issues.json, requirements.md), `mapping.json`, `owner-sample.txt`, `judgments/{claude,owner}/`, `tally.md`.
### File save failure and language
- On Windows, saving can fail if another program has the target file open. It tries up to 10 times at 0.5-second intervals.
- If it fails to the end, the `raw/` original is saved under another name (`A1.alt1.json`) and the file name is shown on screen. For `meta` and `summary` only a warning is given and the evaluation continues; `evalReport` rebuilds `summary` from `raw/`. Even if `meta` remains old, it says to keep the results if `raw/` has AI answers.
- Committed code, generated files and screen output are written in English. The Japanese answered by the AI and the Japanese of the samples are left as they are.

### Preventing commits
The result folder is neither committed nor pushed until all judging ends. A rule excluding the result folder is put in `.gitignore`; when judging ends the rule is removed and it is committed. `git clean -X` is not used because it deletes the results.

## 6. Tests
| ID | Content | Method |
|---|---|---|
| TC-106 | Run 10 analyses and 5 design generations and leave result files. Rates come out as numbers | `evalTest`, run once by the owner |
| TC-107 | Tally: success after retry, format and reference errors, API errors, stopping midway, stopping at the call cap, no version in judging files, prevention of re-running, key and headers not stored, the difference between the two prompts is one paragraph, refusal to tally before judging, save retry and alternative saving, continuing after a discarded run, pause between runs | automated |

---

# S8-2 Finishing

## 7. Demo data (NFR-005)
- Loaded with `docker compose --profile demo run --rm demo`. A Node script is run in the already used `node` image, so the viewer needs only Docker. `docker compose up` is not affected.
- Loaded through the API only. Nothing is written directly to the DB.
- Content: 4 accounts (PM, PMO, 顧客, 閲覧者), the project 「受発注システム刷新」, 30 sample requirements. Analysis and approval are left for the viewer to try.
- Fictional names are used for display names (the family name appears in approval stamps).
- The password is taken from `DEMO_PASSWORD` in `.env`. If empty, it stops and explains. No password is written in the repository.
- If the project already exists, nothing is changed and it says so. If it failed midway and is incomplete, it says what is missing.

## 8. Remaining non-functional requirements
| NFR | To do |
|---|---|
| NFR-001 | Unpack the build output down to nested jars and check. Key-like strings are searched in all JS and jars; variable names of `.env` values only in files sent to the browser (names are legitimately present in configuration files and the SDK). A found key is not printed in full |
| NFR-006 | Under the conditions of the basic design (20 projects, 100 requirements), call each main read API 20 times and record p95 and the maximum. The criterion is p95 under 1 second. Measured after creating analysis, design and approval data with the fake AI on a measurement-only stack (the limitation that the fake design is small is written) |
| NFR-007 | Check and record that the data and documents of the repository contain no real company or personal information |

The time and cost of long original texts (the rest of NFR-003) are not measured and are written in the "unverified scope".

## 9. テスト結果報告書
`docs/05-test/test-report.{ko,en,ja}.md`. All tests are run again on the code commit just before merging, and the hash of that commit is written. It states that commits after it change documents only. This report is the source of test counts and response times, and the README uses only numbers from the report and the evaluation results document.

1. Target: commit, date, environment
2. Summary: counts and results of backend, frontend, real AI, repeated evaluation and tests checked by eye
3. TC list: ID, REQ, content, method, result, date of execution
4. Summary of the AI evaluation and link
5. Evidence: about 6 screenshots (analysis result, submission refused, segregation of duties, rejection, 3 stamps, traceability table)
6. Defect list: main defects found during development, how they were found and the response. The content must match the AI usage log
7. **Unverified scope**: automated tests of screen components, long original texts, concurrent load, browsers other than Chrome, etc.

## 10. Screenshots and demo GIF
- **Taken with results of the real AI.** The fake AI shows ダミー on screen and the strengths of this project do not show. About 0.2 dollars for 1 analysis and 1 design generation.
- Target about 45 seconds and 5MB or less. Short Japanese captions are put on screen. Waiting time for the AI is cut, and the README says it was cut.

| Scene | What it shows |
|---|---|
| 1 | 30 requirements → AI analysis → finding of a 矛盾 |
| 2 | Submission is refused without acceptance criteria |
| 3 | After the PM approves, the same person trying to approve the next step is blocked by segregation of duties |
| 4 | The PMO rejects with a comment → resubmission → 3 stamps |
| 5 | The basic design is generated only after approval → traceability table |

- Taken in a separate compose project. For scene 3, the PMO role is added to the PM during filming.
- If the filming tool fails after calling the AI, the AI is not called again and filming continues with the stored results. Original frames are not deleted before the GIF is approved. Filmed at a size where text is readable, and alternative text is put on the GIF. Adopting the remaining candidates through the API is included in the explanation "repeated operations are cut".
- Filmed with an automatically operated Chrome. The filming tools are not put in the repository. The results are put in `docs/assets/`.

## 11. README (EN / JA)
Written after the Korean draft (local only, not committed) is approved. A hiring manager should understand it **by looking for just 1 minute from the top**.

1. Name and one-line description, demo GIF
2. What the project shows (AI orchestration / approval and segregation of duties / development using AI)
3. Structure diagram and processing flow
4. Countermeasures for when the AI is wrong: format validation, retry, caps, gates, execution log
5. Numbers and limits of the evaluation results
6. How to run: prepare → run → demo data → view without a key (`LLM_MODE=fake`)
7. Division of roles between AI and people: who proposed and who decided
8. Document guide, limits, roadmap (phase 2: AWS, etc.)

- The bullets of the first screen are in the order: premise that AI can be wrong, people's decision, tracing, evaluation. Below them one line of the tech stack and one line about fictional data. The Japanese version is the main document. The fake AI is written first in how to run.
- The description of phases goes up to basic design, which is the MVP, and テスト設計 is written as phase 2 (the goal sentence of `CLAUDE.md` likewise).
- "(working title)" is removed from the name and it is fixed as **DevFlow AI**.
- Only numbers in the results documents are used. Expressions read more widely than the grounds, such as "accuracy ○%", are not used.
- The empty `docs/03-database` and `docs/04-api` are deleted and the folder description in `CLAUDE.md` is aligned. The content is in the basic design.

## 12. Tests of S8-2
| ID | Content | Method |
|---|---|---|
| TC-108 | Demo data: log in with 4 roles and there are 30 requirements. Running twice changes nothing. Stops without a password | command check |
| TC-109 | Main read APIs within 1 second | measurement script |
| TC-110 | Clone into a new folder and, **looking only at the README**, the screen opens and the demo data goes in | by the owner |
| TC-111 | No key in the build output | script |
| TC-112 | No real company or personal information in the data and documents of the repository (NFR-007) | search and check by eye |

> **Caution: TC-110 does not touch the folder and volumes now in use.** Use a new folder and a different compose project name, and delete only those when done.

## 13. Document changes (Korean first)
| Document | Change | PR |
|---|---|---|
| 02-basic-design → v1.9 | DES-FLW-007: repetition count, call cap, prompt comparison, judging method | S8-1 |
| traceability | NFR-004, TC-106·107 / NFR-001·005~007, TC-108~112 | S8-1 / S8-2 |
| ai-log | S8-1, S8-2 | each |
| CLAUDE.md | folder structure | S8-2 |

## 14. Completion conditions
- All 4 items of "MVP complete" of definition-of-done checked.
- No "Not implemented" in the traceability table. What remains is written with reasons as a limitation or phase 2.
- All numbers and links of the README compared with the sources.

## 15. Approval history
| Version | Date | Content | Approver |
|---|---|---|---|
| v0.9 | 2026-12-27 | Draft | - |
| v1.0 | 2026-12-27 | Approved | owner (insectwood) |
| v1.1 | 2026-12-27 | Unit of a run, denominators of conformance rates, stopping and prevention of re-running, scope of comparison, judging files and sample, screen output, prevention of commits. Proposed by the implementation session and a separate Claude session in the check before implementation and approved by the owner | owner (insectwood) |
| v1.2 | 2026-12-27 | Measures for save failures, handling of discarded runs, pause between runs, language of committed files. Found in the review by a separate Claude session; the owner approved the fix | owner (insectwood) |
| v1.3 | 2026-12-28 | Execution of S8-1 (TC-106, 2026-12-27 owner) and judging completed. Results document v1.0 and traceability v1.13 approved | owner (insectwood) |
| v1.4 | 2026-12-28 | Measurement conditions of NFR-006, scope of the key check, TC-112, handling of a midway failure of demo data, filming conditions, first screen and phase scope of the README, commit notation of the report. Proposed by the implementation session and a separate Claude session in the check before implementation and approved by the owner | owner (insectwood) |
