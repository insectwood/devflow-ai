# Workflow

The project is developed through AI orchestration, and the evidence (documents, PRs, prompts, logs) is kept in git.

## 1. Overall flow

```
[1] Requirements analysis (Analyst)   -> human approval (1)
[2] Basic design (Designer)           -> Reviewer (separate session) -> human approval (2)
[3] Repeat per slice
      detailed design -> implementation (Developer) -> tests (QA) -> PR -> human approval (3)
[4] Wrap-up: test results, README, AI usage log
```

## 2. Human approval gates
| Gate | Target | Approval criteria |
|---|---|---|
| 1. Requirements fixed | Requirements document | All open questions resolved; every REQ has acceptance criteria |
| 2. Design fixed | Basic design document | Every REQ maps to a DES; Reviewer findings answered |
| 3. PR merge | Implementation and tests | Matches the approved design; tests pass; the owner has read and understood the code |

On approval, record the date and name in the document's approval history. Do not proceed to the next phase without approval.

## 3. Iterating per slice
Do not implement all requirements at once. Finish one feature, then move on.
1. Choose the REQs for the slice (1-3).
2. Add the detailed design for that part and get it approved.
3. Define the test cases first (link TC-ID to REQ-ID).
4. Implement and make the tests pass.
5. Open a PR; the owner reviews and merges.

## 4. Separation of AI roles
- One session, one role. Use the matching file in `prompts/`.
- The author session does not review its own work. The Reviewer starts a new session and reads only the deliverable.
- Record AI mistakes and the owner's corrections in `docs/ai-log/`.

## 5. Language versions
- Every deliverable document has `ko`, `en` and `ja` versions. `ko` is the draft and approval version; it is for the owner only and is never committed.
- Order: write `ko` -> the Reviewer (separate session) reviews `ko` -> the owner approves `ko` -> produce `en` and `ja` -> run `scripts/check-doc-parity.sh`.
- Approval is given on the Korean version. `en` and `ja` are never produced from an unapproved draft. Changing an approved document means changing `ko` first, getting it approved again, then updating `en` and `ja` in the same PR.
- The approval is recorded in the approval history of all three versions, noting that it was given on the Korean version.

## 6. Git operations
- Branches: `main` (stable), `feature/REQ-xxx-short-description`
- Commits: Conventional Commits (`feat:`, `fix:`, `docs:`, `test:`, `chore:`). Put related IDs in the body.
- PRs: use `.github/pull_request_template.md`. Open PRs even when working alone; the checklist records the human review.
- Update documents and code in the same PR.

## 7. When something changes
When changing an approved document, record the reason in its approval history and update the affected design, code and tests in the same PR. Write a new ADR for significant technical decisions.
