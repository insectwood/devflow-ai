# Basic Design Document (DevFlow AI)

- Document ID: 02-basic-design
- Version: v1.10
- Status: Approved (Gate 2, 2026-12-22, approved on the Korean version; v1.1 change approved 2026-12-23; v1.2, v1.3 and v1.4 changes approved 2026-12-24; v1.5 change approved 2026-12-25; v1.6, v1.7 and v1.8 changes approved 2026-12-26; v1.9 change approved 2026-12-27; v1.10 change approved 2026-12-28)
- Parent document: 01-requirements v1.0 (approved)
- Related ADRs: ADR-0001 (theme), ADR-0002 (LLM access), ADR-0003 (workflow engine), ADR-0004 (tech stack)

## 1. Purpose and scope
This document details requirements v1.0 (REQ-001 to 014, NFR-001 to 008) to a level that can be implemented. It covers the MVP only; phases 2 and 3 appear only as room for extension. Implementation starts slice by slice after this document is approved.

Explicit limits of the MVP:
- An approved deliverable cannot be changed (no new versions, DQ-009). If a **mistake in the requirements themselves** is found during basic design, the work has to restart in a new project. This is accepted as a known limitation.
- At most 30 requirements per project (fixed after measurement, DQ-010), titles up to 100 characters, original text up to 2,000 characters.
- The input cap per call is 200,000 characters. `<` and `>` in data become 6 characters, so original texts full of such symbols, as in HTML, can exceed the cap. If this happens after approval, the requirements cannot be changed and a new project is needed. This limitation is known and accepted.
- In this document, S4 is the implementation slice "LLM adapter and orchestrator" and S5 is "AI requirement analysis". The full slice list is set in the implementation plan.
- Retired numbers: DES-SCR-005/008/010 and DES-API-005/015/031 were merged into other items or removed in v0.4 and will not be reused.

## 2. System structure
### 2.1 Structure diagram
```
[Browser: React SPA]
        │ HTTP(S)/JSON, HttpOnly cookie (HTTP for local development, HTTPS when deployed)
[Spring Boot monolith, also serves the static SPA build]
  ├ web         (REST controllers, authentication and CSRF filters, error mapping)
  ├ common      (input rules shared by several modules)
  ├ auth        (users, sign-up and login, tokens)
  ├ project     (projects, members, approval routes)
  ├ requirement (requirement CRUD)
  ├ workflow    (deliverable state transitions, approval records, segregation of duties)
  ├ agent       (common Agent interface, orchestrator, Requirement/Design Agent, prompts, schema validation)
  ├ llm         (LlmClient interface + Anthropic SDK implementation)
  ├ audit       (agent run records, call-cap counting)
  └ logging     (log masking)
        │ JDBC (Flyway)           │ HTTPS
   [PostgreSQL]              [Anthropic API]
```
Docker Compose has two services: `app` (Spring Boot including the SPA) and `db`. During development the frontend can run separately on the Vite dev server.

### 2.2 Technology choices (rationale in ADR-0004)
| Item | Choice | Grounds |
|---|---|---|
| Language / framework | Java 21, Spring Boot 4.2 | ADR-0004 |
| Persistence | Spring Data JPA + Flyway + PostgreSQL | ADR-0004 |
| Authentication | Spring Security + JWT (HttpOnly cookie) | ADR-0004, DQ-005 |
| LLM access | Own `LlmClient` + official Anthropic Java SDK | ADR-0002 |
| Workflow | Hand-written state transitions | ADR-0003 |
| Frontend | React + TypeScript (Vite) | ADR-0004 |
| Execution | Docker Compose (`app`, `db`) | NFR-005 |

### 2.3 Package rules
- Dependency direction: web -> domain services -> repository. Only `agent` depends on `llm`.
- For AI design generation the dependency direction is `agent` -> `workflow` -> `requirement` -> `project`. `workflow` does not know `agent`; it knows only the ID of the current design document.
- `common` holds only the input rules shared by several domain packages. It does not refer to any other domain package.
- `logging` only masks log output. It does not refer to any other domain package.
- Domain modules refer to each other only through service interfaces.
- **Project row lock**: every operation that changes project data first locks the `projects` row with `SELECT … FOR UPDATE` inside a short transaction and then checks the state. Changes to the same project are processed one at a time. Neither a lock nor a DB connection is held during an LLM call.
- Every query for project data filters by `project_id` (data separation, preparation for phase 3).

## 3. Screen design (DES-SCR)
UI text is Japanese and is separated into message files (`messages_ja`, `messages_en`). `en` only mirrors the key structure, and a test checks for missing keys (NFR-008, DQ-007). Dates and numbers use locale-aware formatters.

| ID | Screen | Main elements | Related REQ |
|---|---|---|---|
| DES-SCR-001 | Login and sign-up | ID/password, switch to sign-up (display name), error display | REQ-001 |
| DES-SCR-002 | Project list | My projects, create button | REQ-003 |
| DES-SCR-003 | Project detail (progress) | Status and current approval step per phase, project editing, adding/removing members (by ID), approval route editing per phase (up to 3 steps) | REQ-002, 003, 009, 014 |
| DES-SCR-004 | Requirements and AI analysis | Add/edit/delete requirements, acceptance criteria, status, run analysis, analysis history, findings, perspectives checked, adopting acceptance criteria candidates | REQ-004, 005, 006 |
| DES-SCR-006 | Approval | Target deliverable, route progress, submit/approve/reject (差戻し, with comment), history | REQ-007, 009, 010 |
| DES-SCR-007 | Design document view | Generate/regenerate (with additional instructions), design items, traceability table (unmapped items highlighted) | REQ-008, 013 |
| DES-SCR-009 | AI run log | Run list; status, tokens and validation result per attempt | REQ-011, 012 |
| DES-SCR-011 | Common header and menu | Application name, project name, user name and roles, logout, menu to move between the screens of a project (not on the login screen) | REQ-001, 002, 003 |

Common: buttons the user has no permission for are disabled, not hidden. On the approval screen (DES-SCR-006), however, operations that do not fit the status of the deliverable are not shown. The server always makes the final permission decision.

