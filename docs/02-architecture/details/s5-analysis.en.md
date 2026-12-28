# S5 Detailed Design: AI Requirement Analysis

- Version: v1.0
- Status: Approved (2026-12-25, approver owner (insectwood))
- Translation: translated from the Korean version on 2026-12-28
- Covers: REQ-005, REQ-006, REQ-012 (actual schema and reference rules), NFR-003 (fixing the caps), NFR-005 (fake response)
- Basis: basic design v1.4 (DES-SCR-004, DES-API-020~023, DES-DB-007~009, DES-FLW-001·002·007, section 7, section 8, DQ-010), S4 detailed design
- After approval, the English and Japanese content is recorded in the PR description. (Note added with the translation: this was not done; the translations were added to the repository instead.)

## 1. Scope
**Built**: requirement analysis Agent (prompt, schema, reference validation), APIs for running analysis, history and results, adoption of acceptance criteria candidates, screen, fake response, measurement of length and time with the real AI.
**Not built**: submission and approval (S6), design generation (S7), repeated evaluation (S8), a function for a person to type acceptance criteria (not in the requirements; they are chosen from candidates).

## 2. Usage flow
1. The PM registers requirements and presses **Run analysis**.
2. The AI looks at all requirements of the project and returns findings (missing, ambiguous, contradiction) and acceptance criteria candidates.
3. The PM chooses the candidates to use for each requirement (adoption).
4. If requirements were corrected after reading the findings, the analysis is run again. Earlier results remain in the history.

## 3. AI input and output
### 3.1 Prompt
- Location: `backend/src/main/resources/prompts/requirement-analysis.md`. Instructions in English, output in Japanese. The version is written in the file with a change history.
- Data put in: number, title, category and original text of all requirements that are not deleted. Put in with `PromptData` of S4.
- The viewpoints to check are set in the prompt: missing functions, exception and error handling, permissions, data and input conditions, non-functional, consistency of terms, contradictions between requirements.
- It must not fill the number of findings without grounds; if there is no problem it answers with an empty array.
- Acceptance criteria are 1 to 3 per requirement, written as verifiable sentences.
- **It must not invent numbers or business rules that are not in the requirements.** An invented condition could be adopted as it is and go through approval.
- It writes at least 1 candidate even for an ambiguous requirement. It writes only from what is stated; undetermined values are not put into the condition but turned into an AMBIGUOUS finding.
- It does not split one problem into several findings. A problem across several requirements is one finding with all the numbers.
- `description` states both what the problem is and what needs to be decided or fixed.
- It does not add explanations or code blocks before or after the JSON.
- The prompt version starts at v0.1. The version and change history parts of the file are not sent to the AI.
- The `input_summary` of the execution log records the prompt version, count, number range and character count. It can later be known which prompt produced a result.

### 3.2 Output schema (`schemas/requirement-analysis.schema.json`)
| Item | Rule |
|---|---|
| `findings[]` | 0 to 60. The same item may not repeat |
| `findings[].kind` | MISSING, AMBIGUOUS, CONTRADICTION |
| `findings[].severity` | INFO, WARN, ERROR |
| `findings[].description` | 1 to 500 characters |
| `findings[].requirement_codes[]` | 0 to 30, no repeats. An empty array means the whole project |
| `acceptance_candidates[]` | 1 to 150, no repeats. `requirement_code`, `text` of 1 to 300 characters |
| `checked_perspectives[]` | 1 to 10, each 1 to 100 characters |

All items are required, and items not in the schema are rejected. A string cannot consist of blanks only (`pattern: \\S`), to prevent an empty acceptance criterion from going through approval. An answer containing a NUL character or an unpaired surrogate cannot be stored in the DB, so it is treated as SCHEMA_INVALID and retried (found in the S4-2 review; handled in `OutputValidator`, which also applies to S7).

### 3.3 Reference validation
- Whether `requirement_codes` and `requirement_code` are numbers present in the input
- Whether every requirement has at least 1 acceptance criteria candidate. If not, the missing numbers are told in the retry prompt. Retry errors are at most 10, so the missing numbers are written **all on one line**
- "At most 3 per requirement" is only a prompt instruction and is not validated

## 4. API
| ID | Request | Success | Failure |
|---|---|---|---|
| 020 `POST /api/projects/{id}/analysis-runs` | none | 201, same body as 022 | 404, 403, 409 NO_REQUIREMENTS / DELIVERABLE_LOCKED / RUN_IN_PROGRESS / RUN_DISCARDED, 400 INPUT_TOO_LARGE, 429, 502, 503 |
| 021 `GET /api/projects/{id}/analysis-runs` | - | 200 newest first `[{run_id, requested_by_name, model, finding_count, candidate_count, finished_at}]`. **Successful analyses only** | 404 |
| 022 `GET /api/analysis-runs/{id}` | - | 200 `{run_id, model, finished_at, latest, findings[], candidates[], checked_perspectives[]}` | 404 |
| 023 `POST /api/analysis-runs/{id}/adoptions` | `{selections: [{requirement_id, candidate_ids[]}]}` | 200, same body as 022 | 400, 403, 404, 409 DELIVERABLE_LOCKED / RUN_IN_PROGRESS / ANALYSIS_NOT_LATEST / REQUIREMENT_NOT_ANALYZED |

