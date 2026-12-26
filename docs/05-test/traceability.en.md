# Traceability Matrix (DevFlow AI)

- Document ID: traceability
- Version: v1.11
- Status: Approved (2026-12-27, approved on the Korean version)
- Parent documents: 01-requirements v1.0, 02-basic-design v1.8
- TCs not run: none
- TC-104 and TC-105: checked by eye by the owner on 2026-12-27 and passed. Check stack (fake AI), Chrome, 1280px and 390px, PM, PMO, customer and VIEWER. Saving while offline was also checked
- TC-100 (live): run by the owner on 2026-12-26 and passed. For the numbers, see the S7 AI usage log
- TC-040 and TC-070 (live): run by the owner on 2026-12-26 and passed. The output numbers of TC-040 were not kept. For the numbers of TC-070, see the S5 AI usage log

## 1. Functional requirements
| REQ | Status | DES | Implementation | TC |
|---|---|---|---|---|
| REQ-001 | Implemented (S1) | DES-SCR-001, DES-API-001~004, DES-DB-001, DES-FLW-006, DES-SCR-011 | `auth` package, `AuthController`, `MeController`, `JwtCookieFilter`, `LoginPage`, `ProjectListPage`, `Layout` | TC-001~007, TC-012, TC-024, TC-104 |
| REQ-002 | Implemented (S2, S3, S6): adding and removing roles, access control (including APIs that take only an ID), the approval permission of the role of the current step, and refusing approval by a Viewer | DES-SCR-003, DES-API-010~012, DES-DB-003, DES-API-027~028, DES-FLW-004, DES-SCR-011 | `project` package (`MemberService`, `ProjectAccess`), `MemberController`, `ProjectAccessInterceptor`, `MemberSection`, `DeliverableController`, `Layout` | TC-016~019, TC-021, TC-027, TC-028, TC-034, TC-078, TC-096, TC-104 |
| REQ-003 | Implemented (S2) | DES-SCR-002~003, DES-API-006~009, DES-DB-002, DES-DB-010, DES-SCR-011 | `ProjectService`, `ProjectController`, `DeliverableService`, `ProjectListPage`, `ProjectPage`, `Layout` | TC-014~017, TC-023, TC-024, TC-104 |
| REQ-004 | Implemented (S3, S4-2, S5: ANALYZED after an analysis). The refusal during an AI run was checked with a real active-run mark. The lock during and after review was checked by changing DB values; it was also checked with real submissions and approvals (S6). APPROVED on the final approval (S6) | DES-SCR-004 (requirements part), DES-API-016~019, DES-DB-007, DES-FLW-001, DES-FLW-002, DES-FLW-004 | `requirement` package, `RequirementController`, `ProjectAccessInterceptor`, `RequirementPage`, `RequirementItem`, `RequirementForm` | TC-025~027, TC-029~033, TC-053, TC-057, TC-060, TC-066, TC-074, TC-079, TC-104 |
| REQ-005 | Implemented (S5). Checked with fake and test responses. Checked with the real AI by TC-070 (run by the owner on 2026-12-26, passed, prompt v0.1). v0.2 (S7) was checked by TC-100 (run by the owner on 2026-12-26, passed) | DES-SCR-004, DES-API-020, DES-API-022, DES-DB-008, DES-FLW-001, DES-FLW-002 | `agent.analysis` package, analysis prompt v0.2 and JSON schema, `V6__create_analysis.sql`, `AnalysisController`, `AnalysisSection`, `AnalysisResult` | TC-057~062, TC-067~069, TC-070 (live, passed), TC-100 (live, passed), TC-103, TC-104 |
| REQ-006 | Implemented (S3, S5): analysis history, adoption of candidates, and returning an edited requirement to DRAFT with its acceptance criteria cleared. The refusal during and after review was checked by changing DB values; it was also checked with real submissions and approvals (S6) | DES-SCR-004, DES-API-021, DES-API-023, DES-DB-007, DES-DB-009, DES-FLW-002 | `agent.analysis` package, `Requirement`, `RequirementService`, `AnalysisController`, `AnalysisSection`, `CandidateGroup` | TC-029, TC-062~067, TC-079, TC-104 |
| REQ-007 | Implemented (S6): submission, step-by-step approval, rejection (差戻し), segregation of duties, locking and snapshots. The basic design was also checked through the same flow with a generated design document (S7) | DES-SCR-006, DES-API-024, DES-API-026~028, DES-DB-010~012, DES-FLW-003~004 | `workflow` package (`Deliverable`, `ApprovalService`, `SubmissionCheck`), `DeliverableController`, `ProjectAccess`, `V7__create_approval.sql`, `DeliverablePage`, `ApprovalActions` | TC-071~082, TC-085, TC-097, TC-101~102, TC-104~105 |
| REQ-008 | Implemented (S7): AI generation and regeneration (reflecting the previous design, uncovered codes, the rejection (差戻し) comment and additional instructions), and viewing of the design document. Checked once with the real AI by TC-100 (run by the owner on 2026-12-26, passed) | DES-SCR-007, DES-API-030, DES-API-032, DES-DB-016~017, DES-FLW-005 | `agent.design` package, design prompt v0.1 and JSON schema, `DesignWorkflowService`, `DesignController`, `V8__create_designs.sql`, `DesignPage`, `PastDesignPage`, `DesignView` | TC-087, TC-089~090, TC-092~098, TC-100 (live, passed), TC-104 |
| REQ-009 | Implemented (S4-2, S6, S7): design generation is refused and recorded while the requirements are not approved, and the remaining approval steps are shown in the API and on screen | DES-SCR-003, DES-SCR-006, DES-SCR-007, DES-API-024~025, DES-API-030, DES-FLW-001, DES-FLW-004 | `agent` package (`GateViolation`, `AgentOrchestrator`), `ApprovalQueryService`, `RouteSection`, `ApprovalProgress`, `BasicDesignAgent`, `DesignPage` | TC-048, TC-084, TC-086, TC-088, TC-104 |
| REQ-010 | Implemented (S6): records and shows the history of submissions, approvals and rejections (差戻し) per round | DES-SCR-006, DES-API-029, DES-DB-012 | `ApprovalRecord`, `ApprovalQueryService`, `DeliverableController`, `ApprovalHistory` | TC-075, TC-083, TC-085, TC-097, TC-104 |
| REQ-011 | Implemented (S4-1, S4-2, S5): records and views runs, attempts, results and token usage. The analysis agent (S5) and the design agent (S7) are connected | DES-SCR-009, DES-API-034~035, DES-DB-013~015, DES-FLW-001 | `llm`, `audit`, `agent` packages, `AgentRunController`, `ProjectAccessInterceptor`, `AgentRunPage`, `AgentRunItem` | TC-036, TC-040 (live, passed), TC-041, TC-048, TC-053, TC-057, TC-088, TC-104 |
| REQ-012 | Implemented (S4-1, S4-2, S5): failure classification, retries, format and reference validation, time limits, active-run mark and discarding. The schema and reference rules of the analysis agent (S5) and the design agent (S7) are implemented | DES-FLW-001, DES-DB-014~015 | `llm` package, `agent` package (`AgentOrchestrator`, `OutputValidator`, `PromptData`), `ProjectService` (active-run mark) | TC-035~036, TC-042~044, TC-046~047, TC-049~051, TC-055~056, TC-058~059, TC-090, TC-098, TC-104 |
| REQ-013 | Implemented (S7): traceability table of the design items for each requirement, with uncovered ones marked | DES-SCR-007, DES-API-033, DES-DB-018, DES-FLW-005 | `DesignService`, `DesignController`, `DesignView` | TC-091~092, TC-099, TC-100 (live, passed), TC-104 |
| REQ-014 | Implemented (S2). The lock during review was checked by changing the DB value; it was also checked with real submissions and approvals (S6) | DES-SCR-003, DES-API-007, DES-API-013~014, DES-DB-004~006, DES-FLW-004 | `ApprovalRouteService`, `ApprovalRouteController`, `RouteSection` | TC-014, TC-020~022, TC-079, TC-084, TC-104 |