## 4. API design (DES-API)
### 4.1 Common rules
- Path prefix `/api`, JSON. Authentication uses an HttpOnly cookie carrying a JWT (`Secure`, `SameSite=Strict`; `Secure` is off in the local profile).
- State-changing requests (POST/PUT/DELETE) require a CSRF token header (FLW-006). The exceptions are signup and login, which are protected by SameSite=Strict and by accepting only the JSON content type.
- **Access control**: endpoints that take only an ID (such as `/requirements/{id}`) must resolve the resource's `project_id` and check membership and role. This check lives in one shared service (`ProjectAccess`), not in each controller.
- Non-members get 404 so that the project's existence stays hidden; members without the required role get 403.
- **Access rule for ID URLs**: reading needs membership, anything else needs PM. The only two exceptions are `POST /deliverables/{id}/approve` and `/reject` (API-027, 028): any role other than VIEWER may send them, and the role of the current step is checked after the project row is locked.
- Error responses are `{code, message_key, details?}` (§8). In the MVP, lists are returned in full without paging.
- Request and response fields are defined as DTOs in each slice's PR, and the OpenAPI document is generated from code. This document fixes the endpoints, roles and success codes. One ID is one endpoint.
- "Member" in the Allowed column is any user who belongs to the project regardless of role, including Viewer.

### 4.2 List
| ID | Method and path | Description | Success | Allowed | REQ |
|---|---|---|---|---|---|
| DES-API-001 | POST /auth/signup | Create an account | 201 | Public | REQ-001 |
| DES-API-002 | POST /auth/login | Log in, issue the JWT cookie | 200 | Public | REQ-001 |
| DES-API-003 | POST /auth/logout | Delete the cookie | 204 | Signed in | REQ-001 |
| DES-API-004 | GET /me | Current user | 200 | Signed in | REQ-001 |
| DES-API-006 | GET /projects | My projects | 200 | Signed in | REQ-003 |
| DES-API-007 | POST /projects | Create (creator = PM; default routes for both phases and both deliverables are created together as DRAFT) | 201 | Signed in | REQ-003, 014 |
| DES-API-008 | GET /projects/{id} | Detail and progress per phase | 200 | Member | REQ-003, 009 |
| DES-API-009 | PUT /projects/{id} | Edit name and description | 200 | PM | REQ-003 |
| DES-API-010 | GET /projects/{id}/members | Members and roles | 200 | Member | REQ-002 |
| DES-API-011 | POST /projects/{id}/members | Add one role to the user given by login_id (call repeatedly for several roles) | 201 | PM | REQ-002 |
| DES-API-012 | DELETE /projects/{id}/members/{userId}/{role} | Remove a role (not the last PM) | 204 | PM | REQ-002 |
| DES-API-013 | GET /projects/{id}/approval-routes | Approval routes per phase | 200 | Member | REQ-014 |
| DES-API-014 | PUT /projects/{id}/approval-routes/{type} | Replace the whole route of that phase | 200 | PM | REQ-014 |
| DES-API-016 | GET /projects/{id}/requirements | Requirement list | 200 | Member | REQ-004 |
| DES-API-017 | POST /projects/{id}/requirements | Register | 201 | PM | REQ-004 |
| DES-API-018 | PUT /requirements/{id} | Edit (only while the requirements deliverable is DRAFT) | 200 | PM | REQ-004 |
| DES-API-019 | DELETE /requirements/{id} | Delete (logical; only while the requirements deliverable is DRAFT) | 204 | PM | REQ-004 |
| DES-API-020 | POST /projects/{id}/analysis-runs | Run AI analysis (synchronous) | 201 | PM | REQ-005, 012 |
| DES-API-021 | GET /projects/{id}/analysis-runs | Analysis history | 200 | Member | REQ-006 |
| DES-API-022 | GET /analysis-runs/{id} | Analysis result (findings, perspectives checked, candidates) | 200 | Member | REQ-005 |
| DES-API-023 | POST /analysis-runs/{id}/adoptions | Adopt acceptance criteria candidates (replaces the selection per requirement) | 200 | PM | REQ-006 |
| DES-API-024 | GET /projects/{id}/deliverables | Deliverable list | 200 | Member | REQ-007, 009 |
| DES-API-025 | GET /deliverables/{id} | Deliverable detail (status, current step, remaining steps) | 200 | Member | REQ-009 |
| DES-API-026 | POST /deliverables/{id}/submit | Request approval | 200 | PM | REQ-007 |
| DES-API-027 | POST /deliverables/{id}/approve | Approve the current step | 200 | Role of the current step | REQ-007 |
| DES-API-028 | POST /deliverables/{id}/reject | Reject (差戻し, comment required) | 200 | Role of the current step | REQ-007 |
| DES-API-029 | GET /deliverables/{id}/approval-records | Approval history | 200 | Member | REQ-010 |
| DES-API-030 | POST /projects/{id}/design-runs | Generate the basic design with AI (synchronous). Optional additional instructions in the body (up to 1,000 characters) | 201 | PM | REQ-008, 009, 012 |
| DES-API-032 | GET /designs/{id} | Design document with its `project_id` (the current ID comes from API-025, past ones from the IDs in the approval history) | 200 | Member | REQ-008 |
| DES-API-033 | GET /designs/{id}/traceability | Traceability table (including unmapped requirements) | 200 | Member | REQ-013 |
| DES-API-034 | GET /projects/{id}/agent-runs | Run log list | 200 | Member | REQ-011 |
| DES-API-035 | GET /agent-runs/{id} | Run log detail | 200 | Member (input/output bodies hidden from Viewer) | REQ-011 |

`{type}` is `REQUIREMENTS` or `BASIC_DESIGN`. Only a member holding the role of the current step can approve or reject; Viewer gets 403 (REQ-002).

## 5. DB design (DES-DB)
PostgreSQL; the schema changes only through Flyway migrations. Primary keys are UUIDs, timestamps are `timestamptz`, and every table has `created_at`. Enumerations are restricted by `CHECK` constraints.