- `findings[]`: `{kind, severity, description, requirement_codes[]}`
- `candidates[]`: `{id, requirement_id, requirement_code, text, adopted}`
- The ID of a run that is not an analysis or did not succeed is 404 in 022 and 023. Failed runs are seen on the execution log screen.
- Analysis results **can be seen by VIEWER too** (basic design 4.2: Member). The body of the execution log is hidden, but analysis results are business data.
- `/api/analysis-runs/{id}` also goes through the access check interceptor (GET: member, adoption: PM). TC-028 checks it automatically.

## 5. Processing rules
### 5.1 Analysis
- Check before start: the requirements deliverable is DRAFT and there is at least 1 requirement. Otherwise no run is recorded.
- `latest` and the order of the history are based on the run start time.
- Candidates of deleted requirements stay in the API and are hidden on screen.
- Saving (inside the end transaction of S4): save findings and candidates, and change all target requirements to ANALYZED. Acceptance criteria already adopted are kept.
- The list of viewpoints is read from `agent_run_results.output_json` without a separate table.

### 5.2 Adoption
Order: access rights → project lock and PM recheck → input values (400) → DELIVERABLE_LOCKED → RUN_IN_PROGRESS → ANALYSIS_NOT_LATEST → REQUIREMENT_NOT_ANALYZED

- Duplicate `candidate_ids` are 400. The order of acceptance criteria follows the `seq` of the candidates.
- Only the requirements in the request are changed. The whole `acceptance_conditions` is **replaced** with the sentences of the chosen candidates. An empty `candidate_ids` empties all.
- 400: `selections` is empty or has duplicate requirements, a requirement of another project or a deleted one, an ID that is not a candidate of this run or of that requirement.
- If anything is refused, nothing is changed.

> **Caution 1: old candidates cannot be adopted for a modified requirement.** Modifying a requirement makes it DRAFT, but the latest analysis was still made from the content before the change. If adoption were allowed, the old acceptance criteria would be attached, kept even after re-analysis, and **could go through approval as they are**. So a requirement that is not ANALYZED is refused with 409 REQUIREMENT_NOT_ANALYZED. This rule was not in the basic design.

> **Caution 2: `adopted` is not stored but computed.** The basic design has an `acceptance_candidates.adopted` column, but modifying a requirement empties only the acceptance criteria while this column stays, so they diverge. The column is removed and it is judged by "is this sentence in the current acceptance criteria of the requirement".

## 6. DB: `V6__create_analysis.sql`
| Table | Columns | Constraints |
|---|---|---|
| analysis_findings | id, agent_run_id, **seq**, kind, severity, description varchar(500), requirement_codes text[], created_at | UNIQUE(agent_run_id, seq), CHECK(kind, severity) |
| acceptance_candidates | id, agent_run_id, **seq**, requirement_id, text varchar(300), created_at | UNIQUE(agent_run_id, seq), FK requirements |

- `seq` is the order of the AI's answer. It fixes the order on screen.
- The two tables are only inserted into and read. They are not subject to NFR-002, so no trigger is created.

