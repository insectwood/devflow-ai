# DevFlow AI

English | [日本語](README.ja.md)

A business system for the upstream phases of Japanese SI: AI agents draft the requirements analysis and the basic design, and nothing moves to the next phase until a person approves it.

![Demo: the AI analyses 30 requirements and points out a contradiction; approval cannot be requested without acceptance criteria; whoever approved the previous step cannot approve the next; after a rejection the PM fixes a requirement and runs the analysis again, and after a three-step approval, the basic design and the traceability table are generated](docs/assets/demo.gif)

*Recorded with real AI results (two AI analyses and one basic design generation; the second analysis ran after a requirement was fixed following the rejection). Waiting for the AI and repeated operations (the remaining acceptance criteria were adopted through the API) are cut.*

- **Built on the premise that AI makes mistakes:** format and reference validation, retries, call caps, run logs
- **People decide:** multi-step approval, segregation of duties (whoever approved the previous step cannot approve the next), rejection (差戻し)
- **Traceable:** from requirements to design items
- **Effects are checked:** two prompt versions were each run 5 times and judged blind. No difference was confirmed, so nothing is claimed as an improvement ([evaluation results](docs/05-test/eval-results/2026-12-27-analysis-v0.1-v0.2/README.en.md))

`Java 21` `Spring Boot 4.2` `Spring Security (JWT)` `PostgreSQL` `Flyway` `React` `TypeScript` `Docker Compose` `GitHub Actions` `Testcontainers` `Anthropic Java SDK`

A personal portfolio project. All data is fictional.

## What this repository shows
| Theme | Content |
|---|---|
| AI orchestration | Role-separated agents (requirements analysis, basic design) run according to the state of the phase. Nothing runs before its gate is passed |
| Approval and segregation of duties | Approval route PM → PMO → customer (set per project), rejection, history per round, requirements preserved as they were at submission |
| Development with AI | Requirements → design → implementation → tests, linked by IDs and advanced through human approval. The AI usage log is published |

## Structure and flow
```mermaid
flowchart LR
  B["Browser<br/>React SPA"]
  subgraph DC["Docker Compose"]
    APP["app<br/>Spring Boot + SPA"]
    DB[("PostgreSQL")]
  end
  LLM["Anthropic API"]
  B -->|HTTP / JSON| APP
  APP --> DB
  APP -->|HTTPS| LLM
```

```mermaid
flowchart LR
  R["Register requirements"] --> A["AI analysis<br/>findings, candidate criteria"]
  A --> S["A person adopts candidates"]
  S --> G1{"Requirements approval<br/>multi-step"}
  G1 -->|rejected| S
  G1 -->|approved| D["AI generates the basic design<br/>traceability table"]
  D --> G2{"Basic design approval<br/>multi-step"}
  G2 -->|rejected| D
```

## What happens when the AI is wrong
| What can happen | Countermeasure |
|---|---|
| An answer not in the required format | JSON schema validation; otherwise retried with the reason (at most 2 retries) |
| An answer that points at a requirement that does not exist | Reference validation; otherwise retried |
| Content that is not in the requirements | **Validation cannot catch this.** AI results are drafts and are final only after a person adopts and approves them |
| Runaway cost and time | Input cap, daily call cap per project, time limits per call and per run |
| No way to tell what happened | Runs, attempts, results and tokens are logged. The database refuses updates and deletes |
| Running before the previous phase is finished | Refused at the gate, and the refusal is recorded |

## Evaluation results and limits
13 problems were planted in 30 fictional requirements, and analysis prompts v0.1 and v0.2 were each run 5 times (`claude-sonnet-5-6`, 2026-12-27).

| | v0.1 | v0.2 |
|---|---|---|
| Runs that passed format and reference validation and succeeded | 5/5 | 5/5 |
| Planted problems found | 60/65 | 61/65 |
| Kind (contradiction, ambiguity, omission) also correct | 55/65 | 57/65 |

- **No difference between the two versions was confirmed.**
- The contradiction between "the discount rate is unrestricted" and "a discount over 10% needs approval" was not classified as a contradiction in any of the 10 runs.
- The judge was also an AI (a separate Claude session); a person checked 26 of the 130 cells.
- There is one sample, and its problems were written by the author. The same results cannot be claimed for other requirements.

The judging method and all values are in the [evaluation results](docs/05-test/eval-results/2026-12-27-analysis-v0.1-v0.2/README.en.md).

### Tests
| | Result |
|---|---|
| Backend automated tests | 304 passed |
| Frontend automated tests | 7 passed |
| Response time of the main read APIs (p95, 20 projects and 100 requirements, local) | 13.8 ms at most |

