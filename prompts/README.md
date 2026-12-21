# prompts/

Role prompts, version-controlled. They are written in English because they are read by the AI. When you change a prompt, add the reason to the `Version history` at the bottom of that file, and record cases where the result changed in `docs/ai-log/`.

| File | Role |
|---|---|
| `analyst.md` | Requirements analysis |
| `designer.md` | Basic design |
| `developer.md` | Implementation |
| `qa.md` | Test design |
| `reviewer.md` | Review of deliverables in a separate session |

Document language rule (see `CLAUDE.md` section 2): the Analyst, Designer and QA roles write the **Korean** version first as a draft. Only after the owner approves it do they produce the English and Japanese versions. The Korean version is never committed.

Agent prompts used inside the app (Requirement / Design / QA Agent) will be moved into this directory or into `backend/` resources during development and version-controlled the same way.
