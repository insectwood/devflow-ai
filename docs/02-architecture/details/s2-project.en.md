# S2 Detailed Design: Projects, Members and Roles, Approval Routes

- Version: v1.0
- Status: Approved (2026-12-24, approver owner (insectwood))
- Translation: translated from the Korean version on 2026-12-28
- Covers: REQ-002, REQ-003, REQ-014, NFR-002 (route change history)
- Basis: basic design v1.1 (DES-SCR-002·003, DES-API-006~014, DES-DB-002~006·010, the lock table of DES-FLW-004, section 8)
- After approval, the English and Japanese content is recorded in the PR description. (Note added with the translation: this was not done; the translations were added to the repository instead.)

## 1. Scope
**Built**: project list, creation, detail and update; adding and removing member roles; reading and changing the approval route per phase; common access control service.
**Not built**: requirements (S3), submission, approval and gate display (S6), project deletion (not in the requirements), screen for the route change history (no API in the design; it is only stored).

## 2. Access control (`ProjectAccess`)
| Situation | Response |
|---|---|
| The project does not exist or the user is not a member | 404 NOT_FOUND (both cases get the same response) |
| A member without the required role | 403 FORBIDDEN |

The order of checks is **access rights → input values**. A non-member gets 404 even with an invalid body. Roles are read from the DB every time.

- `ProjectAccessInterceptor` in `web` calls `ProjectAccess` for `/api/projects/{id}` and all paths below it, before the body is read.
- The default rule is that GET (including HEAD and OPTIONS) requires a member and other methods require PM. The check is not missed when a new API is added. The decision logic is only in `ProjectAccess`.
- An ID that is not a UUID and an invalid `{type}` or `{role}` are 404. A non-member always gets the same 404.

## 3. API
| ID | Request | Success | Failure |
|---|---|---|---|
| 006 `GET /api/projects` | - | 200 `[{id, name, description, my_roles[], created_at}]` newest first, own projects only | |
| 007 `POST /api/projects` | `name`, `description` | 201 `{id, ...}` | 400 |
| 008 `GET /api/projects/{id}` | - | 200 `{id, name, description, my_roles[], phases[{type, status, current_step, steps[]}]}` | 404 |
| 009 `PUT /api/projects/{id}` | `name`, `description` | 200 | 400, 403, 404 |
| 010 `GET .../members` | - | 200 `[{user_id, login_id, display_name, roles[]}]` | 404 |
| 011 `POST .../members` | `login_id`, `role` | 201 | 400 (an unknown ID is `login_id` in `details`), 403, 409 ROLE_ALREADY_ASSIGNED |
| 012 `DELETE .../members/{userId}/{role}` | - | 204 | 403, 404 (no such role), 409 LAST_PM, 409 DELIVERABLE_LOCKED |
| 013 `GET .../approval-routes` | - | 200 `[{deliverable_type, steps[{step_no, required_role}]}]` | 404 |
| 014 `PUT .../approval-routes/{type}` | `steps`: array of roles (in order) | 200 | 400, 403, 409 ROUTE_LOCKED |

### Response format
- `steps` of 008 is `[{step_no, required_role}]`, the same as 013. `current_step` of DRAFT is `null`.
- 007 and 009 return the same shape as an item of 006, 011 returns a member object, 014 returns `{deliverable_type, steps}`.

### Order of refusal
- Role removal: 404 → LAST_PM → DELIVERABLE_LOCKED
- Route change: 400 → ROUTE_LOCKED. During review, a change with the same content is also 409.

### Input validation
| Field | Rule |
|---|---|
| name | 1 to 100 characters after trimming |
| description | 0 to 1,000 characters |
| role | PM, PMO, CUSTOMER, VIEWER |
| steps | 1 to 3, only PM, PMO, CUSTOMER. The same role may repeat. VIEWER not allowed |
| all strings (including S1 fields) | 400 if it contains a NUL character (U+0000). Fixes the 500 error found in the S1 review |

## 4. Processing rules
- **Creation**: in one transaction, create the project, the PM role of the creator, the default route of the 2 phases (PM → PMO → CUSTOMER) and 2 deliverables (DRAFT, round_no 1). If any fails, all are cancelled.
- **Locking**: adding and removing members, changing routes and updating the project lock the project row with `SELECT ... FOR UPDATE` before checking and changing (basic design 2.3, DES-FLW-004). Even if two PMs remove each other at the same time, the number of PMs does not become 0.
- **Recheck of rights after the lock**: after the lock is obtained, the requester's roles are read from the DB again. The loser of a concurrent removal gets 404 (if PM was the only role) or 403, not LAST_PM.
- **Last PM**: removal is refused when there is only one PM role. If there is another PM, one's own PM role can be removed.
- **Lock during review**: if any deliverable is IN_REVIEW, role removal is refused. Adding a role is always possible. If the phase is IN_REVIEW, a change of its route is refused.
- **Route history**: a route change records before and after in `approval_route_changes`. Nothing is recorded if the content is the same.
- **Role without members**: it can be put into a route. It is checked at submission (S6), and the screen shows a warning.

