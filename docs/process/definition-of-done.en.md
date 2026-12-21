# Definition of Done

## Requirements document
- [ ] Every requirement has an ID (REQ-xxx or NFR-xxx) and acceptance criteria
- [ ] In-scope and out-of-scope items are stated
- [ ] All open questions are resolved or have a handling policy
- [ ] Human approval recorded (Gate 1)

## Basic design document
- [ ] Every REQ maps to at least one DES (traceability 100%)
- [ ] Screens, APIs, DB, processing flows and error handling are covered
- [ ] Reviewer (separate session) findings and responses are recorded
- [ ] Technology choices have an ADR with rationale
- [ ] Human approval recorded (Gate 2)

## Implementation (PR)
- [ ] Matches the approved design (if not, get the design change approved first)
- [ ] Tests for the related REQs are included and pass
- [ ] CI (build and tests) is green
- [ ] No secrets or real-world information
- [ ] Affected documents and the traceability table are updated
- [ ] The owner has read the code and can explain it (Gate 3)

## Tests
- [ ] Every REQ has at least one TC (normal, abnormal, boundary)
- [ ] The requirement-test traceability table is current
- [ ] Execution results and responses to failures are recorded
- [ ] AI output can be re-evaluated repeatedly with a fixed sample set

## Languages
- [ ] The Korean (`ko`) version was approved by the owner before `en` and `ja` were produced
- [ ] `ko`, `en` and `ja` versions exist for each deliverable document
- [ ] `scripts/check-doc-parity.sh` passes
- [ ] No `*.ko.md` file is staged for commit

## At 2027-01-03 (MVP complete)
- [ ] Runs locally with `docker compose up`
- [ ] Slices 1 and 2 work and the approval gate functions
- [ ] All documents and the traceability table are in git
- [ ] README has an overview, run instructions, a demo GIF and the roadmap