## 7. Classes and dependency direction
| Package | Content |
|---|---|
| agent.analysis (new subpackage) | `RequirementAnalysisAgent`, `AnalysisService` (run, history, result, adoption), entities and Repositories, `FakeResponder` implementation |
| requirement | list for analysis input, change to ANALYZED, replacement of acceptance criteria (all only inside the caller's transaction) |
| audit | list of successful runs by type, reading the run result body |
| web | `AnalysisController`, extension of the interceptor, error conversion |

Dependency direction: agent → requirement, audit, project, llm. requirement does not know agent.

## 8. Fake response
When `LLM_MODE=fake`, requirement numbers are read from the data of the prompt, and 2 candidates each and findings (1 ambiguous, 1 missing) are made. Sentences start with `【ダミー】`. The screen marks results whose model is `fake` as fake.

## 9. Screen (DES-SCR-004)
- **Run analysis** button (PM). While running, the elapsed time and "about 4 minutes at most" are shown and the edit buttons are disabled. It tells that leaving the screen does not stop the run on the server and the result can be seen in the history.
- **Findings**: in order of severity (ERROR → WARN → INFO), kind, target numbers, content. If none, 「指摘なし」 and the checked viewpoints are shown.
- **Checked viewpoints**: shown with a note that this is what the AI answered that it checked.
- **Acceptance criteria candidates**: checked per requirement and saved with **a save button per requirement**. The button is enabled only when the selection has changed. If the whole screen were saved at once, the acceptance criteria that were being kept would be deleted in the state where, after re-analysis, everything appears unchecked. The current acceptance criteria are shown together, with a note that saving replaces them. If it is not the latest analysis or the requirement was modified, it is disabled and re-analysis is suggested.
- **History**: earlier results can be chosen and viewed. Read only.
- 502 (AGENT_FAILED) is shown with a link to the execution log screen.

## 10. Check with the real AI (fixing DQ-010)
- 30 requirements of a fictional 「受発注システム刷新」 are created in `tests/eval/samples/`. **Ambiguity, contradiction and omission are put in on purpose**, and where they were put is written down. Also used in the S8 evaluation.
- Added to `liveTest`: the analysis API is run once each with the first 10 and with all 30, printing time, token counts, number of attempts and results. Run by the owner.
- By default the measurement uses the production settings as they are. For comparison, the `-Peffort`, `-PcallTimeout` and `-PrunTimeout` options are provided on `liveTest` only. The default settings of the app are not changed.
- The samples and the list of planted problems are kept in separate JSON files, and the test reads only the requirements file.
- Based on the results, `max_tokens`, effort, the input cap and the cap of 30 requirements are fixed. If 30 exceeds the time or length, lowering effort to `low` or reducing the cap are compared and the owner decides.
- A person reads whether the AI found the planted problems and records it in the AI usage log.

## 11. Tests
| ID | Content | Basis |
|---|---|---|
| TC-057 | Analysis saves findings and candidates and all requirements become ANALYZED. The response equals the result read again | REQ-005 |
| TC-058 | An unknown number or a requirement without candidates is retried as REFERENCE_INVALID. The missing numbers are in the retry prompt | REQ-005, 012 |
| TC-059 | Schema violations (length, count, kind, unknown item, no viewpoint) and NUL characters are retried as SCHEMA_INVALID | REQ-012 |
| TC-060 | 0 requirements is 409 NO_REQUIREMENTS; 409 if the deliverable is IN_REVIEW or APPROVED. No run record | REQ-005 |
| TC-061 | Succeeds with no findings, and the checked viewpoints can be read | REQ-005 |
| TC-062 | On re-analysis the earlier result remains and is listed newest first. Failed runs are not in the history. Acceptance criteria of unmodified requirements are kept | REQ-006 |
| TC-063 | Adoption replaces the acceptance criteria. The same request gives the same result, an empty array empties, requirements not in the request are unchanged | REQ-006 |
| TC-064 | Adoption from an analysis that is not the latest is 409 ANALYSIS_NOT_LATEST | REQ-006 |
| TC-065 | Adoption for a requirement modified after the analysis is 409. Other requirements sent together are not changed either. Modification makes `adopted` false | REQ-006 |
| TC-066 | Adoption: 409 while the deliverable is locked or an AI run is in progress, 400 for wrong candidates or requirements | REQ-006 |
| TC-067 | A non-member gets 404 on all four APIs; run and adoption by a non-PM member is 403; VIEWER can read results | REQ-002, 005 |
| TC-068 | Only and all requirements that are not deleted are in the prompt. 30 × 2,000 characters of original text fit within the input cap | REQ-005, NFR-003 |
| TC-069 | The fake response passes schema and reference validation (including non-consecutive numbers) | NFR-005 |
| TC-070 | (live, run manually) real analysis of 10 and 30 | REQ-005, NFR-003 |

## 12. Reflection in documents
- Basic design v1.5: add `seq` to DES-DB-008 and 009, delete `adopted` of DES-DB-009, add to DES-FLW-002 the refusal of adoption for a modified requirement, fix the analysis schema in section 7, add NO_REQUIREMENTS, ANALYSIS_NOT_LATEST and REQUIREMENT_NOT_ANALYZED (all 409) to section 8, state in DES-FLW-001 the location of prompts (role prompts in `prompts/`, run-time prompts in backend resources)
- After measurement: fix DQ-010 and the "provisional" of section 1

## 13. Completion conditions
- TC-001~070 pass (TC-040 and 070 are run manually), CI succeeds
- Checked on screen in fake mode: register → analyze → adopt → modify → cannot adopt → re-analyze → history
- REQ-005 and 006 of the traceability table updated

## Change history
| Version | Date | Content | Approval |
|---|---|---|---|
| v1.0 | 2026-12-25 | First approval. Reflected the check before implementation: prompt rules (3.1), rejection of blanks and surrogates (3.2), missing numbers on one line (3.3), adoption input and order (section 5), saving per requirement (section 9), measurement options and sample format (section 10), location of prompts (section 12) | owner (insectwood) |