### 5.1 ERD
```
users ─< project_members >─ projects ─< approval_routes ─< approval_route_steps
                               │              └─< approval_route_changes   (append-only)
                               ├─< requirements ─< acceptance_candidates
                               ├─< deliverables ─< approval_records        (append-only)
                               │        └─────< deliverable_snapshot_items (append-only)
                               ├─< agent_runs ─< agent_run_attempts        (append-only)
                               │        ├─────< analysis_findings
                               │        └─────< agent_run_results          (append-only)
                               └─< design_documents ─< design_items >─< design_item_requirements >─ requirements
```

### 5.2 Tables
| ID | Table | Main columns | Notes |
|---|---|---|---|
| DES-DB-001 | users | id, login_id(unique), password_hash(BCrypt), display_name | NFR-001 |
| DES-DB-002 | projects | id, name, description, created_by, active_run_id (nullable), active_run_expires_at | Marks the active AI run (FLW-001) |
| DES-DB-003 | project_members | project_id, user_id, role(PM/PMO/CUSTOMER/VIEWER) | **PK(project_id,user_id,role)**. One user can hold several roles (REQ-002) |
| DES-DB-004 | approval_routes | id, project_id, deliverable_type(REQUIREMENTS/BASIC_DESIGN) | unique(project_id, deliverable_type). Route per phase (REQ-014) |
| DES-DB-005 | approval_route_steps | route_id, step_no, required_role(PM/PMO/CUSTOMER) | PK(route_id,step_no), CHECK(step_no 1..3). 1 to 3 steps per route, numbered consecutively from 1 (checked in the service). The same role may repeat |
| DES-DB-006 | approval_route_changes | id, route_id, changed_by, before_steps(jsonb), after_steps(jsonb), created_at | **Append-only**. Route change history (REQ-014) |
| DES-DB-007 | requirements | id, project_id, code (REQ-001 format), title, category(FUNCTIONAL/NON_FUNCTIONAL), original_text, acceptance_conditions, status(DRAFT/ANALYZED/APPROVED), deleted_at | unique(project_id, code). Logical deletion. Only the 3 statuses of REQ-004; locking during review is judged by the deliverable status |
| DES-DB-008 | analysis_findings | id, agent_run_id, seq, kind(MISSING/AMBIGUOUS/CONTRADICTION), severity(INFO/WARN/ERROR), description, requirement_codes(text[]) | `seq` is the order of the AI answer. Zero or more targets. An empty array means "the whole project" (a requirement is missing altogether); a contradiction can name two or more. Read-only |
| DES-DB-009 | acceptance_candidates | id, agent_run_id, seq, requirement_id, text | Whether a candidate is adopted is not stored: it is adopted when the requirement's current `acceptance_conditions` contain the same text. `seq` is the order of the AI answer. Read-only |
| DES-DB-010 | deliverables | id, project_id, type(REQUIREMENTS/BASIC_DESIGN), status(DRAFT/IN_REVIEW/APPROVED), round_no, current_step, current_design_document_id (nullable), row_version | **unique(project_id, type)** (one per phase, created with the project). row_version is used to detect that the state differs from what the screen showed |
| DES-DB-011 | deliverable_snapshot_items | id, deliverable_id, round_no, requirement_id, title, category, original_text, acceptance_conditions | **Append-only**. Content of the requirements deliverable at submission. unique(deliverable_id, round_no, requirement_id) |
| DES-DB-012 | approval_records | id, deliverable_id, round_no, design_document_id (nullable), step_no (nullable), role (nullable), actor_id, action(SUBMIT/APPROVE/REJECT), comment, created_at | **Append-only**. For SUBMIT, step_no and role are null. For the basic design, the target design document ID is always recorded. UNIQUE NULLS NOT DISTINCT(deliverable_id, round_no, step_no) |
| DES-DB-013 | agent_runs | id, project_id, agent_type, purpose, requested_by, model, input_summary, started_at | **Append-only**. Recorded before the gate and limit checks. `purpose` is a short code chosen by the agent (for example REQUIREMENT_ANALYSIS, up to 50 characters); the screen replaces codes it knows with display text |
| DES-DB-014 | agent_run_attempts | id, agent_run_id, attempt_no, failure_class(null = success), validation_message, input_tokens, output_tokens, started_at, finished_at | **Append-only**. unique(agent_run_id, attempt_no) |
| DES-DB-015 | agent_run_results | id, agent_run_id(unique), status(SUCCEEDED/FAILED/REJECTED_GATE/REJECTED_LIMIT/DISCARDED), reason_code(nullable), output_json, total_input_tokens, total_output_tokens, finished_at | **Append-only**. `reason_code` is why the run failed or was rejected (GATE_NOT_PASSED, INPUT_TOO_LARGE, LIMIT_EXCEEDED, TIME_LIMIT, INTERNAL_ERROR, or the failure class of the last attempt). When there is no result row: "running" if it matches the project's valid `active_run_id`, otherwise "interrupted" |
| DES-DB-016 | design_documents | id, deliverable_id, agent_run_id, additional_instructions (varchar 1000, nullable), created_at | Regeneration adds a new row (history is kept). `deliverables.current_design_document_id` is the current one |
| DES-DB-017 | design_items | id, design_document_id, code(DES-xxx), item_type(SCR/API/DB/FLW), title, body | unique(design_document_id, code). The server assigns code as a sequence per type |
| DES-DB-018 | design_item_requirements | design_item_id, requirement_id | PK(design_item_id, requirement_id). Source of the traceability table |

### 5.3 Foreign keys and indexes
- All FKs are `ON DELETE RESTRICT`. The only deletion used is logical deletion (requirements).
- Indexes: `project_members(user_id)`, `requirements(project_id)`, `agent_runs(project_id, started_at)`, `design_items(design_document_id)`, `design_item_requirements(requirement_id)`.
- For `agent_run_attempts`, unique(agent_run_id, attempt_no) serves as the index.
- For `approval_records`, UNIQUE NULLS NOT DISTINCT(deliverable_id, round_no, step_no) serves as the index of the history.
- Measurement conditions for NFR-006 are in §9.

