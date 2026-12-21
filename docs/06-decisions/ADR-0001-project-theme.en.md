# ADR-0001: Choosing the project theme

- Status: Accepted
- Date: 2026-12-20
- Decision maker: owner

## Context
The owner is building a portfolio for a job change (Japanese SI / web development) and for expanding toward PMO and team-lead roles. The abilities to demonstrate are "AI utilization" and "AI orchestration". Rather than showing technologies already proven in the résumé (Java/Spring, AWS, Docker, CI/CD) once more, it is more effective to show unproven areas: requirements, design, approval processes and PMO-style management. The period is 2026-12-20 to 2027-01-03, about 2 hours per day (more on weekends).

## Decision
Build the **SI Phase Orchestrator (a reduced DevFlow AI)**: a business system in which AI agents run the requirements -> basic design -> test design phases and a human approves each phase. The MVP covers "requirements analysis -> design generation -> approval gate". AWS deployment, the QA agent and the dashboard are phase 2.

## Alternatives considered
| Option | Pros | Cons |
|---|---|---|
| Original DevFlow AI (including code generation and Git integration) | Strongest appeal | Scope too large, unstable LLM, hard to finish in time |
| PMO management hub (progress, issues, risks, effort) | Directly tied to PMO work | AI is limited to weekly-report summaries; weak orchestration showcase |
| AI design-document review tool | Small scope | Weak on phase management and approval |
| Business system (e.g. expense reports) | Easy to finish | Weak differentiation in AI and PMO |
| API quality management / revenue settlement | Shows development skill | Duplicates what the résumé already says |

## Consequences
- Developing the project itself the same way (role separation, approval gates) and keeping the artifacts in git shows the process itself.
- Excluding in-app code generation keeps the scope finishable in the period.
- The main risks are unstable LLM output and looking like a thin API wrapper. Mitigated by schema validation, retries, execution logs and an evaluation set (see the risk table in `docs/00-project/project-definition.en.md`).

## Related IDs
RISK-001 to RISK-008
