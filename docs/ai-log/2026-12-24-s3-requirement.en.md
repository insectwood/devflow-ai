# AI Usage Log: S3 requirement registration, editing and deletion

- Date: 2026-12-24
- Role / tool: Developer / Claude Code (Sonnet 5.6)
- Related IDs: REQ-002, REQ-004, REQ-006, DES-SCR-004, DES-API-016~019, DES-DB-007, DES-FLW-001, DES-FLW-002, DES-FLW-004, TC-025~034
- Prompt used: `prompts/developer.md` (v0.2)

## Purpose
Implement the requirement list, registration, editing and deletion, the access check for APIs that take only an ID, and the requirements screen according to the approved detail design.

## Authoring and approval of the detail design
The detail design was written by a separate Claude session, and the owner reviewed and approved it. The implementation session of this log did not write the detail design.

## Summary of AI output
- Before writing code, compared the lock and permission rules of the detail design and the basic design line by line. Found no rules that contradict each other. Presented the file list, the dependencies (none added) and 3 points that needed confirmation.
- Proceeded in the order backend, screen, documents.
- Wrote TC-025~034. 93 backend tests passed (including the existing TC-001~024), TC-013 passed and lint passed.
- Confirmed that TC-027 and TC-028 fail when the `/api/requirements` path is removed from the interceptor and pass when it is restored (the owner asked for this check).
  - Even with the path removed, `lockForChange` in the service still blocked changes. What broke was the order "check access before the input": broken JSON got 400 instead of 404 or 403.
- Checked in the browser, operated by script: registration -> editing -> deletion -> registration again (REQ-003), the notice when editing an analyzed (分析済み) item, and all buttons and inputs disabled for a VIEWER account.

## AI mistakes and limitations
- `LoginPage` was missing from the confirmed file list. It also had code that treated `details` only as a list, which showed up as a screen build failure. It was fixed to use the existing `errorMessages`.
- The locks of TC-031 and TC-034 were not checked for "does it fail when removed". Only TC-027 and TC-028 were checked that way.
- The screens have no automated tests. Disabled buttons in IN_REVIEW and APPROVED were not checked on screen.
- The locks and the active-run state were tested by changing DB values directly, because submission (S6) and AI runs (S4) do not exist yet.

## What I corrected or decided
The owner decided the 3 points that the implementation session raised before implementing.
- Changed the lock error message to "承認中または承認済みの成果物があるため、この操作はできません。". The owner instructed to change `messages_en` as well.
- Produce `en` and `ja` of the traceability matrix and this log after approval. The parity check fails until then and must pass before committing (the owner's condition).
- Changed TC-034 to "403 when the PM role is lost, 404 when no role is left" and recorded it in the change history of the detail design.

## Lessons / prompt improvements
- When a common response format changes, search for the places that read it before making the file list.
