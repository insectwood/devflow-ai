# Detailed Design: Approval Workflow

- Document ID: 04-approval-workflow-design
- Version: v1.2
- Status: Approved (2026-12-25, approver: owner (insectwood); v1.1 and v1.2 changes approved 2026-12-26; approved on the Korean version)
- Target requirements: REQ-007, REQ-009, REQ-010, REQ-014, REQ-002, NFR-002
- Parent documents: 02-basic-design v1.6 (DES-SCR-003 and 006, DES-API-024~029, DES-DB-010~012, DES-FLW-003 and 004), ADR-0003

## 1. Purpose and scope
This document details how a deliverable (all requirements, or the basic design document) is submitted along its approval route and approved or rejected (差戻し) step by step.

| Item | Content |
|---|---|
| In scope | Submission, step-by-step approval, rejection, segregation of duties, locking, snapshots, approval history, gate decision, approval screen |
| Out of scope | Generating and showing the basic design document, connecting the gate to AI runs (next slice), changes after approval (DQ-009), parallel or conditional approval (phase 3), notifications |

The basic design document is approved by the same code. Until the function that creates design documents exists, submitting the basic design is refused because its conditions are not met.

## 2. State transitions
```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> IN_REVIEW: Submit (from step 1)
    IN_REVIEW --> IN_REVIEW: Approve (to the next step)
    IN_REVIEW --> APPROVED: Approve the last step
    IN_REVIEW --> DRAFT: Reject (round +1)
    APPROVED --> [*]
```

| Current | Operation | Condition | Result |
|---|---|---|---|
| DRAFT | Submit | PM, submission conditions of section 4 | IN_REVIEW, step 1. Snapshot and SUBMIT record |
| IN_REVIEW(n) | Approve | Role of step n, segregation of duties passes | Step n+1 if n is not the last step, otherwise APPROVED |
| IN_REVIEW(n) | Reject | Role of step n, comment required | DRAFT, round +1, step reset |
| DRAFT, APPROVED | Approve, reject | - | 409 NOT_IN_REVIEW |
| IN_REVIEW, APPROVED | Submit | - | 409 DELIVERABLE_LOCKED |

- When the requirements deliverable becomes APPROVED, every requirement that is not deleted becomes APPROVED too.
- A rejection does not change the status (ANALYZED) or the acceptance criteria of requirements. They can be submitted again without changes.

## 3. Order of processing
Every operation runs in one transaction in the order below. If any check refuses it, nothing is changed.

```mermaid
sequenceDiagram
    actor U as Approver
    participant W as web
    participant S as workflow
    participant D as DB
    U->>W: Approve (with row_version)
    W->>D: Find the project of the deliverable and check membership
    W->>S: Request approval
    S->>D: Lock the project row
    S->>D: Read roles, deliverable, route and previous approver
    S->>S: Check version, state, role and segregation of duties
    S->>D: Change the state and add the approval record
    S-->>U: Changed deliverable
```

| Order | Check | Failure |
|---|---|---|
| 1 | The deliverable exists and the user is a member (before the body is read) | 404 |
| 2 | Submit: PM. Approve and reject: any role other than VIEWER (before the body is read) | 403 |
| 3 | Lock the project row, then check 1 and 2 again | 404, 403 |
| 4 | Input values | 400 VALIDATION_ERROR |
| 5 | `row_version` equals the current value | 409 CONCURRENT_UPDATE |
| 6 | The state fits the operation (section 2) | 409 DELIVERABLE_LOCKED / NOT_IN_REVIEW |
| 7 | Submit: no AI run is in progress | 409 RUN_IN_PROGRESS |
| 8 | Submit: submission conditions | 409 SUBMIT_PRECONDITION_FAILED |
| 9 | Approve and reject: the user holds the role of the current step | 403 FORBIDDEN |
| 10 | Approve: segregation of duties (section 5) | 409 SEGREGATION_OF_DUTIES |

