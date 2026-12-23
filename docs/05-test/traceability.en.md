# Traceability Matrix (DevFlow AI)

- Document ID: traceability
- Version: v1.2
- Status: Approved (2026-12-24, approved on the Korean version)
- Parent documents: 01-requirements v1.0, 02-basic-design v1.2

## 1. Functional requirements
| REQ | Status | DES | Implementation | TC |
|---|---|---|---|---|
| REQ-001 | Implemented (S1) | DES-SCR-001, DES-API-001~004, DES-DB-001, DES-FLW-006 | `auth` package, `AuthController`, `MeController`, `JwtCookieFilter`, `LoginPage`, `ProjectListPage` | TC-001~007, TC-012, TC-024 |
| REQ-002 | Partial (S2): adding and removing roles, access control. Refusing approval by a Viewer and the approval permission come in S6 | DES-SCR-003, DES-API-010~012, DES-DB-003, DES-FLW-004 | `project` package (`MemberService`, `ProjectAccess`), `MemberController`, `ProjectAccessInterceptor`, `MemberSection` | TC-016~019, TC-021 |
| REQ-003 | Implemented (S2) | DES-SCR-002~003, DES-API-006~009, DES-DB-002, DES-DB-010 | `ProjectService`, `ProjectController`, `DeliverableService`, `ProjectListPage`, `ProjectPage` | TC-014~017, TC-023, TC-024 |
| REQ-004 | Not implemented | | | |
| REQ-005 | Not implemented | | | |
| REQ-006 | Not implemented | | | |
| REQ-007 | Not implemented | | | |
| REQ-008 | Not implemented | | | |
| REQ-009 | Not implemented | | | |
| REQ-010 | Not implemented | | | |
| REQ-011 | Not implemented | | | |
| REQ-012 | Not implemented | | | |
| REQ-013 | Not implemented | | | |
| REQ-014 | Implemented (S2). The lock during review was checked by changing the DB value; connecting it to submission comes in S6 | DES-SCR-003, DES-API-007, DES-API-013~014, DES-DB-004~006, DES-FLW-004 | `ApprovalRouteService`, `ApprovalRouteController`, `RouteSection` | TC-014, TC-020~022 |

## 2. Non-functional requirements
| NFR | Status | DES | Implementation | TC | Remaining |
|---|---|---|---|---|---|
| NFR-001 | Partial (S1) | DES-FLW-006, DES-DB-001 | BCrypt, keys in environment variables, input values not logged, CSRF, gitleaks in CI | TC-001, TC-008, TC-009, TC-011 | Log masking filter and its unit test (S4), grep of the build output |
| NFR-002 | Partial (S2) | DES-DB-006 | Append-only triggers on the approval route history, insert-only repository | TC-022 | The other 5 append-only tables (S4, S6) |
| NFR-003 | Not implemented | | | | |
| NFR-004 | Not implemented | | | | |
| NFR-005 | Partial (S0, S1) | | Docker Compose, `DB_PASSWORD` and `JWT_SECRET` required | TC-010 | Fake LLM mode, startup without an API key, demo data, check in a clean environment |
| NFR-006 | Partial (S2) | DES-DB-003 | Index on `project_members(user_id)` | | Other indexes, response time measurement |
| NFR-007 | Not implemented | | | | |
| NFR-008 | Partial (S1, S2) | DES-SCR-001~003 | `messages_ja`, `messages_en` | TC-013 | Date and number formatting |

## 3. Approval history
| Version | Date | Content | Approver |
|---|---|---|---|
| v1.0 | 2026-12-23 | Traceability up to S1 (approved on the Korean version) | owner (insectwood) |
| v1.1 | 2026-12-24 | Reflected S2: updated REQ-002, 003, 014 and NFR-002, 006, 008 (approved on the Korean version) | owner (insectwood) |
| v1.2 | 2026-12-24 | Corrected the REQ-001 row: replaced `HomePage` with `ProjectListPage` in the implementation and added TC-024 (approved on the Korean version) | owner (insectwood) |