### 5.4 Append-only policy (NFR-002)
Target tables: `approval_records`, `approval_route_changes`, `deliverable_snapshot_items`, `agent_runs`, `agent_run_attempts`, `agent_run_results`.
1. **Triggers**: row-level UPDATE/DELETE and statement-level TRUNCATE raise an exception.
2. **Application level**: entities have no modifying methods and repositories expose only insert and read. Hibernate `@Immutable` can silently ignore changes, so it alone is not regarded as protection.
3. **Test**: an integration test attempts UPDATE/DELETE/TRUNCATE over the application's DB connection and checks that they are refused.

Limitation: the application and Flyway use the same DB user, whose privileges could drop the triggers. Separate DB roles are phase 2 (AWS deployment).

## 6. Processing flows (DES-FLW)

### DES-FLW-001 Common AI call pipeline (orchestrator)
**A. Start (one short transaction, committed before the call)**
1. Lock the project row. If there is a valid `active_run_id`, return 409 `RUN_IN_PROGRESS`. No run is recorded because none was started.
2. Insert a row into `agent_runs` (requester, purpose, model, input summary).
3. Check the gate. On violation, record the result `REJECTED_GATE` and return 409 (with the reason and the remaining approval steps, REQ-009).
4. Set `active_run_id` and its expiry (whole-run limit + 60 seconds). Even if the application dies midway, a new run is possible after expiry.

**B. Call (outside any transaction, at most 3 attempts = 1 initial + 2 retries)**
5. Build the prompt: `backend/src/main/resources/prompts/` template + input (+ validation errors on a retry). Text written by users (original text, additional instructions, rejection comments) goes inside delimiters as data, with an explicit statement that instructions inside it do not change the output format or rules. The output language is Japanese. `prompts/` at the repository root holds the role prompts given to the AI during development; the prompts the application uses at run time are backend resources. The common rule of not following instructions inside data tags has one exception: a tag that the instructions of the system prompt name as a request. Even there, the output format and rules cannot be changed. The rejection comment and additional instructions of the basic design are such tags.
6. Check the limits (NFR-003) against the **complete prompt**, immediately before every attempt.
   - Per-call cap: a character limit for input and `max_tokens` for output (both configurable). The character limit is set in S4 by measuring the tokens-per-character ratio on the samples, and the basis is recorded. Oversized input returns 400 `INPUT_TOO_LARGE` (kept separate from 429 because waiting does not solve it).
   - Per-project daily call cap: counted from `agent_run_attempts`; a retry counts as one call. A "day" is in `Asia/Tokyo`. Exceeding it returns 429 `LIMIT_EXCEEDED`. Only one run per project executes at a time, so the count stays consistent. An attempt during which the application dies is not counted (limitation).
   - In either case the run ends as `REJECTED_LIMIT` before the first attempt and as `FAILED` before a retry.
7. Call `LlmClient`. **The SDK's automatic retries are turned off (`maxRetries(0)`).** One attempt must equal one HTTP request for the counts and logs to be correct. A test with a mock HTTP server checks that a 429 response causes exactly one request.
8. Time limits: 120 seconds per call, 240 seconds for the whole run (configurable). No retry if too little time remains. The wait before a retry follows `retry-after` if present (up to 30 seconds), otherwise 2 and then 4 seconds.
9. Validate the response and record every attempt in `agent_run_attempts`.

**C. Finish (one short transaction)**
10. Lock the project row and check again that `active_run_id` is this run and that its expiry has not passed (after the lock is obtained, with the same clock as at the start). If `active_run_id` differs (another run started after expiry) or the run has expired (even if no other run started), do not apply anything to business data, record `DISCARDED` and return 409 `RUN_DISCARDED`. Clear the mark if it is still this run's. After expiry, requirements can be changed and submitted again, so an outdated result could be saved or a document under review could change.
11. On success, save the result and record `SUCCEEDED`; otherwise record `FAILED` or `REJECTED_LIMIT` without saving business data (REQ-012). In every case, clear `active_run_id`.

While a run is active, requirement changes, candidate adoption and submission in the same project are refused with 409 `RUN_IN_PROGRESS`. This prevents saving an analysis based on outdated text and prevents the design document from changing after review has started.

| Failure class (`failure_class`) | Example | Retry |
|---|---|---|
| API_RATE_LIMIT, API_5XX, NETWORK, TIMEOUT | 429, 5xx, connection failure | Yes |
| INVALID_RESPONSE | A 2xx response that cannot be read | Yes |
| TRUNCATED | `stop_reason=max_tokens` | Yes (adding an instruction to be concise) |
| SCHEMA_INVALID | Schema violation | Yes |
| REFERENCE_INVALID | Non-existent requirement code, missing acceptance criteria candidate | Yes |
| REFUSAL | `stop_reason=refusal` | No |
| CLIENT_ERROR | Other 4xx such as authentication failure | No |

### DES-FLW-002 AI requirement analysis (REQ-005, 006)
- Precondition: the requirements deliverable is DRAFT and has at least one requirement. The target is **always every requirement in the project** (finding contradictions needs the whole set).
- Validation: each finding has `kind`, `severity`, a description and zero or more target codes. Each requirement needs at least one acceptance criteria candidate, and at least one entry in `checked_perspectives` is required.
- On success, every requirement becomes ANALYZED. Results accumulate per run and form the history.
- Adoption (API-023): **only candidates from the most recent successful run** can be adopted. The request holds the selected candidates per requirement and **replaces** `acceptance_conditions` with them. Repeating the same request gives the same result, and leaving a candidate out cancels its adoption.
- Candidates of a requirement edited after the analysis (one that is not ANALYZED) cannot be adopted, so that candidates made from the old text never become criteria of the new one (409 `REQUIREMENT_NOT_ANALYZED`).
- Editing the original text, title or category returns that requirement to DRAFT and clears its `acceptance_conditions`, so that it cannot be submitted with outdated criteria. Acceptance criteria of unedited requirements are kept across re-analysis.