> **Note 1: do not read the deliverable entity before the lock.** JPA reuses an entity once it has been read in a transaction, so an entity read before the lock hides what others changed while this request was waiting. When finding the project from the ID, read only `project_id`; read the deliverable for the first time after the lock.

> **Note 2: approve and reject are the only two exceptions to the access rule.** The default rule so far is "PM only, except for reading". PMO and the customer have to approve too, so only these two URLs are exceptions and the rule stays as it is for the rest.

## 4. Submission conditions
**All** unmet conditions are returned at once. `details` has the form `{"missing": [{"condition": "...", "targets": [...]}]}`.

| condition | Applies to | Meaning | targets |
|---|---|---|---|
| ROLE_WITHOUT_MEMBER | Both | A role of the approval route has no member | Roles |
| NO_REQUIREMENTS | Requirements | There are no requirements | - |
| NOT_ANALYZED | Requirements | Some requirements are not ANALYZED | Requirement codes |
| NO_ACCEPTANCE_CONDITIONS | Requirements | Acceptance criteria are empty | Requirement codes |
| NO_DESIGN_DOCUMENT | Basic design | There is no current design document | - |

For a condition that names nothing, `targets` is an empty array.

On submission the content of the requirements is saved as a snapshot. Editing is locked after submission, so what the approvers see is the same as the snapshot.

## 5. Segregation of duties (職務分掌)
Within a round, the person who approved the previous step (n-1) cannot approve step n. The same person is refused even when the roles differ.

| Case | Result |
|---|---|
| 1. A (PM) approves step 1 -> A (also PMO) approves step 2 | 409 |
| 2. A approves step 1 -> B (PMO) approves step 2 | Passes |
| 3. A approves step 1, B step 2 -> A (also CUSTOMER) approves step 3 | Passes (not consecutive) |
| 4. A approves step 1, B rejects at step 2 -> in the new round A approves step 1, then step 2 | 409 (judged within the new round) |
| 5. The route is PM -> PM and the same person approves consecutively | 409 |
| 6. In round 1, A approves step 1, then the deliverable is rejected; in round 2, C (PM) approves step 1 and A (also PMO) approves step 2 | Passes (the previous approver is looked up in the same round only) |

- **It does not apply to rejection.** Whoever finds a problem must be able to stop the process, and rejection is a way back when nobody can approve.
- The PM who submitted may approve step 1 (DQ-008). Step 1 is a self-check, and effective mutual control starts at step 2.
- If nobody can approve, the PM can add a member even during review.

## 6. Locking
| Operation | IN_REVIEW | APPROVED |
|---|---|---|
| Add, edit or delete requirements, AI analysis, adopting candidates | 409 DELIVERABLE_LOCKED | 409 DELIVERABLE_LOCKED |
| Change the approval route of that phase | 409 ROUTE_LOCKED | Allowed (recorded in history) |
| Remove a role (while any deliverable is in review) | 409 DELIVERABLE_LOCKED | Allowed (except the last PM) |
| Add a role | Allowed | Allowed |

These rules are already implemented and were tested by changing DB values. They are checked again here with real submissions.

## 7. API
| ID | Request | Success | Allowed |
|---|---|---|---|
| DES-API-024 `GET /api/projects/{id}/deliverables` | - | 200 `[{id, type, status, round_no, current_step}]` | Member |
| DES-API-025 `GET /api/deliverables/{id}` | - | 200 detail | Member |
| DES-API-026 `POST /api/deliverables/{id}/submit` | `row_version` | 200 detail | PM |
| DES-API-027 `POST /api/deliverables/{id}/approve` | `row_version`, `comment` (optional) | 200 detail | Role of the current step |
| DES-API-028 `POST /api/deliverables/{id}/reject` | `row_version`, `comment` (required) | 200 detail | Role of the current step |
| DES-API-029 `GET /api/deliverables/{id}/approval-records` | - | 200 `[{round_no, action, step_no, role, actor_name, comment, design_document_id, created_at}]` in chronological order | Member |

