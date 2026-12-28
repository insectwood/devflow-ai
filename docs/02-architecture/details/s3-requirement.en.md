# S3 Detailed Design: Creating, Updating and Deleting Requirements

- Version: v1.1
- Status: Approved (2026-12-24, approver owner (insectwood))
- Translation: translated from the Korean version on 2026-12-28
- Covers: REQ-004
- Basis: basic design v1.2 (the cap in section 1, 2.3, 4.1, DES-SCR-004, DES-API-016~019, DES-DB-007, refusal during a run in DES-FLW-001, the update rule of DES-FLW-002, the lock table of DES-FLW-004, section 8)
- After approval, the English and Japanese content is recorded in the PR description. (Note added with the translation: this was not done; the translations were added to the repository instead.)

## 1. Scope
**Built**: list, create, update and delete requirements, requirements screen, access check for APIs that take only an ID.
**Not built**: AI analysis, analysis history, adoption of acceptance criteria (S5), submission and approval (S6). The screen has no buttons for these functions either.

## 2. Access control
The addresses of API-018 and 019 (`/api/requirements/{id}`) have no project ID, so the S2 interceptor does not apply. Left as it is, a requirement of another project could be modified.

- The interceptor also handles `/api/requirements/{id}` and the paths below it. It finds the project ID from the requirement ID and applies **the same `ProjectAccess` rules** (GET: member, others: PM).
- A requirement that does not exist, is deleted, has a non-UUID ID, or belongs to a project of which the user is not a member all give the same 404.
- So that the check is not missed when another API that takes only an ID is added, a test checks all registered API addresses (TC-028).

## 3. API
| ID | Request | Success | Failure |
|---|---|---|---|
| 016 `GET /api/projects/{id}/requirements` | - | 200 array, in number order, deleted ones excluded | 404 |
| 017 `POST /api/projects/{id}/requirements` | `title`, `category`, `original_text` | 201 | 400, 403, 404, 409 DELIVERABLE_LOCKED / RUN_IN_PROGRESS / REQUIREMENT_LIMIT |
| 018 `PUT /api/requirements/{id}` | same as above (full replacement) | 200 | 400, 403, 404, 409 DELIVERABLE_LOCKED / RUN_IN_PROGRESS |
| 019 `DELETE /api/requirements/{id}` | - | 204 | 403, 404, 409 DELIVERABLE_LOCKED / RUN_IN_PROGRESS |

Response fields: `{id, code, title, category, original_text, acceptance_conditions[], status, created_at}`

### Input validation
| Field | Rule |
|---|---|
| title | 1 to 100 characters after trimming |
| category | FUNCTIONAL, NON_FUNCTIONAL |
| original_text | 1 to 2,000 characters after trimming. Line breaks inside are kept |
| all strings | 400 if it contains a NUL character |

## 4. Processing rules
**Common order of create, update and delete**
1. Access rights (interceptor, before the body is read)
2. Lock the project row → recheck the role from the DB (`ProjectAccess.lockForChange`)
3. Update and delete read the target requirement after the lock. If it was deleted in the meantime, 404
4. Input values → 400
5. 409 DELIVERABLE_LOCKED if the requirements deliverable is not DRAFT
6. 409 RUN_IN_PROGRESS if an AI run is in progress
7. Create only: 409 REQUIREMENT_LIMIT if at or above the cap, `details` is `{"limit": 30}`

**Number**: assigned in order from `REQ-001` per project. A deleted number is not reused. Rows are not actually deleted, so it is "number of rows including deleted ones + 1", computed inside the project lock.

**Cap**: 30 requirements that are not deleted (provisional, DQ-010). It may change in S4~S5, so it is a configuration value.

**Update**: if any of title, category or original text changes, the status returns to DRAFT and `acceptance_conditions` is emptied. If the content is the same, status and acceptance criteria are kept.

**Delete**: only `deleted_at` is recorded (logical delete).

**Judging an AI run in progress**: when `projects.active_run_id` exists and `active_run_expires_at` is later than now. S4 sets the values, but the check is built now and tested by changing DB values.

**Limitation**: if two people update the same requirement at the same time, the content saved later remains.