### DES-FLW-003 Requesting approval (submission)
- Common: PM submits, and every role in the approval route must have at least one member.
- Requirements deliverable: there is at least one requirement, all are ANALYZED, and `acceptance_conditions` is not empty.
- Basic design deliverable: a current design document exists. `current_design_document_id` does not change after submission.
- If the conditions are not met, return 409 `SUBMIT_PRECONDITION_FAILED` (with the list of missing conditions).
- If they are met, one transaction performs DRAFT -> IN_REVIEW (step 1), the SUBMIT record and, for the requirements deliverable, the snapshot.

### DES-FLW-004 Approval state transitions, segregation of duties, locking
**Transition table**

| Current | Event | Condition | Next |
|---|---|---|---|
| DRAFT | Submit | Conditions of FLW-003 | IN_REVIEW (step 1) |
| IN_REVIEW(n) | Approve | The actor holds the role of step n, segregation of duties passes, n is not the last step | IN_REVIEW(n+1) |
| IN_REVIEW(last) | Approve | Same as above | APPROVED. **Only for the requirements deliverable**, all requirements become APPROVED |
| IN_REVIEW(n) | Reject (差戻し) | The actor holds the role of step n, comment required | DRAFT, `round_no`+1, step reset. Requirement statuses do not change (ANALYZED for the requirements deliverable, still APPROVED for the basic design deliverable) |
| APPROVED | Any change | — | 409 (DQ-009) |

**Segregation of duties (職務分掌, Q-007)**: within the same `round_no`, a user who tries to approve step n is refused if the same person approved step n-1 (409 `SEGREGATION_OF_DUTIES`). It applies to the same person even when the roles differ (for example, a user holding both PM and PMO). When a rejection starts a new round, the comparison starts over within that round. Submitters may approve their own submission. As a result, step 1 of the default route is a self-check by the PM, and effective mutual control starts at step 2 (PMO). This is an intended limitation (DQ-008).

**Test cases for segregation of duties**
1. A (PM) approves step 1 -> the same A (also PMO) tries step 2 -> 409.
2. A approves step 1 -> B (PMO) approves step 2 -> passes.
3. A approves step 1, B step 2, A (also CUSTOMER) step 3 -> passes (not consecutive).
4. A approves step 1, B rejects at step 2, in the new round A approves step 1 and A tries step 2 -> 409 (judged within the new round).
5. The route is PM -> PM (repeated role): the same person approves consecutively -> 409.
6. In round 1, A approves step 1, then the deliverable is rejected; in round 2, C (PM) approves step 1 and A (also PMO) approves step 2 -> passes (the previous approver is looked up in the same round only).

**Lock table (refusals during IN_REVIEW or APPROVED return 409 `DELIVERABLE_LOCKED`)**
| Operation | During IN_REVIEW | After APPROVED |
|---|---|---|
| Edit, delete or add requirements | Refused | Refused |
| Run AI analysis, adopt candidates | Refused | Refused |
| Regenerate the design | Refused if the design deliverable is IN_REVIEW/APPROVED | Refused |
| Change the approval route of that phase | Refused, `ROUTE_LOCKED` | Allowed (recorded in history) |
| Remove a member or role | Refused, `DELIVERABLE_LOCKED` | Allowed (never the last PM) |
| Add a member or role | Allowed (so that a missing approver can be fixed) | Allowed |
| Second submission | Refused | Refused |

Submit, approve and reject requests carry the `row_version` the screen read. After the project row is locked, a request whose value differs from the current one is refused with 409 `CONCURRENT_UPDATE`. Route and member changes are also serialized by the same project row lock. The state change and the record insertion are one transaction. Unit tests verify this table as written.

### DES-FLW-005 AI basic design generation (REQ-008, 013)
- Precondition: the requirements deliverable is APPROVED and the basic design deliverable is DRAFT (409 `DELIVERABLE_LOCKED` if IN_REVIEW or APPROVED).
- Input: the snapshot of approved requirements; on regeneration also **the previous design document (with its item codes), the codes of requirements it does not cover, the rejection comment of the round just before, and optional additional instructions from the PM**. This is how rejection reasons and unmapped requirements are resolved. The MVP has no function for people to edit design items directly.
- Validation (retryable): schema conformance, and every item refers to at least one **existing** requirement code. Item codes are assigned by the server, not the AI.
- Unmapped requirements are not treated as a failure; the design is saved and they are highlighted as **unmapped** in the traceability table (REQ-013). A non-functional requirement can be linked to an item of any relevant type.
- On failure the run ends as FAILED and the PM can run it again (Q-005 sets no limit on regeneration, within the daily call cap).
- Saving: create a new `design_documents` row with its items and update `current_design_document_id`.

### DES-FLW-006 Authentication
- Sign-up: login_id must be unique; password policy (minimum length is configurable); BCrypt (default cost 10).
- Login: on success, issue a JWT (HS256, signing key of at least 256 bits from the environment variable `JWT_SECRET`, expiry 2 hours, no refresh) in an HttpOnly, SameSite=Strict cookie. The token carries only the user ID, and **project roles are read from the DB on every request**. Failure messages do not reveal the cause.
- Limiting failed logins is deferred to phase 2 (not in the requirements).
- CSRF: Spring Security `CookieCsrfTokenRepository` (double submit). The SPA reads the token cookie and sends it as a header.
- Logout only deletes the cookie. A leaked token stays valid for up to 2 hours, and the MVP has no server-side revocation (limitation).
- Security headers use the Spring Security defaults; CORS stays closed because everything is same-origin.

### DES-FLW-007 AI output evaluation (NFR-004)
- Fixed samples: the 「受発注システム刷新」 (order management system renewal, fictional) requirement set in `tests/eval/samples/`.
- Execution: one `@Tag("eval")` test (`evalTest`), excluded from the default build and from CI, which calls the real LLM. The 30 sample requirements are registered in a new project every time.
- Repetitions and caps: 5 runs of A (analysis, prompt v0.1) and 5 runs of B (analysis v0.2 -> adoption of all candidates -> 3-step approval -> basic design generation), in turn. At most 25 AI calls including retries; no new AI run starts when fewer than 3 calls are left. The evaluation is not run again because the result is not liked.
- Prompt comparison: v0.1 is kept in the test resources and read by tests only. The application settings have no prompt version choice. The model, schema, validation and retries are those of the application settings.
- Reported values: final conformance rate (retries included), first-attempt conformance rate, format error rate, reference error rate, time, tokens and cost, and the numbers of findings, candidates and design items. API errors are counted separately. A rate is written together with its counts.
- Judging: whether the 13 problems planted on purpose were found is recorded separately as "found" and "kind also correct". A separate Claude session judges files with the version hidden, and the owner judges 2 of them and records the number of agreements. Where they differ, the owner's judgment is used.
- There is no pass threshold; values are only recorded (DQ-011). Results are kept in `docs/05-test/eval-results/`.

