# Implementation Plan

- Document ID: implementation-plan
- Version: v1.2
- Status: Approved (2026-12-22, approver: owner (insectwood); v1.1 change approved 2026-12-26; approved on the Korean version)
- Parent documents: 01-requirements v1.0, 02-basic-design v1.0

## 1. How each slice proceeds
Every slice follows the same order.
1. Write a short detail design (request and response fields, validation, migration, main classes, test cases) and confirm it.
2. Implement on a branch (like `feature/s1-auth`), writing tests together with the code.
3. Open a PR and have the Reviewer (separate session) check it.
4. The owner reads the code and merges it (Gate ③). The plan was to record the detail design in the PR description in English and Japanese, but this was not done. So on 2026-12-28 it was translated and put into the repository under `docs/02-architecture/details/`.

**Common completion criteria**: tests for the REQs pass, CI succeeds, the behavior can be checked with `docker compose up`, and there are no secrets.

## 2. Slices and schedule
The dates are targets, not measured effort. They are adjusted after S0 and S1, based on actual speed.

| Target date | Slice | Content | REQ | Done when |
|---|---|---|---|---|
| 12/23 (Wed) | S0 skeleton | Spring Boot and React projects, Docker Compose, Flyway, CI | NFR-005 | An empty screen appears and CI succeeds |
| 12/24 (Thu) | S1 authentication | Signup, login, JWT cookie, CSRF. Add the `auth` package to section 2.1 of the design | REQ-001 | Tests for login success, failure and unauthenticated access pass |
| 12/25 (Fri) - 26 (Sat) | S2 projects | Projects, members and roles, approval route per process, access control | REQ-002, 003, 014 | Non-members get 404, insufficient role gets 403 |
| 12/26 (Sat) | S3 requirements | Requirement CRUD | REQ-004 | Create, edit and delete from the screen |
| 12/27 (Sun) - 28 (Mon) | S4 AI foundation | `LlmClient` (fake and real), orchestrator, validation and retry, run log, call cap | REQ-011, 012 | Retry, failure and cap tests pass with the fake LLM; one real call succeeds |
| 12/29 (Tue) | S5 AI analysis | Requirement analysis, history, adopting acceptance criteria | REQ-005, 006 | A sample requirement is analyzed and saved |
| 12/30 (Wed) - 31 (Thu) | S6 approval | Submission, multi-step approval and rejection, segregation of duties, locking, history | REQ-007, 009, 010 | The transition table and the 5 segregation tests pass |
| 1/01 (Fri) - 02 (Sat) | S7 design generation | AI basic design generation, traceability table, end-to-end check | REQ-008, 013 | Register → analyze → approve → generate design → approve works to the end |
| 12/26 (Sat) - 28 (Mon) | S7.5 screen cleanup | Common header, menu and styles, stamp boxes on the approval screen, findings grouped by severity, screen refresh after others act | (no new requirement) | Checked at 1280px and 390px; the whole flow works with the fake AI |
| 1/03 (Sun) | S8 finishing | Evaluation tests, README, demo GIF | NFR-004 | Runs from the README alone in a fresh environment |

Slice ① of the requirements corresponds to S1-S3, and slice ② to S4-S7.

## 3. Checkpoints
| When | Check | If late |
|---|---|---|
| 12/26 | S3 complete | Simplify the screens further (skip visual design) |
| 12/31 | Analysis → approval works with the fake LLM | Simplify the analysis history screen (REQ-006) |
| 1/02 | Whole flow works; no more features after this | Traceability (REQ-013) as a table only; evaluation with a single test |

When cutting, screens are reduced first. Approval rules, validation and retry, and the run log are not cut.

## 4. Preparation
- [ ] Commit the approved documents
- [x] Docker 29.2.0, JDK 21, Node.js 24, Git
- [x] Claude Code
- [ ] Anthropic API key (by S4). Billed by usage, separately from a Claude subscription. Kept only in `.env`
- [ ] Decide the Sonnet model version (S4)

## 5. Risks
| Risk | Response |
|---|---|
| S4 turns out larger than expected | Build the fake `LlmClient` first so that S5-S6 can proceed in parallel |
| Libraries not yet supporting Spring Boot 4.2 | Add all major dependencies in S0 and check the build. If blocked, decide the same day |
| Unable to explain AI-written code | Keep PRs small; read through S4 and S6 personally |

## 6. Approval history
| Version | Date | Content | Approver |
|---|---|---|---|
| v1.0 | 2026-12-22 | Approval | owner (insectwood) |
| v1.1 | 2026-12-26 | Added the S7.5 screen cleanup. The target date of S8 is unchanged (approved on the Korean version) | owner (insectwood) |
| v1.2 | 2026-12-28 | Section 1, step 4: reflected that the detailed designs were not recorded in the PR descriptions and were put into the repository (approved on the Korean version) | owner (insectwood) |