See the [test report](docs/05-test/test-report.en.md).

## Running it
Only Docker (with Compose) is needed; git is used to get the repository. **You can try it first with a fake AI, without an API key.** Fake results are marked 「ダミー」 on screen. The screens are in Japanese.

### 1. Get the code
```
git clone https://github.com/insectwood/devflow-ai.git
cd devflow-ai
```

### 2. Create the settings file (secrets are generated, fake AI)
Windows (PowerShell)
```powershell
function New-Secret($bytes) {
  $b = New-Object byte[] $bytes
  [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
  -join ($b | ForEach-Object { $_.ToString('x2') })
}
(Get-Content .env.example -Raw) `
  -replace '(?m)^DB_PASSWORD=', "DB_PASSWORD=$(New-Secret 24)" `
  -replace '(?m)^JWT_SECRET=', "JWT_SECRET=$(New-Secret 32)" `
  -replace '(?m)^DEMO_PASSWORD=', "DEMO_PASSWORD=$(New-Secret 8)" `
  -replace '(?m)^LLM_MODE=', 'LLM_MODE=fake' |
  Set-Content .env -Encoding ascii
Select-String '^DEMO_PASSWORD=' .env
```
macOS / Linux
```bash
sed -e "s/^DB_PASSWORD=/&$(openssl rand -hex 24)/" \
    -e "s/^JWT_SECRET=/&$(openssl rand -hex 32)/" \
    -e "s/^DEMO_PASSWORD=/&$(openssl rand -hex 8)/" \
    -e "s/^LLM_MODE=/&fake/" .env.example > .env
grep '^DEMO_PASSWORD=' .env
```
The value shown by the last line is the password of the demo accounts. These commands create a new `.env` and overwrite an existing one.

### 3. Start and load the demo data
```
docker compose up -d --build
docker compose --profile demo run --rm demo
```
Open http://localhost:8080 and log in. The first build takes a few minutes.

All four accounts share one password: the `DEMO_PASSWORD` value shown at the end of step 2. To show it again: PowerShell: `Select-String '^DEMO_PASSWORD=' .env` / macOS / Linux: `grep '^DEMO_PASSWORD=' .env`

| Login ID | Role |
|---|---|
| `demo-pm` | PM: requirements, AI runs, submission, first approval step |
| `demo-pmo` | PMO: second approval step |
| `demo-customer` | Customer: final approval step |
| `demo-viewer` | Viewer: read only |

The project 「受発注システム刷新」 holds 30 requirements. You can go through analysis → adopting acceptance criteria → submission → approval → basic design generation yourself.

### 4. Switch to the real AI
Set `ANTHROPIC_API_KEY` in `.env`, change to `LLM_MODE=anthropic` and run `docker compose up -d` again. This costs money (in the evaluation above, one analysis cost about 0.084 USD and one basic design generation about 0.072 USD).

### Stop
```
docker compose down        # keeps the data
docker compose down -v     # deletes the data too
```

## Roles of AI and the human
| Work | Drafted by | Decided and checked by |
|---|---|---|
| Drafts of the requirements document, basic design and detailed designs | All written by a Claude session for design | The human answers questions, chooses and approves |
| Implementation and unit tests | A Claude Code session for implementation, which raises design gaps before writing code | The human approves |
| Review and judging of the evaluation | A separate Claude session | The human approves fixes and conclusions |
| Running tests and evaluations that call the real AI, merging | — | The human |

Rules such as not implementing an unapproved design are in the [working rules](CLAUDE.md). Who found and decided what, and where the AI was wrong, is in the [AI usage log](docs/ai-log/).

## Documents, limits, roadmap
- [Requirements](docs/01-requirements/01-requirements.en.md), [basic design](docs/02-architecture/02-basic-design.en.md) (ERD and API specification included)
- [Detailed designs](docs/02-architecture/details/)
- [Traceability matrix](docs/05-test/traceability.en.md), [test report](docs/05-test/test-report.en.md)
- [ADRs](docs/06-decisions/), [workflow](docs/process/workflow.en.md)

**Limits**
- The screens are in Japanese only.
- Not verified: automated tests of screen components, long source texts, concurrent load, browsers other than Chrome.
- Local execution (HTTP) is assumed.

| Stage | Content | Status |
|---|---|---|
| MVP | Authentication, projects, requirements, AI analysis, AI basic design generation, traceability table, approval gates | Done |
| Phase 2 | Test design (QA agent), AWS deployment (ECS / RDS / S3 / CloudFront, Terraform), dashboard | Planned |