## 7. Agent input/output contracts (summary)
JSON schemas live in `backend/src/main/resources/schemas/` and are finalized in S5 (analysis) and S7 (design). The validation library is recorded in ADR-0002.
- Analysis output (`requirement-analysis.schema.json`): `findings[{requirement_codes[], kind, severity, description}]` (at most 60, description up to 500 characters), `acceptance_candidates[{requirement_code, text}]` (1 to 150, up to 300 characters), `checked_perspectives[]` (1 to 10, up to 100 characters). Strings of whitespace only are rejected. An answer containing NUL or an unpaired surrogate cannot be stored and counts as a schema violation.
- Design output (`basic-design.schema.json`): `items[{type, title, body, requirement_codes[]}]`. 1 to 60 items, `type` is SCR, API, DB or FLW, title 1 to 100 characters, body 1 to 800 characters, 1 to 30 requirement codes (no repetition). Codes are assigned by the server
- Common: fields not in the schema are rejected, and string lengths are capped. The UI escapes LLM text (React default, `dangerouslySetInnerHTML` prohibited).
- Output language: Japanese.

## 8. Error handling
| Situation | HTTP | code | details |
|---|---|---|---|
| Invalid input format | 400 | VALIDATION_ERROR | Per field |
| Not authenticated | 401 | UNAUTHENTICATED | |
| Member without the required role | 403 | FORBIDDEN | |
| Resource not found, or not a project member | 404 | NOT_FOUND | Existence is hidden |
| Method not allowed | 405 | METHOD_NOT_ALLOWED | |
| Unsupported content type | 415 | UNSUPPORTED_MEDIA_TYPE | |
| Gate violation | 409 | GATE_NOT_PASSED | `reason`, `remaining_steps[]` (REQ-009) |
| Lock violation | 409 | DELIVERABLE_LOCKED / ROUTE_LOCKED | |
| Submission conditions not met | 409 | SUBMIT_PRECONDITION_FAILED | List of missing conditions: `{"missing": [{"condition", "targets": []}]}` |
| Too many requirements | 409 | REQUIREMENT_LIMIT | Limit value |
| Duplicate (login_id, role already assigned) | 409 | LOGIN_ID_TAKEN / ROLE_ALREADY_ASSIGNED | |
| Removing the last PM | 409 | LAST_PM | |
| Segregation-of-duties violation | 409 | SEGREGATION_OF_DUTIES | Same person as the previous step's approver |
| Concurrent change | 409 | CONCURRENT_UPDATE | |
| Approving or rejecting a deliverable that is not in review | 409 | NOT_IN_REVIEW | |
| AI run in progress | 409 | RUN_IN_PROGRESS | |
| No requirements to analyze | 409 | NO_REQUIREMENTS | |
| Adoption from a result that is not the latest analysis | 409 | ANALYSIS_NOT_LATEST | |
| Adoption for a requirement changed after the analysis | 409 | REQUIREMENT_NOT_ANALYZED | |
| Result of an expired run | 409 | RUN_DISCARDED | Run log ID |
| Prompt exceeds the per-call cap | 400 | INPUT_TOO_LARGE | Limit value |
| Daily call cap exceeded | 429 | LIMIT_EXCEEDED | Limit value |
| API key not configured | 503 | LLM_NOT_CONFIGURED | |
| AI failure after retries | 502 | AGENT_FAILED | Run log ID |
| Unexpected error | 500 | INTERNAL_ERROR | No internal information |

Messages are returned as `message_key` and converted by the UI. Stack traces, API keys, passwords, and cookie or Authorization values never appear in responses or logs.

## 9. Non-functional requirements
| NFR | Approach | Verification |
|---|---|---|
| NFR-001 | BCrypt; keys in environment variables; `.env` excluded from git; passwords, cookies, Authorization and API keys never logged (masking filter); no secrets in `VITE_` variables | Secret scan in CI (gitleaks), unit test for log masking, grep of the build output |
| NFR-002 | §5.4 | Integration test (UPDATE/DELETE/TRUNCATE refused) |
| NFR-003 | FLW-001 step 6. Model, `max_tokens` and caps are configurable. No monthly cost cap (DQ-001) | For each of the two caps, a test that no call is made when it is exceeded |
| NFR-004 | FLW-007 | Evaluation result files |
| NFR-005 | `docker compose up` starts app + db. Values come from `.env`, copied from `.env.example`. Without `JWT_SECRET` or `DB_PASSWORD`, startup stops and shows the reason; without an API key, the application starts and only AI runs return 503. With `LLM_MODE=fake`, a fake `LlmClient` with predetermined responses that match the input shows the whole flow without a key (the model name in the log is `fake`). Compose uses HTTP, so it runs with the local profile, where the cookie's `Secure` is off. The password of the seed data (demo accounts and project) is not kept in the repository and is taken from `DEMO_PASSWORD` in `.env` | Startup in a clean environment using only the README steps |
| NFR-006 | Indexes (§5.3). Conditions: local Docker environment with 20 projects and 100 requirements in total (at most 30 per project); p95 of APIs excluding AI calls below 1 second | p95 and maximum measured by a measurement script, results recorded (TC-109) |
| NFR-007 | Seed and sample data are fictional only | Review checklist for sample and seed files |
| NFR-008 | `ja`/`en` message files, missing-key test | Test |

