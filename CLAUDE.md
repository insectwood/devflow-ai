# CLAUDE.md — DevFlow AI working rules

The AI reads this file first at the start of every session and follows the rules below.
(A Korean reading copy for the owner is kept locally as `CLAUDE.ko.md`; it is not committed.)

## 1. Project overview
- Name: DevFlow AI
- One line: a business system in which AI agents draft requirements analysis and basic design, the upstream phases of Japanese SI, and a human approves at each phase gate. This is the MVP scope; test design is Phase 2.
- Purpose: a portfolio that demonstrates AI utilization and AI orchestration skills. Audience: hiring managers for Japanese SI / web development roles, and interviewers for PMO / team-lead roles.
- Deadline: 2027-01-03 (MVP). Scope details: `docs/00-project/project-definition.en.md`.

## 2. Languages and document versions
- Conversation with the owner: Korean.
- Every deliverable document exists in three versions:
  - `name.ko.md` — Korean. **The draft and approval version.** It is written first; the owner reads and approves it. **For the owner only: never commit it** (`*.ko.md` is in `.gitignore`), and never link to it from committed files.
  - `name.en.md` — English. Produced only **after** the owner approves the Korean version. Committed to git.
  - `name.ja.md` — Japanese. Produced after approval, together with the English version. Committed to git.
- Order: write `ko` -> the owner reviews and approves `ko` -> produce `en` and `ja` -> run `scripts/check-doc-parity.sh`. Never produce `en` or `ja` from an unapproved draft. When asked to draft a document, write only the Korean version and say that `en` and `ja` will follow after approval.
- Translation rules: `en` and `ja` are translations of the approved `ko` version. Do not change meaning. IDs (REQ, DES, TC, ...), numbers, table structure and ordering must be identical across versions. Write Japanese in a natural business style (desu/masu), not literal translation.
- When the content changes, change `ko` first and get it approved, then update `en` and `ja` in the same PR. The approval is recorded in the approval history of all three versions, noting that it was given on the Korean version.
- Run `scripts/check-doc-parity.sh` before opening a PR.
- Exceptions: `README.md` (English) and `README.ja.md`; `CLAUDE.md` and `prompts/*.md` are English only because they are written for the AI (local Korean copies `*.ko.md` are allowed); `.github/pull_request_template.md` is a single English/Japanese bilingual file.
- Code identifiers, comments, commit messages: English (Conventional Commits). UI text: Japanese.

## 3. Rules that must be followed
1. **Never implement without an approved design.** If the design document's approval history is empty, do not start implementing; tell the owner.
2. **Give every deliverable an ID.** Rules: `docs/process/id-rules.en.md`. Implementation and tests must be traceable to requirement IDs (REQ-xxx).
3. **One slice at a time.** Finish one feature (1-3 requirements) as "detailed design -> implementation -> test -> PR" before the next.
4. **Do not guess.** If a requirement or design is ambiguous, write it under "Open questions" and ask the owner instead of filling the gap.
5. **Stop when design and implementation diverge.** Propose a design change and get it approved before changing the code.
6. **Write tests together with the code.** An implementation PR must include tests for its REQs.
7. **Keep documents in sync.** When code changes, update the affected design documents and the traceability table in the same PR.
8. **Use fictional data only.** No real company information, personal data or internal technical information anywhere.
9. **Never commit secrets.** API keys and passwords go in environment variables or Secrets Manager. `.env` stays in `.gitignore`.
10. **Record AI usage.** After a task, propose an entry for `docs/ai-log/`.
11. **Keep the three language versions in sync** (section 2).

## 4. Roles and prompts
One role per session. Role prompts live in `prompts/` and are version-controlled.

| Role | Prompt | Output |
|---|---|---|
| Analyst | `prompts/analyst.md` | Requirements document |
| Designer | `prompts/designer.md` | Basic design, ERD, API spec |
| Developer | `prompts/developer.md` | Code and unit tests |
| QA | `prompts/qa.md` | Test plan, test cases, traceability table |
| Reviewer | `prompts/reviewer.md` | Review comments (**a different session from the author**) |

## 5. Tech stack
- Decided: Java 21, Spring Boot 4.2, Spring Security (JWT), Spring Data JPA, Flyway, PostgreSQL, Docker / Docker Compose, GitHub Actions, JUnit 6, Mockito, Testcontainers.
- Decided: React + TypeScript (Vite). Keep the UI minimal.
- Decided (ADR-0002): own `LlmClient` interface + official Anthropic Java SDK. Hide LLM calls behind the `LLM adapter`.
- Phase 2 (outside the MVP): AWS deployment (ECS Fargate, RDS, S3, CloudFront), Terraform, QA agent, dashboard.

## 6. Directory structure
```
frontend/            React + TypeScript
backend/             Spring Boot (workflow engine, agents, LLM adapter)
prompts/             Role prompts (version-controlled)
scripts/             Helper scripts (e.g. check-doc-parity.sh)
docs/
  00-project/        Project definition
  01-requirements/   Requirements documents
  02-architecture/   Architecture and design documents (ERD and API specification included)
  05-test/           Test plans, traceability
  06-decisions/      ADRs
  ai-log/            AI usage log
  assets/            Demo GIF and screenshots
  process/           Working rules (workflow, DoD, ID rules)
  templates/         Document templates
infrastructure/      docker, aws (Terraform)
tests/               E2E etc.
```

## 7. Definition of done
Follow `docs/process/definition-of-done.en.md`.
