# DevFlow AI (working title)

[日本語](README.ja.md)

> Work in progress. Target: MVP by 2027-01-03.

A business system in which AI agents run the Japanese SI phases (requirements -> basic design -> test design) and a human approves at each phase gate.

## What this repository shows
- AI orchestration: role-separated agents, a state-machine workflow and approval gates
- AI use in the development process itself: requirements -> design -> implementation -> tests, driven by role prompts and approval steps
- Documents and traceability: requirements, design, tests, ADRs and PR history

## Documents
- [Project definition](docs/00-project/project-definition.en.md)
- [Working rules](CLAUDE.md) / [Workflow](docs/process/workflow.en.md)
- [ADRs](docs/06-decisions/)
- [AI usage log](docs/ai-log/)

All deliverable documents are provided in English (`*.en.md`) and Japanese (`*.ja.md`).

## Roadmap
| Stage | Content | Status |
|---|---|---|
| MVP | Authentication, projects, requirement registration, AI requirement analysis, AI design generation, approval gate | In progress |
| Phase 2 | AWS deployment (ECS / RDS / S3 / CloudFront, Terraform), QA agent, dashboard | Planned |

<!-- Overview, architecture and demo GIF will be written once work has accumulated -->

## Run locally
Requires Docker.
1. Copy `.env.example` to `.env`, then set `DB_PASSWORD` and `JWT_SECRET` (at least 32 bytes).
2. `docker compose up --build`
3. Open http://localhost:8080

AI settings (optional, the application starts without them):
- `ANTHROPIC_API_KEY`: needed for AI runs
- `LLM_MODE`: `anthropic` (default) or `fake` (fake answers without a key)

To generate a value for `JWT_SECRET`:
```powershell
# Windows (PowerShell)
$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```
```bash
# macOS / Linux
openssl rand -base64 48
```
