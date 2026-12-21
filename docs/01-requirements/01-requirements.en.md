# Requirements Document (Approved)

| Item | Content |
|---|---|
| Project name | DevFlow AI (working title) |
| Version | v1.0 (Approved) |
| Created on | 2026-12-21 |
| Author | AI: Analyst / Confirmed by: owner |
| Status | Approved (Gate 1, 2026-12-21) |

## 1. Purpose and background
- Purpose: build a business system in which AI agents run the Japanese SI phases (requirements -> basic design -> test design) and a human approves at each phase.
- Goal (assumed): within the period, show AI phase orchestration with approval gates in a working form.
- Evaluation criterion (assumed): an interviewer can understand the agent role separation, approval history, requirement traceability and execution logs from the documents alone, without reading code.
- Period: 2026-12-20 to 2027-01-03. Details are in `project-definition`.

## 2. Scope
### 2.1 In scope (MVP)
- Slice 1: authentication, project and role management, requirement registration
- Slice 2: AI requirement analysis, AI basic design generation, sequential multi-step approval and rejection (差戻し) with a per-project approval route, phase gate, approval history, agent execution log, requirement-design traceability table

### 2.2 Out of scope: planned for phase 2
- AWS deployment and Terraform
- QA agent (automatic test case generation) and automatic requirement-test tracing
- Progress, issue and risk dashboard

### 2.3 Out of scope: planned for phase 3 (expansion ideas)
These are not committed schedules; they show that the MVP design does not block later expansion. The right-hand column is what the MVP design prepares in advance, and the design document will re-check that it is reflected.

| Item | Content | Prepared in the MVP |
|---|---|---|
| Multilingual UI | Add English and Korean screens | UI text separated into message files (NFR-008); locale handling of dates and numbers |
| AI code generation and GitHub integration | A Development Agent generates code from the approved design up to a PR, and a human merges it | Agents designed behind a common interface; approval gate and execution log reused as they are |
| External user operation | Customer invitations, sign-up policy, usage limits and billing units | Data separated per project; call limits introduced (NFR-003) |
| Parallel and conditional approval | E.g. simultaneous approval by PMO and Legal, branching by amount | Approval routes managed as data, not code (REQ-014) |
| Approval deadlines and escalation | Notification after a deadline, escalation to a higher role | Time stored in the approval history (REQ-010); approval steps defined by role |
| Multiple LLM providers | Model switching and comparison, cost optimization | LLM calls hidden behind an adapter (design principle) |

## 3. Functional requirements
Priority: High = the MVP does not hold without it; Medium = can be simplified if the schedule slips.

| ID | Name | Overview | Priority | Acceptance criteria |
|---|---|---|---|---|
| REQ-001 | Login | A user creates an account and logs in. Authentication uses JWT. | High | Logging in with correct credentials issues a token; wrong credentials are rejected. Calling a protected API without a token returns 401. |
| REQ-002 | Project roles | Each project assigns users one or more of the roles PM, PMO, Customer and Viewer. | High | A Viewer cannot approve or reject (403). Approval authority belongs only to users whose role is specified in the approval route. |
| REQ-003 | Project management | Create, update and view projects. The creator automatically becomes PM. | High | A created project appears in the list, and projects the user has no permission for are not shown. On creation, the default approval route (PM -> PMO -> Customer) is set. |
| REQ-004 | Requirement registration | Register, update, delete and view requirements in a project, each with a title, a category (functional / non-functional) and the original text (free text). Each requirement has a status (draft / analyzed / approved). | High | A requirement registered with a title, category and original text can be viewed in the project, and an approved requirement cannot be edited. Acceptance criteria are not entered; the AI proposes them. |
| REQ-005 | AI requirement analysis | The Requirement Agent analyzes requirements, points out gaps, ambiguity and contradictions, proposes acceptance criteria candidates for each requirement, and stores the result in a structured form (JSON). | High | Running the analysis stores and displays findings per item (target requirement, type, description) and acceptance criteria candidates (at least one per requirement). If there are no findings, "none" and the viewpoints checked are displayed. |
| REQ-006 | Reflecting analysis results | A person reviews the findings, supplements the requirements and re-runs the analysis. | Medium | After supplementing and re-analyzing, the new result is kept as history together with the previous result. |
| REQ-007 | Phase approval and rejection (差戻し) | The person in charge of each step of the approval route approves, in order, the phase deliverable (all requirements, basic design document), or rejects it (差戻し) with a comment. | High | Only the person in charge of the current step can approve or reject. When the last step approves, the deliverable's status becomes approved. A rejection at any step requires a comment; the deliverable returns to draft and the approval steps start over from the beginning. The same user cannot approve different steps of one deliverable consecutively (Q-007). |
| REQ-008 | AI basic design generation | The Design Agent generates a basic design document from the approved requirements. Each design item states the REQ it corresponds to. | High | Generation works only when approved requirements exist, and the result contains design items and their REQ mapping. |
| REQ-009 | Phase gate | The AI run of the next phase is blocked unless the approval route of the previous phase is fully completed. | High | Requesting design generation for a project whose requirements are not approved, or only partially approved, is rejected, and the reason and the remaining approval steps are displayed. |
| REQ-010 | Approval history | Store and view who approved or rejected what, when, at which step and in which role, the result and the comment. | High | Every approval and rejection appears in the history in chronological order with its step number and role. The history cannot be edited or deleted. |
| REQ-011 | Agent execution log | For each agent run, store and view the start and end time, the model used, an input summary, the retry count, the validation result and the token usage. | High | A log is recorded every time an analysis or generation runs, and it can be checked on screen. |
| REQ-012 | Output validation and retry | Validate agent output against a JSON schema and retry up to a set number of times on failure. If it still fails, record the run as failed. | High | Output that does not match the schema is retried; when the limit is exceeded, the failed status and the reason are recorded in the log. |
| REQ-013 | Requirement-design traceability table | Show, for each requirement, the corresponding design items, and flag requirements without a correspondence. | Medium | After a design document is generated, the traceability table is displayed, and REQs without a correspondence are highlighted as "unmapped". |
| REQ-014 | Approval route settings | Set the approval route per phase (requirements, basic design) for each project. A route is an ordered list of roles (up to 3 steps); the default is PM -> PMO -> Customer. | High | The PM can edit the route, and changes are kept in the history. The route of a deliverable whose approval is in progress cannot be changed. The number of steps is limited to 1-3. |

