# AI Usage Log: S7 AI basic design generation and traceability table

- Date: 2026-12-26
- Role / tool: Developer / Claude Code (Sonnet 5.6)
- Related IDs: REQ-002, REQ-007, REQ-008, REQ-009, REQ-010, REQ-012, REQ-013, NFR-003, NFR-005, DES-FLW-001, DES-FLW-005, DES-SCR-007, DES-API-030·032·033, DES-DB-016~018, TC-087~100
- Prompt used: `prompts/developer.md` (v0.2). Prompts of the application: `basic-design.md` (v0.1), `requirement-analysis.md` (v0.2)

## Purpose
Implement AI generation and regeneration of the basic design, the connection of the gate, the design screens and the traceability table according to the approved detail design.

## Authoring and approval of the detail design
The detail design (v1.0) was written by a separate Claude session, and the owner approved it. The implementation session did not write it, and reflected only the v1.1 changes after the owner approved them.

## Summary of AI output
- Before writing code, presented the differences between the designs, points that work against their purpose, unclear points, the file list, a draft of the design prompt and the JSON schema. No new dependency.
- Wrote the `agent.design` package, `DesignWorkflowService`, `V8__create_designs.sql`, DES-API-030·032·033, the design screens and the display of the design on the approval screen.
- Wrote TC-087~099 as tests. 283 backend tests passed (including the existing 259). Frontend test, build and lint (Docker) passed.
- TC-100 was written as a live test. The implementation session did not run it; the owner ran it on 2026-12-26 and it passed (see below).
- Changed existing tests to follow the design: the input cap of TC-045·068; TC-085 uses a generated design instead of an arbitrary ID (the requirements have to be approved, so the requirement status it checks is also APPROVED); the list of TC-028; the analysis prompt version text.
- Broke the code on purpose to check (the owner asked for this)
  - TC-088: throwing while reading the input when the requirements are not approved made 2 tests fail (DELIVERABLE_LOCKED instead of GATE_NOT_PASSED). They passed after restoring.
  - TC-094: reading the current values instead of the snapshot made the 1 snapshot test fail. It passed after restoring.
- In a separate compose project (`-p devflow-s7check`, `LLM_MODE=fake`, different ports), checked startup on an empty database (V1~V8) and, with fictional data on screen, the gate display, generation, uncovered requirements, submission (申請), rejection (差戻し), regeneration, final approval and opening a past design, then deleted only its volume. Accounts, requirements, analysis and approval of the requirements were prepared through the API.

## Who found and who decided
- **The implementation session found**, and the owner approved:
  - A. The common data rule is appended to the end of the system prompt and could make the model ignore additional instructions and rejection (差戻し) comments (the first proposal of the implementation session was to write the exception only in the design prompt)
  - B. The requirements are locked after approval, so TC-094 cannot fail through the API alone → check by changing DB values directly
  - C. If the previous design is given without item codes, a comment that uses a code cannot be understood
  - D. Because `<` and `>` in the input are converted, there is a case that can exceed 200,000 characters → recorded as a limitation
  - Unclear points: `project_id` in the response of 032, where to link the design screen, the button when the gate is not passed, the basis of the traceability table (the snapshot)
  - Differences between the designs: `created_at`, the index of `design_items`, no code column in the snapshot
- **A separate Claude session proposed**, and the owner adopted:
  - In A, that **the common rule also has to be changed**, not only the design prompt (only two request tags; the behavior of the analysis prompt stays the same)
  - 2 prompt rules: do not choose specific products or technologies that the requirements do not name; an item referred to by title in a body must be in the answer

## AI limitations and mistakes
- The real LLM was checked by only one run of TC-100. The quality of the prompt was not evaluated repeatedly (S8), and whether additional instructions are reflected is not confirmed (the first generation had no uncovered requirement, so there was nothing to add as instructed).
- There are 12 screen designs but only 4 API designs. **0 uncovered requirements does not mean the design is complete.**
- TC-092 checks only the naming of the request tags and the wording of the common rule, not whether the model follows them.
- The 2 prompt rules, 「要確認：」 and the limit of 40 items are only in the prompt and are not validated.
- The effect of analysis prompt v0.2 was only seen in the number of candidates with notes in one run each of v0.1 and v0.2. In the repeated evaluation of S8, neither v0.1 (0/193) nor v0.2 (0/199) had notes, so no effect of v0.2 was confirmed.
- During the screen check, compose was first started without `LLM_MODE=fake`. It was noticed before any AI call, and the volume was deleted and the stack started again.
- The only automated test for the screen is the message key check (TC-013). The screen check covered the flows of PM, PMO and customer; the screen of a VIEWER was not looked at.

## Follow-up: TC-100 run (2026-12-26)
The owner ran it and it passed. It was run once with the default settings, and every AI call succeeded on the 1st attempt. 30 requirements.

| | Analysis (v0.2) | Design generation (v0.1) | Regeneration (v0.1) |
|---|---|---|---|
| Duration | 42.6 s | 33.5 s | 34.4 s |
| Input / output tokens | 3,181 / 7,255 | 4,652 / 6,066 | 10,173 / 6,554 |
| Result | 29 findings, 34 candidates | 32 items, 0 uncovered | 32 items, 0 uncovered |

- The 32 design items: SCR 12, API 4, DB 10, FLW 6
- Regeneration: for a rejection (差戻し) comment that pointed at "the error behavior of screens and processing", 22 SCR, API and FLW items changed and the 10 DB items stayed the same
- The design had no number that the requirements do not state, and 28 of the 32 items had 要確認
- Analysis candidates with notes: 5 of 39 in TC-070 (v0.1), 0 of 34 in TC-100 (v0.2). Each is one run, and the wording of the common rule also changed in between, so this cannot be called an effect of v0.2
- Planted problems: 11 of 13 found. The contradiction between REQ-022 and 023 was classified as an ambiguity, and returns were only mentioned inside another finding
- These results are from one run each, and **a separate Claude session read and judged them**