## 10. Preparation for phase 3 ("prepared in the MVP" items of requirements 2.3)
| Phase 3 item | Preparation in the MVP |
|---|---|
| Multilingual UI | Message keys, no hard-coded text, locale-aware date and number formatters, `ja`/`en` files |
| AI code generation and GitHub integration | Deliverable type enum, common agent interface `Agent<I,O>` (input validation -> prompt -> output type) |
| Operation with external users | Data separation per project (`project_id` in every query), per-project daily call cap |
| Parallel and conditional approval | Approval routes managed as data. Parallel steps cannot be expressed by the single `current_step` value, so per-step state rows would be needed (ADR-0003) |
| Approval deadlines and escalation | Timestamps kept in approval records |
| Multiple LLM providers | `LlmClient` interface |

## 11. Requirement traceability
### 11.1 REQ to DES
| REQ | Screen | API | DB | Flow |
|---|---|---|---|---|
| REQ-001 | SCR-001 | API-001, 002, 003, 004 | DB-001 | FLW-006 |
| REQ-002 | SCR-003 | API-010, 011, 012 | DB-003 | FLW-004 |
| REQ-003 | SCR-002, 003 | API-006, 007, 008, 009 | DB-002 | — |
| REQ-004 | SCR-004 | API-016, 017, 018, 019 | DB-007 | FLW-004 |
| REQ-005 | SCR-004 | API-020, 022 | DB-008, 009 | FLW-001, 002 |
| REQ-006 | SCR-004 | API-021, 023 | DB-008, 009, 013~015 | FLW-002 |
| REQ-007 | SCR-006 | API-024, 026, 027, 028 | DB-010, 011, 012 | FLW-003, 004 |
| REQ-008 | SCR-007 | API-030, 032 | DB-016, 017 | FLW-005 |
| REQ-009 | SCR-003, 006 | API-008, 024, 025, 030 | DB-010 | FLW-001, 004, 005 |
| REQ-010 | SCR-006 | API-029 | DB-012 | FLW-004 |
| REQ-011 | SCR-009 | API-034, 035 | DB-013, 014, 015 | FLW-001 |
| REQ-012 | SCR-009 | API-020, 030 | DB-014, 015 | FLW-001 |
| REQ-013 | SCR-007 | API-033 | DB-018 | FLW-005 |
| REQ-014 | SCR-003 | API-007, 013, 014 | DB-004, 005, 006 | FLW-004 |

### 11.2 NFR to DES
NFR-001: FLW-006, §9 / NFR-002: §5.4, DB-006, 011–015 / NFR-003: FLW-001, DB-014 / NFR-004: FLW-007 (NFR only, no REQ) / NFR-005: §2.1, §9 / NFR-006: §5.3, §9 / NFR-007: §9 / NFR-008: §3, §9.
REQ 14/14 and NFR 8/8 map to design items.

## 12. Decisions made in the design phase
| ID | Subject | Decision | Status |
|---|---|---|---|
| DQ-001 | Model and monthly cost cap (Q-001) | Sonnet only, no monthly cost cap. The per-call token cap and daily call cap remain | Decided |
| DQ-002 | User creation | Sign-up API as required by REQ-001 (+ seeded demo users). Members are added by entering a login_id | Decided |
| DQ-003 | Synchronous or asynchronous AI calls | Synchronous in the MVP, 120 seconds per call and 240 seconds in total, with progress shown on screen. Switch to asynchronous if it becomes a problem | Decided |
| DQ-004 | Spring Boot | 4.2 | Decided |
| DQ-005 | JWT storage | HttpOnly cookie + CSRF token | Decided |
| DQ-006 | DB | PostgreSQL | Decided |
| DQ-007 | Message languages | Only `ja` is filled in the MVP; `en` mirrors the key structure. The language switch is phase 3 | Decided |
| DQ-008 | Approval by the submitter | Allowed. Step 1 of the default route being a self-check by the PM is stated as an intended limitation (FLW-004) | Decided (2026-12-22) |
| DQ-009 | Changes after approval (new versions) | Not in the MVP. Problems in the basic design are resolved by feeding rejection comments and additional instructions into regeneration. If the requirements are the cause, restart in a new project (§1) | Decided (2026-12-22) |
| DQ-010 | Maximum number of requirements | 30 per project, original text up to 2,000 characters. In TC-070 (2026-12-26), 30 requirements took 51.9 seconds and 9,028 output tokens. `max_tokens` 16,000, effort medium, 120 seconds per call and 240 seconds in total stay, and the input cap is fixed at 200,000 characters. This narrows REQ-004 | Decided (2026-12-22, values fixed 2026-12-26) |
| DQ-011 | Evaluation pass threshold | None. Final and first-attempt conformance rates are only recorded, and a threshold is set once data has accumulated | Decided (2026-12-22) |
| DQ-012 | Scope reduction to fit the schedule | Screens 10 -> 7, APIs 35 -> 32, per-user and global daily caps removed, DB role separation and login attempt limits moved to phase 2, OpenAPI generated from code | Decided (2026-12-22) |

## 13. Review findings and responses
### 13.1 Round 1 (2026-12-22, 36 findings, on v0.2)
Addressed in v0.3. Round 2 judged 26 as resolved and 10 as partly resolved. The partly resolved ones were handled in 13.2 (round 1 -> round 2 numbers: 5->2, 8->20, 9->9, 14->5, 15->6 and 7, 16->8, 22->22, 23->10, 29->16, 35->24). Of those judged resolved, 19 (DB role separation) and the login attempt limit in 20 were moved back to phase 2 because of the schedule (DQ-012).

