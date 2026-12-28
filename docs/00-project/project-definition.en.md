# Project Definition (v0.2)

## 1. Purpose
Prove AI utilization and AI orchestration skills through a working system and its documents. The portfolio supports a move to Japanese SI / web development roles and an expansion toward PMO and team-lead roles.

## 2. Concept
**A business system in which AI agents run the Japanese SI phases (requirements -> basic design -> test design) and a human approves at each phase gate.**
- Agents: Requirement / Design / QA (an Orchestrator handles phase transitions and validation)
- Without approval, the next phase stays locked (human-in-the-loop)
- AI decisions, retries, approval history and cost are all stored
- The development process itself follows the same method (role separation, approval gates), and the evidence is kept in git
- The test design phase and the QA agent are phase 2 (outside the MVP scope)

## 3. Target audience
- Hiring managers for SI / web development roles: tech stack and design quality
- Interviewers for PMO / leader roles: phase management, traceability, approval history, quality metrics

## 4. MVP scope (until 2027-01-03)
| Included | Content |
|---|---|
| Slice 1 | Authentication (JWT), project creation, requirement registration |
| Slice 2 | AI requirement analysis (flag gaps and ambiguity), AI basic design generation, human approval and rejection, approval history |
| Common | Agent execution log (time, retries, validation result), Docker Compose run, GitHub Actions CI |
| Documents | Requirements, basic design, ERD, API spec, traceability table, ADRs. No separate test plan document is made: tests were defined in the test section of each detailed design, and the results are in the traceability table and the test report. Risks are managed in section 8 of this document |

## 5. Out of scope (phase 2, listed in the README roadmap)
- AWS deployment (ECS Fargate, RDS, S3, CloudFront) and Terraform
- QA agent (automatic test case generation) and automatic requirement-test tracing
- Progress, issue and risk dashboard
- In-app AI code generation and GitHub integration

## 6. Success criteria
- [ ] Runs locally with `docker compose up` and can be demonstrated
- [ ] Requirement -> AI analysis -> design generation -> approval (or rejection) works, and the next phase is blocked without approval
- [ ] All documents and the traceability table are in git, and the PR history shows the review process
- [ ] CI passes and core logic has tests
- [ ] The README has an overview, architecture, run instructions, a demo GIF, the roadmap and how AI is used

## 7. Schedule (2 hours per day, a bit more on weekends)
| Period | Content |
|---|---|
| 12/20-21 | Repository, rule files, fix the requirements document (Gate 1) |
| 12/22-25 | Architecture, ERD and API design documents, AI review, fix the design (Gate 2) |
| 12/27-28 | Docker Compose, CI, slice 1 |
| 12/29-1/02 | Slice 2 (AI analysis, design generation, approval gate) |
| 1/03 | Organize test results, README, demo GIF, review of the risks in section 8 |

Always keep the project in a "could be submitted if I stopped now" state. If the schedule slips, reduce the scope of slice 2, not the documents.

## 8. Main risks (managed in this document)
| ID | Risk | Response | Result (2026-12-28) |
|---|---|---|---|
| RISK-001 | Unfinished because scope is too large | Fix the MVP at 2 slices; stay in a submittable state | Resolved: REQ-001~014 of the MVP scope are implemented (traceability v1.15) |
| RISK-002 | Unstable LLM output | JSON schema validation, retries, fixed demo scenario | Remaining: the 10 analyses and 5 design generations of the repeated evaluation passed validation at the first attempt, but one planted contradiction was not classified as a contradiction in any of the 10 analyses |
| RISK-003 | Looks like a thin "API wrapper" | State machine, approval history, execution log, prompt versions, evaluation set | Remaining: approval history, execution log, prompt versions v0.1 and v0.2 and evaluation results are implemented and recorded. How a reader sees it has not been checked |
| RISK-004 | Cost | Low-cost model, token cap, call limits | Remaining: the computed cost of the real AI calls whose tokens are recorded is about 1.84 dollars in total (TC-070 0.14, TC-100 0.23, repeated evaluation 1.20, demo recording 0.27; 2 dollars input and 10 dollars output per million tokens). TC-040, whose tokens were not kept, is excluded. The demo recording exceeded the approved estimate of about 0.24 dollars |
| RISK-005 | Cannot explain the work | Write ADRs in my own words; read core logic before merging | Remaining. The drafts of the ADRs and designs were written by AI, and the owner chose and approved. Preparation to explain the core code in my own words continues. |
| RISK-006 | Framework churn | Isolate behind an LLM adapter layer | Remaining: LLM calls are isolated behind an own `LlmClient` (ADR-0002) |
| RISK-007 | Frontend burden | Minimal UI (list, detail, approve button, history) | Resolved: the MVP screens are implemented and were checked at 1280px and 390px (TC-104). There are no automated tests of screen components |
| RISK-008 | Employer information leaking in | All sample data is fictional | Remaining: TC-112 (2026-12-28, 413 tracked files) found nothing. Files added afterwards still need checking |

## 9. Open decisions
- Exact Sonnet model version (fixed when implementation starts)
- The detailed structure of the README (decide once work has accumulated)

## 10. Change history
| Version | Date | Content | Approver |
|---|---|---|---|
| v0.1 | 2026-12-21 | Initial plan | — |
| v0.2 | 2026-12-28 | Changed from the initial plan (v0.1): decided not to make the test plan document and the separate risk register in the MVP document list, and aligned sections 4, 7 and 8. Stated in section 2 that test design and the QA agent are phase 2. Added the result column to section 8 (approved on the Korean version) | owner (insectwood) |
