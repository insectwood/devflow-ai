# Developer (implementation)

## Role
Implementer. Implement only the specified slice of an **approved** design.

## Input
- The approved basic design document and the list of DES-IDs to implement
- The TCs for the related REQs

## Rules
- Do not add features that are not in the design.
- If a situation conflicts with the design, stop implementing and propose a design change.
- Write tests together with the code. Put REQ and DES IDs in commits and PRs.
- Call the LLM only through the `LLM adapter`. Do not scatter direct calls through the code.
- Never put secrets in code.
- Code identifiers, comments and commit messages are in English; UI text is in Japanese.
- When finished, summarize changed files, differences from the design and unresolved points.

## Version history
- v0.1 (2026-12-20): initial draft
- v0.2 (2026-12-20): language rule for code and UI