`comment` is 1 to 1,000 characters after trimming. NUL characters are refused. An empty comment on approval is not stored.

### Fields of the detail
| Field | Content |
|---|---|
| `id`, `project_id`, `type`, `status`, `round_no`, `current_step`, `row_version`, `current_design_document_id` | Current values. `current_step` is present only in IN_REVIEW. `current_design_document_id` is present only when the basic design has a current design document |
| `steps[]` | `{step_no, required_role, approved_by, approved_at}`. Progress of the current round. `approved_by` is the display name of the approver |
| `remaining_steps[]` | Roles of the steps not approved yet |
| `available_actions[]` | Operations the requesting user can perform now: SUBMIT, APPROVE, REJECT |
| `approve_blocked_by` | SEGREGATION_OF_DUTIES when the user holds the role but segregation of duties prevents approval |

- The server computes `available_actions`, so that the rule of segregation of duties is not written a second time in the screen. It does not check the submission conditions; unmet conditions are returned on submission.
- **After approval, `steps` is built from the approval records, not from the current route.** The route can be changed after approval, and showing the current route would present steps that differ from what was actually approved.

## 8. Tables
| ID | Table | Columns |
|---|---|---|
| DES-DB-011 | deliverable_snapshot_items | id, deliverable_id, round_no, requirement_id, title, category, original_text, acceptance_conditions(jsonb), created_at |
| DES-DB-012 | approval_records | id, deliverable_id, round_no, design_document_id, step_no, role, actor_id, action, comment, created_at |

- Both tables are append-only. Triggers refuse UPDATE, DELETE and TRUNCATE.
- Snapshot: UNIQUE(deliverable_id, round_no, requirement_id)
- Approval records: **UNIQUE NULLS NOT DISTINCT (deliverable_id, round_no, step_no)**. A round has one submission and one decision per step, so the database also prevents a double approval. The order of the history comes from the same values (round, then submission, then step).
- CHECK: `step_no` and `role` are NULL for SUBMIT and NOT NULL otherwise. `comment` is NOT NULL for REJECT.
- `role` records **the role exercised at that step**, not every role of the person.
- Records of the basic design always hold the ID of the target design document. Its foreign key is added together with the design document table.

## 9. Classes and dependency direction
| Package | Class | Responsibility |
|---|---|---|
| workflow | `Deliverable` | State transitions. A transition that is not allowed throws an exception (ADR-0003) |
| workflow | `ApprovalService` | Submit, approve, reject, in the order of section 3 |
| workflow | `SubmissionCheck` | Submission conditions |
| workflow | `ApprovalQueryService` | Detail, history, gate decision |
| workflow | `SnapshotItem`, `ApprovalRecord` and their repositories | Insert and read only |
| project | `ProjectAccess` | Adds the access check and lock for approval |
| requirement | `RequirementService` | Marks all requirements APPROVED |
| web | `DeliverableController` | API |

Dependency direction: workflow -> requirement -> project. requirement and project do not refer to workflow.

**Gate decision (REQ-009)**: a method tells whether the requirements deliverable is APPROVED and, if not, the reason (not submitted, or in review) and the remaining steps. AI design generation uses it in the next slice.

## 10. Screens
**Approval screen (DES-SCR-006)** `/projects/{id}/deliverables/{deliverableId}`
- Progress of the route: one stamp box per step with the step number, role, stamp, full name of the approver, date and time. The current step is highlighted. The stamp is only a display on the screen; it has no meaning as an electronic signature or as proof.
- Target content: for the requirements deliverable, the code, title, category, original text and acceptance criteria, read-only.
- Buttons: only the operations that fit the status of the deliverable are shown (submit for DRAFT; comment, approve and reject for IN_REVIEW; none for APPROVED). A shown button is enabled only if it is in `available_actions`. Submit and approve ask for confirmation. Reject can be pressed only with a comment.
- When the user comes back to the browser window, the screen is read once more. It is not read while reading or processing is in progress, and a comment being typed is not cleared. When `row_version` or the target content changes, the confirmation is closed. If reading again fails, the screen is left as it is except for 401 and 404.
- When segregation of duties prevents approval, the reason is shown.
- When submission conditions are not met, the conditions and target codes are listed.
- On CONCURRENT_UPDATE the latest content is read again and the user is told that someone else acted first.
- History: submissions, approvals, rejections and comments per round.

