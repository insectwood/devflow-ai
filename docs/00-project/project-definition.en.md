# Project Definition (v0.1)

## 1. Purpose
Prove AI utilization and AI orchestration skills through a working system and its documents. The portfolio supports a move to Japanese SI / web development roles and an expansion toward PMO and team-lead roles.

## 2. Concept
**A business system in which AI agents run the Japanese SI phases (requirements -> basic design -> test design) and a human approves at each phase gate.**
- Agents: Requirement / Design / QA (an Orchestrator handles phase transitions and validation)
- Without approval, the next phase stays locked (human-in-the-loop)
- AI decisions, retries, approval history and cost are all stored
- The development process itself follows the same method (role separation, approval gates), and the evidence is kept in git

## 3. Target audience
- Hiring managers for SI / web development roles: tech stack and design quality
- Interviewers for PMO / leader roles: phase management, traceability, approval history, quality metrics

## 4. MVP scope (until 2027-01-03)
| Included | Content |
|---|---|
| Slice 1 | Authentication (JWT), project creation, requirement registration |
| Slice 2 | AI requirement analysis (flag gaps and ambiguity), AI basic design generation, human approval and rejection, approval history |
| Common | Agent execution log (time, retries, validation result), Docker Compose run, GitHub Actions CI |
| Documents | Requirements, basic design, ERD, API spec, test plan, traceability table, ADRs, risk register |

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
| 1/03 | Organize test results, README, demo GIF, risk register |

Always keep the project in a "could be submitted if I stopped now" state. If the schedule slips, reduce the scope of slice 2, not the documents.

## 8. Main risks (managed in a separate risk register)
| ID | Risk | Response |
|---|---|---|
| RISK-001 | Unfinished because scope is too large | Fix the MVP at 2 slices; stay in a submittable state |
| RISK-002 | Unstable LLM output | JSON schema validation, retries, fixed demo scenario |
| RISK-003 | Looks like a thin "API wrapper" | State machine, approval history, execution log, prompt versions, evaluation set |
| RISK-004 | Cost | Low-cost model, token cap, call limits |
| RISK-005 | Cannot explain the work | Write ADRs in my own words; read core logic before merging |
| RISK-006 | Framework churn | Isolate behind an LLM adapter layer |
| RISK-007 | Frontend burden | Minimal UI (list, detail, approve button, history) |
| RISK-008 | Employer information leaking in | All sample data is fictional |

## 9. Open decisions
- Spring AI vs LangChain4j (compare at design time and decide by ADR)
- Which LLM and model, and the monthly cost cap
- The detailed structure of the README (decide once work has accumulated)