## 4. Non-functional requirements
| ID | Category | Requirement | Acceptance criteria |
|---|---|---|---|
| NFR-001 | Security | Passwords are stored as hashes. The LLM API key is handled only as a server environment variable and is not exposed to the browser or git. | There are no plaintext passwords in the DB, and no API key is detected in the repository or the frontend bundle. |
| NFR-002 | Auditability | The approval history and agent execution log are append-only and cannot be edited or deleted. | No update or delete API exists for these tables, and the data access layer also prevents it. |
| NFR-003 | Cost control | Set a token limit per LLM call and a call-count limit per project per day. | A call that would exceed a limit is not executed, and the reason is displayed. |
| NFR-004 | Evaluability | The quality of AI output can be evaluated repeatedly with a fixed set of sample inputs. | Running the sample set shows the schema conformance rate as a number. |
| NFR-005 | Ease of running | It runs locally with a single `docker compose up`. | On a fresh environment, following only the README steps opens the screen. |
| NFR-006 | Performance | General API responses, excluding AI calls, aim for within 1 second. | With sample data, the main read APIs respond within 1 second. |
| NFR-007 | Data | All sample data is fictional. No real company or personal information is used. | There is no real information in the repository's data or documents. |
| NFR-008 | Multilingual readiness | UI text is separated into message files so that it can be extended to multiple languages. The MVP provides Japanese only. | Screen text is loaded from message files and is not written directly in the source code. |

## 5. Assumptions and constraints
- The sample project theme is "Order Receiving and Placing System Renewal" (受発注システム刷新, fictional).
- The LLM is, by default, from the Anthropic Sonnet family. The concrete model version and the monthly cost cap are decided at the design stage (Q-001).
- Demonstration is based on local execution, and the users are the owner and demo accounts (one each for the PM, PMO and Customer roles).
- UI text is Japanese; deliverable documents are Korean (for approval) and then English and Japanese (for publication).
- Because time is limited, out-of-scope items are postponed to later phases.

## 6. Open questions
| No | Content | Related ID | Answer | Status |
|---|---|---|---|---|
| Q-001 | Which LLM provider and model, and what monthly cost cap? | NFR-003, REQ-011 | Use the Anthropic Sonnet family by default. The monthly cost cap is decided at the design stage. | Carried over to design |
| Q-002 | Is a single approver (the owner) enough, or is multi-step approval (e.g. PM -> customer) needed? | REQ-002, REQ-007, REQ-014 | Adopt sequential multi-step approval. The default route is PM -> PMO -> Customer (up to 3 steps, set per project). REQ-014 was added. | Resolved |
| Q-003 | Is free text (original text) enough for requirement input, or should it be structured as a form (title, description, acceptance criteria)? | REQ-004 | Option A: title + category (functional / non-functional) + original text. The AI proposes acceptance criteria (REQ-005). | Resolved |
| Q-004 | Is reading the generated basic design on the app screen enough, or is a Markdown download needed too? | REQ-008 | Displaying it on the app screen is enough. Download is for phase 2. | Resolved |
| Q-005 | What limits for the number of regenerations after a rejection and for retries? (Proposal: 2 retries, unlimited regeneration) | REQ-012, NFR-003 | As proposed: 2 retries, unlimited regeneration. | Resolved |
| Q-006 | Should the demo sample project theme be "Order Receiving and Placing System Renewal" (fictional)? | REQ-003 | Use "Order Receiving and Placing System Renewal" (fictional). | Resolved |
| Q-007 | Should the same user be prevented from approving consecutive, different approval steps of one deliverable (segregation of duties)? The demo uses three role-based accounts. | REQ-007 | Prevent it (confirmed together with the approval, as assumed in the draft). | Resolved |

## 7. Approval history
| Date | Approver | Content |
|---|---|---|
| 2026-12-21 | owner (insectwood) | Gate 1 approved (based on the Korean version v0.3, on which approval is given). Q-007 confirmed as assumed in the draft. Q-001 (monthly cost cap) carried over to the design phase. |

## 8. Change history (draft stage)
| Version | Date | Content |
|---|---|---|
| v0.1 | 2026-12-21 | First draft |
| v0.2 | 2026-12-21 | Introduced sequential multi-step approval routes (changed REQ-002, 003, 007, 009, 010; added REQ-014); fixed requirement input as title, category and original text with AI-proposed acceptance criteria (REQ-004, 005); fixed the sample theme; reflected answers to Q-001, 004, 005; added Q-007 |
| v0.3 | 2026-12-21 | Split out-of-scope items into phase 2 (2.2) and phase 3 / expansion ideas (2.3); moved multilingual UI and external user operation to phase 3; added NFR-008 (multilingual readiness) |
| v1.0 | 2026-12-21 | Gate 1 approved. Q-007 confirmed; status changed to approved |