### 13.2 Round 2 (2026-12-22, 28 findings, on v0.3, separate session with Claude Opus 5.6)
| No | Severity | Response |
|---|---|---|
| 1 | High | Rejection no longer changes requirement statuses (FLW-004) |
| 2 | High | Rejection comments and additional instructions added to the regeneration input (FLW-005); the remaining limitation is stated in §1 |
| 3 | High | SDK automatic retries turned off and verified by a test (FLW-001, ADR-0002) |
| 4 | High | Changes and submission refused during a run, and the run rechecked at the end (FLW-001) |
| 5 | Medium | Lock refusals are not recorded; "running" and "interrupted" are distinguished (DB-015) |
| 6 | Medium | Per-user and global daily caps removed |
| 7 | Medium | Limits checked on the complete prompt, original text length limited, `INPUT_TOO_LARGE` separated |
| 8 | Medium | 240-second limit for the whole run; `active_run_id` instead of an advisory lock (no DB connection held during calls) |
| 9 | Medium | `approval_records.design_document_id` added |
| 10 | Medium | Adoption replaces the previous selection and accepts only the latest run; acceptance criteria are cleared when the text is edited |
| 11 | Medium | IN_REVIEW status removed from requirements |
| 12 | Medium | Item codes assigned by the server |
| 13 | Medium | A finding can target zero or more requirements |
| 14 | Medium | Enforced in API-017 (`REQUIREMENT_LIMIT`); NFR-006 conditions clarified |
| 15 | Medium | The last PM cannot be removed, each role must have a member, members can be added during review |
| 16 | Medium | ADR-0002 updated to SDK 3.x |
| 17 | Medium | Reason for choosing Java corrected in ADR-0004; Java 25 added as an alternative |
| 18 | Low | Changed to JUnit 6; statements about demand marked as the owner's judgement |
| 19 | Low | Model-specific conditions and sources added to ADR-0002 |
| 20 | Low | `source_deliverable_id` removed |
| 21 | Low | REFUSAL and CLIENT_ERROR added |
| 22 | Low | Unique constraints added; both deliverables created with the project; locking unified on the project row |
| 23 | Low | Error codes added, `INVALID_STATE` removed |
| 24 | Low | `.env.example`, behaviour when values are missing, and the local profile specified (NFR-005) |
| 25 | Low | Expiry shortened to 2 hours and described as a limitation |
| 26 | Low | Validation library recorded in ADR-0002 |
| 27 | Low | Addressed by this table |
| 28 | Low | API-024 added to the traceability table, unused permission value removed, API-022 description completed |

Among the scope reduction proposals, dropping the `en` message file was not adopted: DQ-007 had already settled on keeping its key structure, and the cost is small.

## 14. Approval history
| Version | Date | Content | Approver |
|---|---|---|---|
| v0.1 | 2026-12-22 | First draft | — |
| v0.2 | 2026-12-22 | Reflected decisions DQ-001 to 007 | — |
| v0.3 | 2026-12-22 | Addressed 36 review findings: routes per phase and their change history, multiple roles, sign-up API, traceability changed to showing unmapped requirements, run log split into 3 append-only tables, deliverable lifecycle, snapshot and lock table, segregation-of-duties rule and test cases, call caps and failure classes, authentication details, APIs renumbered to one ID per endpoint, ADR-0004 added | — |
| v0.4 | 2026-12-22 | Responded to 28 round 2 findings (§13.2), reduced scope to fit the schedule (DQ-012), decided DQ-008 to 012 | — |
| v1.0 | 2026-12-22 | Gate 2 approved, together with ADR-0002 to ADR-0004 | owner (insectwood) |
| v1.1 | 2026-12-23 | Reflected the S1 detail design: added the `auth` package to 2.1 and the 405, 415 and 500 error codes to section 8 (approved on the Korean version) | owner (insectwood) |
| v1.2 | 2026-12-24 | Reflected the S2 detail design: added the `common` package to 2.1 and 2.3 (it refers to no other domain package) (approved on the Korean version) | owner (insectwood) |
| v1.3 | 2026-12-24 | Reflected the S4 detail design: added the `logging` package to 2.1 and 2.3, added INVALID_RESPONSE to the failure table of DES-FLW-001, added `reason_code` to DES-DB-015, replaced the attempt index in 5.3 with the unique constraint, moved the schema finalization in chapter 7 to S5 and S7, and reworded the fake responses in NFR-005 (approved on the Korean version) | owner (insectwood) |
| v1.4 | 2026-12-24 | Reflected the checks made before implementing S4-2: item 10 of DES-FLW-001 also discards an expired run, and DES-DB-013 describes `purpose` (approved on the Korean version) | owner (insectwood) |
| v1.5 | 2026-12-25 | Reflected the S5 detailed design: added `seq` to DES-DB-008 and 009, removed `adopted` from DES-DB-009 (derived from the acceptance criteria of the requirement), added to DES-FLW-002 the refusal of adoption for a requirement changed after the analysis, finalized the analysis schema in section 7, added NO_REQUIREMENTS, ANALYSIS_NOT_LATEST and REQUIREMENT_NOT_ANALYZED to section 8, and stated in DES-FLW-001 where run-time prompts live (approved on the Korean version) | owner (insectwood) |
| v1.6 | 2026-12-26 | Reflected the S6 detailed design: added to 4.1 the exception to the access rule for the approve and reject URLs, to DES-DB-012 the unique constraint (which replaces the history index of 5.3), to DES-FLW-004 test case 6 of segregation of duties, and to section 8 NOT_IN_REVIEW and the details format of SUBMIT_PRECONDITION_FAILED (approved on the Korean version) | owner (insectwood) |
| v1.7 | 2026-12-26 | Reflected the S7 detailed design: fixed the limits and stated the limitation of the input cap in section 1, added to 2.3 the agent -> workflow dependency, `project_id` to the response of DES-API-032, `additional_instructions` to DES-DB-016, the exception to the common data rule to DES-FLW-001, the inputs of DES-FLW-005, finalized the design schema in section 7 and fixed DQ-010 (approved on the Korean version) | owner (insectwood) |
| v1.8 | 2026-12-26 | Reflected the S7.5 detailed design: added DES-SCR-011 to section 3; the approval screen does not show operations that do not fit the status of the deliverable (approved on the Korean version) | owner (insectwood) |
| v1.9 | 2026-12-27 | Reflected the S8 detailed design (S8-1): the repetitions, call cap, prompt comparison and judging method of DES-FLW-007 (approved on the Korean version) | owner (insectwood) |
| v1.10 | 2026-12-28 | Reflected the S8 detailed design (S8-2): in section 9, NFR-006 is measured by a script, and the password of the demo accounts of NFR-005 is `DEMO_PASSWORD` (approved on the Korean version) | owner (insectwood) |
