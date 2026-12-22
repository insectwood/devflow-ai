# ADR-0003: Approval workflow engine

- Status: Accepted (2026-12-22)
- Date: 2026-12-22
- Decision maker: owner

## Context
Approval of a deliverable (all requirements, or the basic design document) follows "draft -> in review (step by step) -> approved, back to draft on rejection (差戻し)", and the approval route is defined as data per project (REQ-007, REQ-009, REQ-014). The rules are small enough to write out completely in tables: 3 states, step advance, role check, no consecutive approval by the same person, mandatory comments and a lock table.

## Decision
**Implement the state transitions ourselves.** The `Deliverable` domain object holds the transition rules and rejects disallowed transitions with an exception. Approval routes are managed per phase (requirements / basic design) as data in the `approval_routes` and `approval_route_steps` tables. Concurrent operations are serialized by a project row lock, and comparing `row_version` detects whether the state differs from what the screen showed.

## Alternatives considered
| Option | Pros | Cons |
|---|---|---|
| **A. Own implementation (adopted)** | The rules are small, so the code is short and can be explained in full in an interview. Easy to test | Extending to parallel or conditional approval in phase 3 may need structural changes |
| B. State machine framework (e.g. Spring Statemachine) | States and events are expressed declaratively | Learning and configuration cost is high for this size. Routes are data, which can conflict with static state definitions |
| C. BPM engine (e.g. Camunda) | Strong at parallel and conditional approval | Excessive in size and operational load; beyond the MVP |

## Consequences
- The transition rules, segregation of duties and lock table are defined in design document FLW-004, and unit tests verify those tables and test cases as written.
- Keeping routes as data is the starting point for phase 3, but parallel or conditional approval cannot be expressed by the single value `deliverables.current_step`. It will need a structural change to per-step state rows (we accept this cost).
- Approval history is append-only (NFR-002).

## Related IDs
REQ-007, REQ-009, REQ-010, REQ-014, NFR-002