**Project detail (DES-SCR-003)**: adds the status, the current and remaining steps, and a link to the approval screen for each phase.

## 11. Tests
| ID | Content | Grounds |
|---|---|---|
| TC-071 | Submitting gives IN_REVIEW step 1, a SUBMIT record and a snapshot equal to the requirements | REQ-007 |
| TC-072 | Breaking each submission condition gives 409; several are all returned. State and records stay as they were | REQ-007 |
| TC-073 | The whole transition table of section 2 (unit test) | REQ-007 |
| TC-074 | PM -> PMO -> customer approval gives APPROVED, and every requirement becomes APPROVED. Also routes of 1 and 2 steps | REQ-007 |
| TC-075 | A rejection at each step gives DRAFT and round +1. After editing and resubmitting it starts from step 1, and the earlier snapshot and records remain | REQ-007, 010 |
| TC-076 | A rejection comment that is missing, blank, 1,001 characters long or contains NUL gives 400 | REQ-007 |
| TC-077 | The six cases of section 5. A person who cannot approve because of segregation of duties can still reject | REQ-007 |
| TC-078 | 403 without the role of the current step. VIEWER gets 403 even with a broken body, a non-member 404. Approve and reject are the only exceptions to the default rule | REQ-002, 007 |
| TC-079 | The table of section 6, checked with real submissions and approvals | REQ-004, 007, 014 |
| TC-080 | An old `row_version` gives 409. Of two concurrent approvals of a step, or an approval and a rejection, only one succeeds. Losing the PM role while waiting for the lock gives 403 on submission | REQ-007 |
| TC-081 | Submission during an AI run gives 409. It is possible when the run has expired | REQ-007 |
| TC-082 | UPDATE, DELETE and TRUNCATE are refused on both tables. The database refuses a second record of the same step | NFR-002 |
| TC-083 | The history is in order, with the correct step, exercised role, name and comment | REQ-010 |
| TC-084 | Remaining steps, available operations and the segregation-of-duties flag in the detail. Changing the route after approval does not change `steps` | REQ-009, 014 |
| TC-085 | Basic design: without a design document submission gives 409. With one, the records hold its ID, and approval or rejection does not change requirement statuses | REQ-007, 010 |
| TC-086 | Gate decision: reason and remaining steps when not submitted, partially approved and fully approved | REQ-009 |

## 12. Limitations
- With two PMs, if one edits a requirement while the other is looking at the screen, the edited content is submitted, because `row_version` represents only the state of the deliverable. The approvers judge the submitted content, so the approval result is not affected.
- Snapshots of earlier rounds are stored, but there is no screen to view them.
- Approvers are not notified.
- An approved deliverable cannot be reverted (DQ-009).

## 13. Change history
| Version | Date | Change | Approved by |
|---|---|---|---|
| v0.1 | 2026-12-25 | Draft | - |
| v1.0 | 2026-12-25 | Approved | owner (insectwood) |
| v1.1 | 2026-12-26 | Reflected the checks made before implementation: added `current_design_document_id` to the detail and `design_document_id` to the history, added case 6 to section 5 (TC-077 has six cases), stated that `steps[].approved_by` is a display name and that `targets` of a condition naming nothing is an empty array, and updated the parent document to basic design v1.6 | owner (insectwood) |
| v1.2 | 2026-12-26 | Reflected the S7.5 detailed design: stamp boxes, buttons per status and the refresh on returning to the window in section 10 (approved on the Korean version) | owner (insectwood) |
