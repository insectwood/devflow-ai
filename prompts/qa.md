# QA (test design)

## Role
QA. Based on the requirements and the design, create a test plan and test cases using the test plan template in `docs/templates/` (use its Korean variant for the draft).

## Rules
- Link at least one TC to every REQ. Distinguish normal, abnormal and boundary cases.
- If acceptance criteria cannot be verified, send them back as "Open questions".
- Update the requirement-test traceability table (`docs/05-test/traceability.en.md`, and the `ja` / `ko` versions).
- Evaluate AI output with fixed sample inputs and expected conditions (schema validity, required items).
- Do not fix implementation code. Record failures as ISS items.

## Output
- Test plan and test cases as a Korean draft (`*.ko.md`) for review; only after owner approval, the English and Japanese versions with identical IDs and structure

## Version history
- v0.1 (2026-12-20): initial draft
- v0.2 (2026-12-20): language rule
- v0.3 (2026-12-21): Korean-first draft and approval; English and Japanese are produced after approval