## 5. DB: `V4__create_requirements.sql`
| Column | Type | Constraint |
|---|---|---|
| id | uuid | PK |
| project_id | uuid | NOT NULL, FK projects, ON DELETE RESTRICT |
| code | varchar(10) | NOT NULL |
| title | varchar(100) | NOT NULL |
| category | varchar(20) | NOT NULL, CHECK(FUNCTIONAL, NON_FUNCTIONAL) |
| original_text | varchar(2000) | NOT NULL |
| acceptance_conditions | jsonb | NOT NULL, default `[]`. Array of strings. Items adopted in S5 are put here |
| status | varchar(20) | NOT NULL, CHECK(DRAFT, ANALYZED, APPROVED) |
| deleted_at | timestamptz | NULL until deleted |
| created_at | timestamptz | NOT NULL, default now() |

UNIQUE(project_id, code). This UNIQUE index replaces the `requirements(project_id)` index of basic design 5.3.

## 6. Classes and dependency direction
| Package | Content |
|---|---|
| requirement | `Requirement`, `RequirementRepository`, `RequirementService`, category and status enums |
| project | Added a method that checks whether an AI run is in progress |
| web | `RequirementController`, extension of the interceptor |

- The only dependency direction is **requirement → project**. The deliverable status is read through `DeliverableStatusPort` of S2, and requirement does not refer to workflow directly.
- Finding the project from a requirement ID is provided by requirement and called by the interceptor in web. `ProjectAccess` does not know requirement.

## 7. Screen (part of DES-SCR-004)
- Address: `/projects/{id}/requirements`. Reached from the project detail screen. Added to `SpaController` and the access rules.
- Display: number, title, category (機能 / 非機能), status (下書き / 分析済み / 承認済み), original text, acceptance criteria (未設定 if none).
- Creation form, update and delete per item. Deletion asks for confirmation once more.
- When an item in status 分析済み is updated, the user is told that "the acceptance criteria from the analysis result will be removed".
- Buttons are disabled if the user is not PM or the requirements phase is not DRAFT.
- **Fix of error display**: the current screen code always treats `details` as an array. `details` of REQUIREMENT_LIMIT is an object, so per-field wording is used only when it is an array, and `message_key` otherwise.

## 8. Tests
| ID | Content | Basis |
|---|---|---|
| TC-025 | Creation gives REQ-001, DRAFT, no acceptance criteria. The list shows them in number order | REQ-004 |
| TC-026 | Input rule violations (length boundaries, wrong category, NUL) are 400 with the field name | REQ-004 |
| TC-027 | A non-member gets 404 on all four APIs (same response as an unknown ID, broken JSON included). A non-PM member gets 200 on read and 403 on change (broken JSON included) | REQ-002, 004 |
| TC-028 | Every `/api/**` with an ID in the address goes through the access check interceptor | REQ-002 |
| TC-029 | Changing the content of an ANALYZED item makes it DRAFT and empties the acceptance criteria. Same content keeps them | REQ-004, 006 |
| TC-030 | On deletion it disappears from the list and the DB row remains. Updating or deleting again is 404. The number is not reused | REQ-004 |
| TC-031 | Creation at the cap is 409; after deleting one, creation is possible. With 29, only one of concurrent creations succeeds | REQ-004 |
| TC-032 | If the requirements deliverable is IN_REVIEW or APPROVED, create, update and delete are 409 | REQ-004 |
| TC-033 | Create, update and delete are 409 while an AI run is in progress. Possible if the run has expired | REQ-004 |
| TC-034 | If the PM role is lost while waiting for the lock, create, update and delete are 403; 404 if no role remains | REQ-002 |

## 9. Completion conditions
- TC-001~034 pass, CI succeeds
- Checked on screen: create → update → delete → create again (the number continues); the VIEWER account can only read
- REQ-004 of the traceability table updated

## 10. Change and approval history
| Version | Date | Content | Approver |
|---|---|---|---|
| v1.0 | 2026-12-24 | Approved | owner (insectwood) |
| v1.1 | 2026-12-24 | TC-034 changed: 403 if the PM role is lost, 404 if no role remains (decided in the check before implementation) | owner (insectwood) |