## 2. Non-functional requirements
| NFR | Status | DES | Implementation | TC | Remaining |
|---|---|---|---|---|---|
| NFR-001 | Partial (S1, S4-1, S4-2, S5) | DES-FLW-006, DES-DB-001 | BCrypt, keys in environment variables, input values not logged, CSRF, gitleaks in CI, log masking (`logging` package), no original text in the run log (input summary, validation messages), bodies hidden from VIEWER | TC-001, TC-008, TC-009, TC-011, TC-039, TC-053, TC-056, TC-067 | grep of the build output |
| NFR-002 | Implemented (S2, S4-2, S6) | DES-DB-006, DES-DB-011~015 | Append-only triggers on the approval route history and the 3 run log tables, repositories that only insert and read, triggers and unique constraints of the approval records and snapshots | TC-022, TC-052, TC-082 | Separate DB users (phase 2, basic design 5.4) |
| NFR-003 | Implemented (S4-1, S4-2, S7) | DES-FLW-001 | One call = one HTTP request, configurable model, `max_tokens` and caps, input and daily cap check immediately before every call, caps fixed by measurement (input 200,000 characters) | TC-035, TC-037, TC-045, TC-068, TC-070 (live, passed), TC-094 | Measuring time and cost with long original texts (the TC-070 samples are short) |
| NFR-004 | Not implemented | | | | |
| NFR-005 | Partial (S0, S1, S4-1, S4-2, S5, S7) | DES-FLW-001 | Docker Compose, `DB_PASSWORD` and `JWT_SECRET` required, startup without an API key, fake LLM mode (fake responses for analysis and design), 503 for AI runs without a key | TC-010, TC-038, TC-054, TC-069, TC-099 | demo data, check in a clean environment using only the README |
| NFR-006 | Partial (S2, S3, S4-2, S7) | DES-DB-003, DES-DB-007, DES-DB-011~012, DES-DB-013~014, DES-DB-017~018 | Indexes on `design_items(design_document_id)`, `design_item_requirements(requirement_id)`, `project_members(user_id)`, `requirements(project_id, code)`, `agent_runs(project_id, started_at)` and `agent_run_attempts(agent_run_id, attempt_no)`, unique constraints of the approval records and snapshots |  | Other indexes, response time measurement |
| NFR-007 | Not implemented | | | | |
| NFR-008 | Partial (S1~S7) | DES-SCR-001~004, DES-SCR-006~007, DES-SCR-009 | `messages_ja`, `messages_en`, date and number formatting (`messages/format.ts`) | TC-013 | Language switching is phase 3 |