## 5. DB: `V3__create_projects.sql`
| Table | Columns | Constraints |
|---|---|---|
| projects | id, name, description, created_by, active_run_id, active_run_expires_at, created_at | created_by → users. The run columns are used in S4 |
| project_members | project_id, user_id, role, created_at | PK(project_id, user_id, role), role CHECK, index (user_id) |
| approval_routes | id, project_id, deliverable_type, created_at | UNIQUE(project_id, deliverable_type) |
| approval_route_steps | route_id, step_no, required_role, created_at | PK(route_id, step_no), step_no 1~3, role CHECK |
| approval_route_changes | id, route_id, changed_by, before_steps jsonb, after_steps jsonb, created_at | **append-only** |
| deliverables | id, project_id, type, status, round_no, current_step, current_design_document_id, row_version, created_at | UNIQUE(project_id, type). The design document FK is added in S7 |

- All FKs are `ON DELETE RESTRICT`.
- On `approval_route_changes`, a **trigger** that rejects UPDATE, DELETE and TRUNCATE is created. The trigger function is also used by the append-only tables of S4 and S6.

## 6. Classes and dependency direction
| Package | Classes |
|---|---|
| project | `Project`, `ProjectMember`, `ApprovalRoute`, `ApprovalRouteStep`, `ApprovalRouteChange`, each Repository, `ProjectService`, `MemberService`, `ApprovalRouteService`, `ProjectAccess`, `DeliverableStatusPort` (interface) |
| workflow | `Deliverable`, `DeliverableRepository`, `DeliverableService` (implements `DeliverableStatusPort`) |
| web | `ProjectController`, `MemberController`, `ApprovalRouteController`, `ProjectAccessInterceptor`, `WebConfig` |
| common | `TextRules` (NUL check and length), `InvalidFieldsException` |

In S6 workflow reads members and routes, so the only dependency direction is **workflow → project**. For the deliverable creation and status checks that project needs, workflow implements an interface of project.

A lookup method is added to `auth` for other packages to find a user by login ID.

## 7. Screens
| Address | Content |
|---|---|
| `/` (DES-SCR-002) | List of own projects, own roles, creation form. Replaces the temporary first screen |
| `/projects/{id}` (DES-SCR-003) | Phase status, project update, member list, add and remove, route editing per phase |

- Buttons without permission are not hidden but disabled. The final decision is made by the server.
- Role display on screen: PM, PMO, 顧客, 閲覧者.
- `/projects/*` is added to `SpaController` and the access rules.
- PUT and DELETE are added to the API client (with the CSRF header).

## 8. Tests
| ID | Content | Basis |
|---|---|---|
| TC-014 | On creation the creator is PM, the 2 phases have the default route, the 2 deliverables are DRAFT | REQ-003, 014 |
| TC-015 | The list shows own projects only | REQ-003 |
| TC-016 | A non-member gets 404 on every project API (same response as an unknown ID). 404 even when a non-member sends broken JSON | REQ-002 |
| TC-017 | A change request by a non-PM member is 403, reading is 200. 403 even when a non-PM member sends broken JSON | REQ-002, 003 |
| TC-018 | Assigning several roles, 409 for a duplicate, 400 for an unknown ID | REQ-002 |
| TC-019 | Removing the last PM is 409. Even if 2 PMs remove each other at the same time, 1 remains | REQ-002 |
| TC-020 | Routes with 0 or 4 steps or VIEWER are 400; a valid change stores the history | REQ-014 |
| TC-021 | While IN_REVIEW (DB value changed in the test), route change and role removal are 409, role addition is 201 | REQ-014 |
| TC-022 | UPDATE, DELETE and TRUNCATE of the route history are rejected | NFR-002 |
| TC-023 | If creation fails midway, nothing remains | REQ-003 |
| TC-024 | Input containing a NUL character (including sign-up) is 400 | REQ-001, 003 |

## 9. Completion conditions
- TC-001~024 pass, CI succeeds
- Checked on screen with 2 accounts: create → add member → visible to the other account → change route
- REQ-002, 003 and 014 of the traceability table updated

## 10. Change and approval history
| Version | Date | Content | Approver |
|---|---|---|---|
| v0.1 | 2026-12-23 | Draft | — |
| v1.0 | 2026-12-24 | Approved. Reflected the results of the check before implementation: access check by the interceptor (section 2), recheck of rights after the lock, and adding members and updating the project included in the lock targets (section 4), response format and order of refusal (section 3), added classes (section 6), strengthened TC-016 and 017 (section 8) | owner (insectwood) |
