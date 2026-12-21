# AI Usage Log: Choosing the project theme and designing the working method

- Date: 2026-12-20
- Role / tool: Planning consultation / Claude
- Related IDs: ADR-0001
- Prompt used: (interactive; no prompt file)

## Purpose
Decide the portfolio theme and the development method.

## Summary of AI output
- Pointed out that the original plan (DevFlow AI) had too large a scope, and compared six alternatives.
- Converged on the "SI Phase Orchestrator" to fit the goal (show AI utilization and orchestration; SI and PMO).
- Development method: iterate per feature, three human approval gates, separate author and reviewer AI sessions, keep an AI usage log.

## AI mistakes and limitations
- The first proposal, a PMO hub (progress, effort, weekly report), gave AI too small a role. It was corrected only after the goal was restated as "show AI orchestration".
- The AI first ranked PMO features higher and then lowered them when the goal changed. Fixing the purpose first turned out to be important.

## What I corrected or decided
- I set the selection criterion myself: "AI utilization and orchestration skills".
- Given the deadline (1/03, 2 hours per day), I decided to postpone AWS deployment and the QA agent to phase 2.

## Lessons / prompt improvements
- Add a step to the Analyst prompt that fixes the goal and evaluation criteria before requirements work (done in analyst.md v0.2).