## 3. Approval history
| Version | Date | Content | Approver |
|---|---|---|---|
| v1.0 | 2026-12-23 | Traceability up to S1 (approved on the Korean version) | owner (insectwood) |
| v1.1 | 2026-12-24 | Reflected S2: updated REQ-002, 003, 014 and NFR-002, 006, 008 (approved on the Korean version) | owner (insectwood) |
| v1.2 | 2026-12-24 | Corrected the REQ-001 row: replaced `HomePage` with `ProjectListPage` in the implementation and added TC-024 (approved on the Korean version) | owner (insectwood) |
| v1.3 | 2026-12-24 | Reflected S3: updated REQ-002, 004, 006 and NFR-006, 008 (approved on the Korean version) | owner (insectwood) |
| v1.4 | 2026-12-24 | Reflected S4-1: updated REQ-011, 012 and NFR-001, 003, 005 (approved on the Korean version) | owner (insectwood) |
| v1.5 | 2026-12-25 | Reflected S4-2: updated REQ-004, 009, 011, 012 and NFR-001~003, 005, 006, 008 (approved on the Korean version) | owner (insectwood) |
| v1.6 | 2026-12-25 | Reflected S5: updated REQ-004~006, 011, 012 and NFR-001, 003, 005, 008 (approved on the Korean version) | owner (insectwood) |
| v1.7 | 2026-12-26 | Reflected S6: updated REQ-002, 004, 006, 007, 009, 010, 014 and NFR-002, 006, 008 (approved on the Korean version) | owner (insectwood) |
| v1.8 | 2026-12-26 | Reflected S7: updated REQ-002, 005, 007~013 and NFR-003, 005, 006, 008, and the results of TC-040 and TC-070 (approved on the Korean version) | owner (insectwood) |
| v1.9 | 2026-12-26 | Reflected the result of TC-100: updated REQ-005, 008, 013 (approved on the Korean version) | owner (insectwood) |
| v1.10 | 2026-12-26 | Reflected S7.5: DES-SCR-011, TC-101~105 (approved on the Korean version) | owner (insectwood) |
| v1.11 | 2026-12-27 | Reflected the results of the checks of TC-104 and TC-105 (approved on the Korean version) | owner (insectwood) |
